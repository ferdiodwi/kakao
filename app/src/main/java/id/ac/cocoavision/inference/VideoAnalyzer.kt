package id.ac.cocoavision.inference

import android.content.Context
import id.ac.cocoavision.domain.*
import id.ac.cocoavision.sha256
import java.io.File
import java.util.UUID
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

data class AnalysisProgress(val row: String, val side: String, val frame: Int, val frames: Int,
    val videoIndex: Int = 1, val videoCount: Int = 1,
    val phase: String = "Memproses frame video…") {
    val fraction: Float get() = if (frames > 0) (frame.toFloat() / frames).coerceIn(0f, 1f) else 0f
    val overallFraction: Float get() = if (videoCount > 0) ((videoIndex - 1 + fraction) / videoCount).coerceIn(0f, 1f) else 0f
}

class VideoAnalyzer(private val context: Context) {
    suspend fun analyze(row: RowSurvey, side: Side, samplingFps: Int = 30, sharedDetector: OnnxFruitDetector? = null, progress: (AnalysisProgress) -> Unit): VideoAnalysis = withContext(Dispatchers.Default) {
        require(samplingFps == 30) { "Konfigurasi utama wajib memproses seluruh frame dengan stride 1." }
        val video = requireNotNull(row.video(side)) { "Video sisi ${side.label} belum tersedia." }
        val gpsMatcher = if (row.assignmentMode == AssignmentMode.GPS) {
            val samples = video.gpsSamples.takeIf { validateGpsTrace(it, video.durationMs) == null }.orEmpty()
            val trees = row.treeLocations.takeIf { it.size == row.treeCount && validateTreeLocations(it, row.treeCount) == null }.orEmpty()
            GpsMatcher(samples, trees)
        } else null
        val segments = video.segments.takeIf { all -> all.all { validateSegment(it, row.treeCount, video.durationMs, all) == null } }.orEmpty()
        require(video.durationMs in 1..7_200_000L) { "Maksimal durasi satu video dua jam." }
        val startedAt = System.nanoTime()
        progress(AnalysisProgress(row.name, side.label, 0, 0, phase = "Menyiapkan pembaca video…"))
        SequentialVideoDecoder(context, video.uri, video.rotationDegrees).use { decoder ->
            val frameCount = decoder.estimatedFrames
            progress(AnalysisProgress(row.name, side.label, 0, frameCount, phase = if (sharedDetector == null) "Memuat model deteksi…" else "Membaca frame pertama…"))
            val tracker = ByteTracker()
            val counter = TrackCounter()
            var processed = 0; var uncertainGps = 0
            var inferenceTotal = 0.0; var timedFrames = 0; var pipelineTotal = 0.0
            val gpsStatuses = mutableMapOf<GpsMatchStatus, Int>()
            val detector = sharedDetector ?: OnnxFruitDetector(context)
            try {
                while (true) {
                    currentCoroutineContext().ensureActive()
                    val pipelineStart = System.nanoTime()
                    if (processed == 0) progress(AnalysisProgress(row.name, side.label, 0, frameCount, phase = "Membaca frame pertama…"))
                    val frame = decoder.next() ?: break
                    val timeMs = frame.timeMs
                    val bitmap = frame.bitmap
                        try {
                            if (processed == 0) progress(AnalysisProgress(row.name, side.label, 0, frameCount, phase = "Menjalankan deteksi frame pertama…"))
                            val prediction = detector.detect(bitmap)
                            processed++
                            if (processed > 10) { inferenceTotal += prediction.inferenceMs; timedFrames++ }
                            val tree = when (row.assignmentMode) {
                                AssignmentMode.GPS -> {
                                    val match = requireNotNull(gpsMatcher).match(timeMs)
                                    gpsStatuses[match.status] = (gpsStatuses[match.status] ?: 0) + 1
                                    if (match.status != GpsMatchStatus.CLEAR_NEAREST) uncertainGps++
                                    match.assignedTree
                                }
                                AssignmentMode.MANUAL -> segments.firstOrNull { timeMs >= it.startMs && timeMs < it.endMs }?.treeNumber
                                AssignmentMode.ROW -> null
                            }
                            counter.observe(tracker.update(prediction.detections, timeMs), tree, timeMs)
                        } finally { bitmap.recycle() }
                    if (processed > 10) pipelineTotal += (System.nanoTime() - pipelineStart) / 1_000_000.0
                    if (processed == 1 || processed % 3 == 0) progress(AnalysisProgress(row.name, side.label, processed, maxOf(frameCount, processed)))
                }
                require(processed > 0) { "Tidak ada frame video yang berhasil dibaca." }
                val counts = counter.finish()
                progress(AnalysisProgress(row.name, side.label, processed, processed, phase = "Menyimpan audit pengolahan…"))
                val archive = File(context.filesDir, "track-audits/${UUID.randomUUID()}.json")
                check(archive.parentFile?.mkdirs() == true || archive.parentFile?.isDirectory == true)
                archive.writeText(Json.encodeToString(counter.audit()))
                val modelSha = detector.modelSha256
                VideoAnalysis(
                    counts.total, counts.perTree, counts.unassigned, counts.visitedTrees, uncertainGps,
                    ProcessingMetrics(processed, 0, (System.nanoTime() - startedAt) / 1_000_000,
                        if (timedFrames > 0) inferenceTotal / timedFrames else null, timedFrames, decoder.declaredFps ?: 0, detector.modelBytes,
                        measuredPipelineMs = pipelineTotal.takeIf { timedFrames > 0 }, frameStride = 1),
                    completedAt = System.currentTimeMillis(),
                    gpsStatusFrames = gpsStatuses.toMap(),
                    trackAuditPath = archive.absolutePath,
                    modelSha256 = modelSha,
                    configId = "row-v1-majority-confidence-tie-stride1-cpu2",
                )
            } finally { if (sharedDetector == null) detector.close() }
        }
    }
}

