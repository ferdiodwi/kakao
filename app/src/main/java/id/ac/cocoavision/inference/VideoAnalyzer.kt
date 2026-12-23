package id.ac.cocoavision.inference

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import id.ac.cocoavision.domain.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

data class AnalysisProgress(val row: String, val side: String, val frame: Int, val frames: Int,
    val videoIndex: Int = 1, val videoCount: Int = 1) {
    val fraction: Float get() = if (frames > 0) (frame.toFloat() / frames).coerceIn(0f, 1f) else 0f
    val overallFraction: Float get() = if (videoCount > 0) ((videoIndex - 1 + fraction) / videoCount).coerceIn(0f, 1f) else 0f
}

class VideoAnalyzer(private val context: Context) {
    suspend fun analyze(row: RowSurvey, side: Side, samplingFps: Int = 30, progress: (AnalysisProgress) -> Unit): VideoAnalysis = withContext(Dispatchers.Default) {
        require(samplingFps in 1..30)
        val video = requireNotNull(row.video(side)) { "Video sisi ${side.label} belum tersedia." }
        val gpsMatcher = if (row.assignmentMode == AssignmentMode.GPS) {
            val samples = video.gpsSamples.takeIf { validateGpsTrace(it, video.durationMs) == null }.orEmpty()
            val trees = row.treeLocations.takeIf { it.size == row.treeCount && validateTreeLocations(it, row.treeCount) == null }.orEmpty()
            GpsMatcher(samples, trees)
        } else null
        val segments = video.segments.takeIf { all -> all.all { validateSegment(it, row.treeCount, video.durationMs, all) == null } }.orEmpty()
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, Uri.parse(video.uri))
            val frameCount = kotlin.math.ceil(video.durationMs / 1000.0 * samplingFps).toInt()
            require(frameCount in 1..216000) { "Video terlalu panjang untuk satu sesi. Maksimal dua jam pada 30 FPS." }
            progress(AnalysisProgress(row.name, side.label, 0, frameCount))
            val tracker = ByteTracker()
            val counter = TrackCounter()
            var skipped = 0; var processed = 0; var uncertainGps = 0
            var inferenceTotal = 0.0; var timedFrames = 0
            val gpsStatuses = mutableMapOf<GpsMatchStatus, Int>()
            val startedAt = System.nanoTime()
            OnnxFruitDetector(context).use { detector ->
                for (frame in 0 until frameCount) {
                    currentCoroutineContext().ensureActive()
                    val timestampUs = frame.toLong() * 1_000_000L / samplingFps
                    val timeMs = timestampUs / 1000
                    val bitmap = if (Build.VERSION.SDK_INT >= 27) {
                        retriever.getScaledFrameAtTime(timestampUs, MediaMetadataRetriever.OPTION_CLOSEST, 1280, 1280)
                    } else retriever.getFrameAtTime(timestampUs, MediaMetadataRetriever.OPTION_CLOSEST)
                    if (bitmap == null) { skipped++; tracker.update(emptyList(), timeMs) }
                    else {
                        try {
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
                            }
                            counter.observe(tracker.update(prediction.detections, timeMs), tree)
                        } finally { bitmap.recycle() }
                    }
                    if (frame % 3 == 0 || frame == frameCount - 1) progress(AnalysisProgress(row.name, side.label, frame + 1, frameCount))
                }
                require(processed > 0) { "Tidak ada frame video yang berhasil dibaca." }
                val counts = counter.finish()
                VideoAnalysis(
                    counts.total, counts.perTree, counts.unassigned, counts.visitedTrees, uncertainGps,
                    ProcessingMetrics(processed, skipped, (System.nanoTime() - startedAt) / 1_000_000,
                        if (timedFrames > 0) inferenceTotal / timedFrames else null, timedFrames, samplingFps, detector.modelBytes),
                    completedAt = System.currentTimeMillis(),
                    gpsStatusFrames = gpsStatuses.toMap(),
                )
            }
        } finally { retriever.release() }
    }
}

