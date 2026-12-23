package id.ac.cocoavision

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import id.ac.cocoavision.data.ObservationRepository
import id.ac.cocoavision.data.VideoReader
import id.ac.cocoavision.data.surveyCsv
import id.ac.cocoavision.domain.*
import id.ac.cocoavision.inference.*
import java.io.File
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction
import java.security.MessageDigest
import java.util.UUID
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

data class GardenImport(
    val gardenId: String?, val name: String, val location: String, val notes: String,
    val fileName: String, val bytes: ByteArray, val table: CsvTable,
    val mapping: ColumnMapping, val validation: GardenValidation,
)
data class PendingVideo(val sessionId: String, val rowId: String, val side: Side, val video: VideoSurvey)
data class BatchProgress(val item: QueuedRow, val index: Int, val total: Int, val farm: String, val block: String)
data class CocoaState(
    val loading: Boolean = true, val busy: Boolean = false, val loadFailed: Boolean = false,
    val gardens: List<Garden> = emptyList(), val sessions: List<Observation> = emptyList(),
    val error: String? = null, val import: GardenImport? = null,
    val pending: PendingVideo? = null, val progress: AnalysisProgress? = null,
    val batch: BatchProgress? = null, val batchSummary: QueueSummary? = null,
)

class CocoaViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = ObservationRepository(application)
    private val reader = VideoReader(application)
    private val mutable = MutableStateFlow(CocoaState())
    val state = mutable.asStateFlow()
    private var job: Job? = null
    private var processing = false
    init { reload() }

    fun clearError() { mutable.update { it.copy(error = null) } }
    fun reload() {
        viewModelScope.launch {
            mutable.update { it.copy(loading = true, loadFailed = false) }
            try {
                val sessions = repository.read(); val gardens = repository.readGardens()
                mutable.update { it.copy(loading = false, sessions = sessions, gardens = gardens) }
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                mutable.update { it.copy(loading = false, loadFailed = true, error = "Data lokal belum dapat dibuka. ${error.message.orEmpty()}") }
            }
        }
    }

    fun selectCsv(uri: Uri, name: String, location: String, notes: String, gardenId: String?, done: () -> Unit) = operation {
        require(name.isNotBlank()) { "Isi nama kebun." }
        val loaded = withContext(Dispatchers.IO) {
            val resolver = getApplication<Application>().contentResolver
            val bytes = resolver.openInputStream(uri)?.use { input ->
                val output = java.io.ByteArrayOutputStream(); val buffer = ByteArray(8192)
                while (true) { val n = input.read(buffer); if (n < 0) break; require(output.size() + n <= 8_000_000) { "CSV melebihi batas 8 MB." }; output.write(buffer, 0, n) }
                output.toByteArray()
            } ?: error("CSV tidak dapat dibuka.")
            val filename = resolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { if (it.moveToFirst()) it.getString(0) else null } ?: "pemetaan.csv"
            val text = Charsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(bytes)).toString()
            Triple(filename, bytes, text)
        }
        val table = withContext(Dispatchers.Default) { parseGardenCsv(loaded.third) }
        val mapping = inferColumns(table.headers)
        val validation = withContext(Dispatchers.Default) { validateGardenCsv(table, mapping) }
        mutable.update { it.copy(import = GardenImport(gardenId, name.trim(), location.trim(), notes.trim(), loaded.first, loaded.second, table, mapping, validation)) }
        done()
    }

    fun changeMapping(mapping: ColumnMapping) = operation {
        val draft = requireNotNull(mutable.value.import)
        val validation = withContext(Dispatchers.Default) { validateGardenCsv(draft.table, mapping) }
        mutable.update { it.copy(import = draft.copy(mapping = mapping, validation = validation)) }
    }

    fun commitGarden(done: (String) -> Unit) = operation {
        val draft = requireNotNull(mutable.value.import) { "Pilih file CSV kembali." }
        require(draft.validation.canSave) { "Perbaiki semua kesalahan CSV sebelum menyimpan." }
        val now = System.currentTimeMillis()
        val existing = draft.gardenId?.let { id -> mutable.value.gardens.first { it.id == id } }
        val id = existing?.id ?: UUID.randomUUID().toString()
        val mapId = UUID.randomUUID().toString()
        val archive = withContext(Dispatchers.IO) {
            val file = File(getApplication<Application>().filesDir, "gardens/$id/maps/$mapId/source.csv")
            check(file.parentFile?.mkdirs() == true || file.parentFile?.isDirectory == true) { "Folder arsip CSV tidak dapat dibuat." }
            file.writeBytes(draft.bytes)
            file
        }
        val version = GardenMap(mapId, (existing?.activeMap?.version ?: 0) + 1, draft.validation.trees,
            draft.fileName, archive.absolutePath, sha256(draft.bytes), now)
        val garden = existing?.copy(maps = existing.maps + version) ?: Garden(id, draft.name, draft.location, draft.notes, now, listOf(version))
        val saved = repository.upsertGarden(garden)
        mutable.update { it.copy(gardens = saved, import = null) }
        done(id)
    }

    fun createSession(gardenId: String, block: String, parameters: HarvestParameters, done: (String) -> Unit) = operation {
        require(parameters.validate() == null) { parameters.validate().orEmpty() }
        val garden = mutable.value.gardens.first { it.id == gardenId }
        val model = withContext(Dispatchers.IO) { getApplication<Application>().assets.open("models/best.onnx").use { sha256(it.readBytes()) } }
        val manifest = withContext(Dispatchers.IO) { getApplication<Application>().assets.open("models/manifest.json").bufferedReader().use { it.readText() } }
        require(org.json.JSONObject(manifest).getJSONObject("model").getString("sha256") == model) { "Checksum model tidak sesuai manifest APK." }
        val survey = createMappedSurvey(UUID.randomUUID().toString(), garden, block, parameters, System.currentTimeMillis())
            .copy(modelId = model, configId = "row-v1-majority-confidence-tie-stride1-cpu2", coverageDirectionConfirmedAt = System.currentTimeMillis(), configSnapshot = manifest,
                appVersion = "0.6.0", parameterNote = "Parameter diisi pengguna untuk sesi ini.",
                deviceInfo = "${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}; Android ${android.os.Build.VERSION.RELEASE}; API ${android.os.Build.VERSION.SDK_INT}; ${android.os.Build.SUPPORTED_ABIS.joinToString()}")
        save(survey); done(survey.id)
    }

    fun stageVideo(id: String, rowId: String, side: Side, uri: Uri, trace: List<GpsSample> = emptyList(), gpsStatus: String = "tidak_dicatat_video_eksternal", done: () -> Unit) = operation {
        val item = editable(id); val row = item.rows.first { it.id == rowId }
        require(side == Side.RIGHT || row.right != null) { "Simpan video kanan sebelum sisi kiri." }
        require(item.rows.none { other -> Side.entries.any { s -> other.video(s)?.uri == uri.toString() && !(other.id == rowId && s == side) } }) { "Video sudah digunakan pada baris atau sisi lain." }
        val video = reader.open(uri)
        mutable.update { it.copy(pending = PendingVideo(id, rowId, side, video.copy(gpsSamples = trace.filter { fix -> fix.timeMs <= video.durationMs }, gpsStatus = gpsStatus, gpsSource = if (trace.isNotEmpty()) "CameraX Start event, GPS dokumentasi" else null))) }
        done()
    }

    fun discardPending() { mutable.update { it.copy(pending = null) } }

    fun acceptVideo(done: (String, String, Side) -> Unit) = operation {
        val pending = requireNotNull(mutable.value.pending) { "Pilih atau rekam video kembali." }
        val item = editable(pending.sessionId)
        val accepted = withContext(Dispatchers.IO) {
            val resolver = getApplication<Application>().contentResolver
            val uri = Uri.parse(pending.video.uri)
            val external = uri.authority != "${getApplication<Application>().packageName}.videos"
            val archive = if (external) File(getApplication<Application>().filesDir, "videos/${UUID.randomUUID()}.mp4") else null
            archive?.parentFile?.mkdirs()
            val hash = resolver.openInputStream(uri)?.use { input ->
                val digest = MessageDigest.getInstance("SHA-256"); val buffer = ByteArray(65536)
                val output = archive?.outputStream()
                try {
                    while (true) { currentCoroutineContext().ensureActive(); val count = input.read(buffer); if (count < 0) break; digest.update(buffer, 0, count); output?.write(buffer, 0, count) }
                    output?.fd?.sync()
                } catch (error: Exception) { archive?.delete(); throw error }
                finally { output?.close() }
                digest.digest().joinToString("") { "%02x".format(it) }
            } ?: error("Video tidak lagi dapat dibaca.")
            require(item.rows.none { row -> Side.entries.any { side -> row.video(side)?.sha256 == hash && !(row.id == pending.rowId && side == pending.side) } }) { "Isi video yang sama sudah digunakan pada sisi atau baris lain." }
            val savedUri = archive?.let { androidx.core.content.FileProvider.getUriForFile(getApplication(), "${getApplication<Application>().packageName}.videos", it).toString() } ?: pending.video.uri
            pending.video.copy(uri = savedUri, sourceUri = pending.video.uri, acceptedAt = System.currentTimeMillis(), sha256 = hash)
        }
        val rows = item.rows.map { row -> if (row.id == pending.rowId) row.withVideo(pending.side, accepted) else row }
        save(item.copy(rows = rows)); mutable.update { it.copy(pending = null) }
        done(item.id, pending.rowId, pending.side)
    }

    fun processRow(id: String, rowId: String, done: () -> Unit) = operation {
        processing = true
        val item = editable(id); val row = item.rows.first { it.id == rowId }
        require(row.isReady) { "Simpan kedua video sebelum mengolah baris." }
        val actualModel = withContext(Dispatchers.IO) { getApplication<Application>().assets.open("models/best.onnx").use { sha256(it.readBytes()) } }
        require(item.modelId == null || item.modelId == actualModel) { "Model sesi berbeda dengan model APK. Buat sesi baru agar hasil lama tetap dapat ditelusuri." }
        val clean = row.copy(right = row.right?.copy(analysis = null, counts = null), left = row.left?.copy(analysis = null, counts = null), reviewedAt = null, lastError = null, assignmentMode = AssignmentMode.ROW)
        updateRow(id, clean)
        try {
            withDetector(clean.name) { detector -> analyzeSavedRow(id, clean, detector) }
            done()
        } catch (error: Exception) {
            if (error !is CancellationException) withContext(NonCancellable) {
                val current = session(id).rows.first { it.id == rowId }
                updateRow(id, current.copy(lastError = error.message ?: "Pengolahan gagal."))
            }
            throw error
        }
    }

    fun processAll(selectedIds: Set<String>) = operation {
        val items = processingQueue(mutable.value.sessions, selectedIds)
        require(items.isNotEmpty()) { "Belum ada pasangan video lengkap yang perlu diproses." }
        processing = true
        mutable.update { it.copy(batchSummary = null) }
        var active: QueuedRow? = null
        var completed = 0
        val successes = mutableListOf<QueuedRow>()
        val failures = mutableListOf<QueueFailure>()
        withDetector("Antrean lintas blok") { detector -> try {
            val summary = runProcessingQueue(items, process = { task ->
                currentCoroutineContext().ensureActive()
                active = task
                val item = editable(task.sessionId)
                val row = item.rows.first { it.id == task.rowId }
                mutable.update { it.copy(batch = BatchProgress(task, ++completed, items.size, item.farm, item.block)) }
                require(item.modelId == null || item.modelId == detector.modelSha256) { "Model sesi berbeda dengan model APK. Buat sesi baru untuk model ini." }
                require(item.configId == null || item.configId == "row-v1-majority-confidence-tie-stride1-cpu2") { "Konfigurasi sesi berbeda dengan APK." }
                analyzeSavedRow(item.id, row, detector)
                successes += task
            }, failed = { task, error ->
                val row = editable(task.sessionId).rows.first { it.id == task.rowId }
                updateRow(task.sessionId, row.copy(lastError = error.message ?: "Pengolahan gagal."))
                failures += QueueFailure(task, error.message ?: "Pengolahan gagal.")
            })
            mutable.update { it.copy(batchSummary = summary) }
        } catch (error: CancellationException) {
            withContext(NonCancellable) {
                active?.let { task ->
                    val row = session(task.sessionId).rows.first { it.id == task.rowId }
                    if (row.totalCounts == null) updateRow(task.sessionId, row.copy(lastError = "Dihentikan. Sisi yang belum selesai dapat diproses lagi dari awal."))
                }
                mutable.update { it.copy(batchSummary = QueueSummary(successes.toList(), failures.toList())) }
            }
            throw error
        } }
    }

    private suspend fun withDetector(row: String, action: suspend (OnnxFruitDetector) -> Unit) {
        mutable.update { it.copy(progress = AnalysisProgress(row, "—", 0, 0, phase = "Memuat model deteksi…")) }
        var loaded: OnnxFruitDetector? = null
        try {
            withContext(Dispatchers.Default) { loaded = OnnxFruitDetector(getApplication()) }
            currentCoroutineContext().ensureActive()
            action(requireNotNull(loaded))
        } finally { withContext(NonCancellable + Dispatchers.Default) { loaded?.close() } }
    }

    private suspend fun analyzeSavedRow(id: String, row: RowSurvey, detector: OnnxFruitDetector) {
        val analyzer = VideoAnalyzer(getApplication())
        processSavedRow(row.copy(assignmentMode = AssignmentMode.ROW), analyze = { current, side ->
            val video = requireNotNull(current.video(side))
            mutable.update { it.copy(progress = AnalysisProgress(current.name, side.label, 0, 0,
                videoIndex = side.ordinal + 1, videoCount = 2, phase = "Memeriksa akses video…")) }
            require(reader.canRead(video.uri)) { "Video ${side.label.lowercase()} tidak dapat dibaca. Pilih kembali berkasnya." }
            analyzer.analyze(current, side, sharedDetector = detector) { p -> mutable.update { it.copy(progress = p.copy(videoIndex = side.ordinal + 1, videoCount = 2)) } }
        }, persist = { updated ->
            mutable.update { it.copy(progress = it.progress?.copy(phase = "Menyimpan hasil sisi…")) }
            updateRow(id, updated)
        })
    }

    fun reviewRow(id: String, rowId: String, done: () -> Unit) = operation {
        val item = editable(id); val row = item.rows.first { it.id == rowId }
        require(row.totalCounts != null) { "Kedua sisi harus berhasil diproses." }
        updateRow(id, row.copy(reviewedAt = System.currentTimeMillis())); done()
    }

    fun finishSession(id: String, done: () -> Unit) = operation { save(finalizeSurvey(editable(id), System.currentTimeMillis())); done() }

    fun export(id: String, uri: Uri) = operation {
        val item = session(id)
        withContext(Dispatchers.IO) {
            val output = getApplication<Application>().contentResolver.openOutputStream(uri, "wt") ?: error("Tujuan ekspor tidak dapat dibuka.")
            output.bufferedWriter(Charsets.UTF_8).use { it.write(surveyCsv(item)) }
        }
    }

    fun deleteSession(id: String, done: () -> Unit) = operation {
        val saved = repository.delete(id); mutable.update { it.copy(sessions = saved) }; done()
    }

    fun cancel() { if (processing) job?.cancel() }
    private fun session(id: String) = mutable.value.sessions.firstOrNull { it.id == id } ?: error("Sesi tidak ditemukan.")
    private fun editable(id: String) = session(id).also { require(it.finalReport == null) { "Laporan final tidak dapat diubah. Mulai sesi baru." } }
    private suspend fun updateRow(id: String, row: RowSurvey) { val item = editable(id); save(item.copy(rows = item.rows.map { if (it.id == row.id) row else it })) }
    private suspend fun save(item: Observation) = withContext(NonCancellable) {
        // Finish the disk commit and its in-memory state together if Stop is pressed.
        val saved = repository.upsert(item.copy(updatedAt = System.currentTimeMillis()))
        mutable.update { it.copy(sessions = saved) }
    }
    private fun operation(action: suspend () -> Unit) {
        if (mutable.value.busy || mutable.value.loading || mutable.value.loadFailed) return
        mutable.update { it.copy(busy = true, error = null) }
        job = viewModelScope.launch {
            try { action() }
            catch (error: CancellationException) { mutable.update { it.copy(error = "Pengolahan dibatalkan. Rekaman tersimpan dan dapat diproses ulang.") }; throw error }
            catch (error: Exception) { mutable.update { it.copy(error = error.message ?: "Operasi belum berhasil. Silakan coba lagi.") } }
            catch (error: LinkageError) { mutable.update { it.copy(error = "Runtime model belum kompatibel dengan perangkat ini. ${error.message.orEmpty()}") } }
            finally { processing = false; mutable.update { it.copy(busy = false, progress = null, batch = null) }; job = null }
        }
    }
}

fun sha256(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

