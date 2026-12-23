package id.ac.cocoavision

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import id.ac.cocoavision.data.ObservationRepository
import id.ac.cocoavision.data.VideoReader
import id.ac.cocoavision.data.parseTreeLocationsCsv
import id.ac.cocoavision.data.parseGpsTraceCsv
import id.ac.cocoavision.domain.AssignmentMode
import id.ac.cocoavision.domain.analyzeBlock
import id.ac.cocoavision.domain.GpsSample
import id.ac.cocoavision.domain.TreeLocation
import id.ac.cocoavision.domain.validateTreeLocations
import id.ac.cocoavision.inference.AnalysisProgress
import id.ac.cocoavision.inference.VideoAnalyzer
import id.ac.cocoavision.inference.OnnxFruitDetector
import id.ac.cocoavision.domain.HarvestParameters
import id.ac.cocoavision.domain.HarvestDefaults
import id.ac.cocoavision.domain.Observation
import id.ac.cocoavision.domain.RowSurvey
import id.ac.cocoavision.domain.Side
import id.ac.cocoavision.domain.TreeSegment
import id.ac.cocoavision.domain.validateSegment
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.Job
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class SurveyUiState(
    val loading: Boolean = true,
    val busy: Boolean = false,
    val observations: List<Observation> = emptyList(),
    val error: String? = null,
    val loadFailed: Boolean = false,
    val accessCheck: List<String>? = null,
    val progress: AnalysisProgress? = null,
    val modelChecked: Boolean? = null,
)

class SurveyViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = ObservationRepository(application)
    private val videos = VideoReader(application)
    private val mutableState = MutableStateFlow(SurveyUiState())
    val state = mutableState.asStateFlow()
    private var operation: Job? = null

    init { reload() }

    fun dismissError() { mutableState.update { it.copy(error = null) } }

    fun reload() {
        if (mutableState.value.busy) return
        mutableState.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            try {
                val saved = repository.read()
                mutableState.update { it.copy(observations = saved, loading = false, loadFailed = false) }
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                mutableState.update { it.copy(loading = false, loadFailed = true, error = "Catatan belum dapat dibaca. ${error.message.orEmpty()}") }
            }
        }
    }

    fun create(farm: String, block: String, expectedRows: Int, done: (String) -> Unit) = perform {
        require(farm.isNotBlank() && block.isNotBlank()) { "Isi nama kebun dan blok." }
        require(expectedRows in 1..500) { "Jumlah baris harus antara 1 dan 500." }
        val parameters = HarvestDefaults.parameters()
        require(parameters.validate() == null) { parameters.validate().orEmpty() }
        val now = System.currentTimeMillis()
        val item = Observation(UUID.randomUUID().toString(), farm.trim(), block.trim(), expectedRows, parameters, now, now)
        save(item)
        done(item.id)
    }

    fun addRow(observationId: String, name: String, treeCount: Int, done: (String) -> Unit) = perform {
        val item = observation(observationId)
        require(item.rows.size < item.expectedRows) { "Semua baris sudah ditambahkan." }
        require(name.isNotBlank()) { "Isi nama atau nomor baris." }
        require(treeCount in 1..500) { "Jumlah pohon harus antara 1 dan 500 per baris." }
        require(item.rows.none { it.name.trim().lowercase(Locale.ROOT) == name.trim().lowercase(Locale.ROOT) }) { "Nama baris sudah digunakan pada pengamatan ini." }
        val row = RowSurvey(UUID.randomUUID().toString(), name.trim(), treeCount, assignmentMode = AssignmentMode.GPS)
        save(item.copy(rows = item.rows + row))
        done(row.id)
    }

    fun updateParameters(id: String, parameters: HarvestParameters, done: () -> Unit) = perform {
        require(parameters.validate() == null) { parameters.validate().orEmpty() }
        save(observation(id).copy(parameters = parameters))
        done()
    }

    fun attachVideo(observationId: String, rowId: String, side: Side, uri: Uri) = perform {
        val item = observation(observationId)
        require(item.rows.none { row -> Side.entries.any { row.video(it)?.uri == uri.toString() && !(row.id == rowId && it == side) } }) {
            "Video ini sudah digunakan. Pilih video lain untuk setiap sisi dan baris."
        }
        val row = item.rows.first { it.id == rowId }
        if (row.video(side)?.uri == uri.toString()) return@perform
        val video = videos.open(uri)
        save(item.copy(rows = item.rows.map { if (it.id == rowId) it.withVideo(side, video) else it }))
    }

    fun saveTreeLocation(id: String, rowId: String, location: TreeLocation, done: () -> Unit) = perform {
        updateRow(id, rowId) { row ->
            val locations = (row.treeLocations.filterNot { it.treeNumber == location.treeNumber } + location).sortedBy { it.treeNumber }
            require(validateTreeLocations(locations, row.treeCount) == null) { validateTreeLocations(locations, row.treeCount).orEmpty() }
            row.copy(treeLocations = locations,
                right = row.right?.copy(counts = null, analysis = null), left = row.left?.copy(counts = null, analysis = null))
        }
        done()
    }

    fun importTreeLocations(id: String, rowId: String, uri: Uri) = perform {
        val text = readCsv(uri)
        updateRow(id, rowId) { row ->
            val imported = parseTreeLocationsCsv(text, row.treeCount)
            val locations = (row.treeLocations.filterNot { old -> imported.any { it.treeNumber == old.treeNumber } } + imported).sortedBy { it.treeNumber }
            require(validateTreeLocations(locations, row.treeCount) == null) { validateTreeLocations(locations, row.treeCount).orEmpty() }
            row.copy(treeLocations = locations,
                right = row.right?.copy(counts = null, analysis = null), left = row.left?.copy(counts = null, analysis = null))
        }
    }

    fun importGpsTrace(id: String, rowId: String, side: Side, uri: Uri) = perform {
        val text = readCsv(uri)
        updateRow(id, rowId) { row ->
            val video = requireNotNull(row.video(side)) { "Pilih video terlebih dahulu." }
            val trace = parseGpsTraceCsv(text, video.durationMs)
            row.withVideo(side, video.copy(gpsSamples = trace, gpsSource = "CSV, waktu relatif awal video", counts = null, analysis = null))
        }
    }

    fun attachRecording(id: String, rowId: String, side: Side, uri: Uri, trace: List<GpsSample>, done: () -> Unit) = perform {
        val video = videos.open(uri)
        updateRow(id, rowId) { row ->
            row.withVideo(side, video.copy(gpsSamples = trace.filter { it.timeMs <= video.durationMs },
                gpsSource = if (trace.isNotEmpty()) "CameraX Start event, sinkronisasi eksperimental" else null))
        }
        done()
    }

    fun setAssignmentMode(id: String, rowId: String, mode: AssignmentMode) = perform {
        updateRow(id, rowId) { it.withAssignmentMode(mode) }
    }

    fun processBlock(id: String, samplingFps: Int = 30, done: () -> Unit) = perform {
        val item = observation(id)
        val analyzer = VideoAnalyzer(getApplication())
        var videoIndex = 0
        val completed = analyzeBlock(item) { row, side ->
            videoIndex++
            analyzer.analyze(row, side, samplingFps) { progress ->
                mutableState.update { it.copy(progress = progress.copy(videoIndex = videoIndex, videoCount = item.expectedVideos)) }
            }
        }
        save(completed)
        mutableState.update { it.copy(progress = null, modelChecked = true) }
        done()
    }

    fun cancelProcessing() { if (mutableState.value.progress != null) operation?.cancel() }

    fun checkModel() = perform {
        try {
            withContext(Dispatchers.Default) { OnnxFruitDetector(getApplication()).use { it.verifyInference() } }
            mutableState.update { it.copy(modelChecked = true) }
        } catch (error: Exception) {
            mutableState.update { it.copy(modelChecked = false) }
            throw error
        }
    }

    private suspend fun readCsv(uri: Uri): String = withContext(Dispatchers.IO) {
        val input = getApplication<Application>().contentResolver.openInputStream(uri) ?: error("CSV tidak dapat dibuka.")
        input.bufferedReader().use { reader ->
            val text = StringBuilder(); val buffer = CharArray(8192)
            while (true) {
                val read = reader.read(buffer)
                if (read < 0) break
                require(text.length + read <= 4_000_000) { "CSV terlalu besar, maksimal 4 MB teks." }
                text.append(buffer, 0, read)
            }
            text.toString()
        }
    }

    fun saveSegment(observationId: String, rowId: String, side: Side, segment: TreeSegment, done: () -> Unit) = perform {
        updateRow(observationId, rowId) { row ->
            val video = requireNotNull(row.video(side)) { "Pilih video terlebih dahulu." }
            val error = validateSegment(segment, row.treeCount, video.durationMs, video.segments)
            require(error == null) { error.orEmpty() }
            row.withVideo(side, video.copy(segments = (video.segments.filterNot { it.treeNumber == segment.treeNumber } + segment).sortedBy { it.treeNumber }, counts = null, analysis = null))
        }
        done()
    }

    fun deleteSegment(observationId: String, rowId: String, side: Side, tree: Int) = perform {
        updateRow(observationId, rowId) { row ->
            val video = requireNotNull(row.video(side))
            row.withVideo(side, video.copy(segments = video.segments.filterNot { it.treeNumber == tree }, counts = null, analysis = null))
        }
    }

    fun deleteRow(observationId: String, rowId: String, done: () -> Unit) = perform {
        val item = observation(observationId)
        save(item.copy(rows = item.rows.filterNot { it.id == rowId }))
        done()
    }

    fun deleteObservation(id: String, done: () -> Unit) = perform {
        val previous = mutableState.value.observations
        val next = repository.delete(id)
        mutableState.update { it.copy(observations = next) }
        releaseUnusedVideos(previous, next)
        done()
    }

    fun saveObservation(id: String, done: () -> Unit) = perform { save(observation(id)); done() }

    fun checkVideoAccess(id: String) {
        if (mutableState.value.busy) return
        mutableState.update { it.copy(accessCheck = null) }
        perform {
            val issues = buildList {
                observation(id).rows.forEach { row ->
                    Side.entries.forEach { side ->
                        row.video(side)?.let { video ->
                            if (!videos.canRead(video.uri)) add("${row.name}, sisi ${side.label.lowercase()}: video tidak dapat diakses. Pilih kembali videonya.")
                        }
                    }
                }
            }
            mutableState.update { it.copy(accessCheck = issues) }
        }
    }

    private fun observation(id: String) = mutableState.value.observations.firstOrNull { it.id == id }
        ?: error("Pengamatan tidak ditemukan. Kembali ke Riwayat.")

    private suspend fun updateRow(observationId: String, rowId: String, change: (RowSurvey) -> RowSurvey) {
        val item = observation(observationId)
        require(item.rows.any { it.id == rowId }) { "Baris tidak ditemukan." }
        save(item.copy(rows = item.rows.map { if (it.id == rowId) change(it) else it }))
    }

    private suspend fun save(item: Observation) {
        val previous = mutableState.value.observations
        val saved = repository.upsert(item.copy(updatedAt = System.currentTimeMillis()))
        mutableState.update { it.copy(observations = saved, accessCheck = null) }
        releaseUnusedVideos(previous, saved)
    }

    private fun releaseUnusedVideos(previous: List<Observation>, current: List<Observation>) {
        fun uris(items: List<Observation>) = items.flatMap { item -> item.rows.flatMap { row -> listOfNotNull(row.right?.uri, row.left?.uri) } }.toSet()
        videos.release(uris(previous) - uris(current))
    }

    private fun perform(action: suspend () -> Unit) {
        if (mutableState.value.busy || mutableState.value.loading || mutableState.value.loadFailed) return
        mutableState.update { it.copy(busy = true, error = null) }
        operation = viewModelScope.launch {
            try { action() }
            catch (error: Exception) {
                if (error is CancellationException) {
                    if (mutableState.value.progress != null) mutableState.update { it.copy(error = "Pengolahan lahan dibatalkan. Hasil sesi yang belum selesai tidak disimpan.") }
                    throw error
                }
                mutableState.update { it.copy(error = error.message ?: "Perubahan belum tersimpan. Silakan coba lagi.") }
            } catch (error: LinkageError) {
                mutableState.update { it.copy(error = "ONNX Runtime belum dapat dimuat pada perangkat ini. ${error.message.orEmpty()}", modelChecked = false) }
            } finally { mutableState.update { it.copy(busy = false, progress = null) }; operation = null }
        }
    }
}

