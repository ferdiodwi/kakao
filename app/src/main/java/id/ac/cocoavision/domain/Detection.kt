package id.ac.cocoavision.domain

import kotlin.math.*
import kotlinx.serialization.Serializable

data class Box(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    val width get() = (right - left).coerceAtLeast(0f)
    val height get() = (bottom - top).coerceAtLeast(0f)
    fun iou(other: Box): Float {
        val area = (min(right, other.right) - max(left, other.left)).coerceAtLeast(0f) *
            (min(bottom, other.bottom) - max(top, other.top)).coerceAtLeast(0f)
        val union = width * height + other.width * other.height - area
        return if (union > 0) area / union else 0f
    }
}

data class Detection(val box: Box, val classId: Int, val score: Float)

class LetterboxTransform(val originalWidth: Int, val originalHeight: Int, val inputSize: Int = 640) {
    init { require(originalWidth > 0 && originalHeight > 0 && inputSize > 0) }
    private val scale = min(inputSize.toDouble() / originalWidth, inputSize.toDouble() / originalHeight)
    val resizedWidth = (originalWidth * scale).roundToInt().coerceIn(1, inputSize)
    val resizedHeight = (originalHeight * scale).roundToInt().coerceIn(1, inputSize)
    val left = (inputSize - resizedWidth) / 2
    val top = (inputSize - resizedHeight) / 2

    fun restore(box: Box): Box {
        val scaleX = resizedWidth.toFloat() / originalWidth
        val scaleY = resizedHeight.toFloat() / originalHeight
        return Box(
            ((box.left - left) / scaleX).coerceIn(0f, originalWidth.toFloat()),
            ((box.top - top) / scaleY).coerceIn(0f, originalHeight.toFloat()),
            ((box.right - left) / scaleX).coerceIn(0f, originalWidth.toFloat()),
            ((box.bottom - top) / scaleY).coerceIn(0f, originalHeight.toFloat()),
        )
    }
}

fun suppressOverlaps(detections: List<Detection>, threshold: Float = .45f, limit: Int = 300): List<Detection> {
    val selected = mutableListOf<Detection>()
    detections.sortedByDescending { it.score }.forEach { item ->
        if (selected.size < limit && selected.none { it.classId == item.classId && it.box.iou(item.box) > threshold }) selected += item
    }
    return selected
}

fun decodeYolo(output: Array<FloatArray>, originalWidth: Int, originalHeight: Int, minScore: Float = .1f): List<Detection> {
    require(minScore.isFinite() && minScore > 0f && minScore <= 1f)
    require(output.size == 7 && output.all { it.size == 8400 }) { "Keluaran model tidak sesuai [7, 8400]." }
    val transform = LetterboxTransform(originalWidth, originalHeight)
    val detections = buildList {
        for (index in output[0].indices) {
            if ((4..6).any { !output[it][index].isFinite() || output[it][index] !in 0f..1f }) continue
            val classId = (0..2).maxBy { output[it + 4][index] }
            val confidence = output[classId + 4][index]
            if (confidence < minScore) continue
            val cx = output[0][index]; val cy = output[1][index]
            val width = output[2][index]; val height = output[3][index]
            if (!cx.isFinite() || !cy.isFinite() || !width.isFinite() || !height.isFinite() || width <= 0 || height <= 0) continue
            val box = transform.restore(Box(cx - width / 2, cy - height / 2, cx + width / 2, cy + height / 2))
            if (box.width > 0 && box.height > 0) add(Detection(box, classId, confidence))
        }
    }
    return suppressOverlaps(detections)
}

@Serializable
data class ProcessingMetrics(
    val processedFrames: Int, val skippedFrames: Int, val elapsedMs: Long,
    val meanInferenceMs: Double?, val timedFrames: Int,
    val samplingFps: Int, val modelBytes: Long,
    val measuredPipelineMs: Double? = null,
    val frameStride: Int = 1,
) {
    val endToEndFps: Double? get() = if (elapsedMs > 0) processedFrames * 1000.0 / elapsedMs else null
    val inferenceFps: Double? get() = meanInferenceMs?.takeIf { it > 0 }?.let { 1000.0 / it }
    val pipelineFps: Double? get() = measuredPipelineMs?.takeIf { it > 0 }?.let { timedFrames * 1000.0 / it }
}

@Serializable
data class TrackAudit(val id: Int, val firstMs: Long, val lastMs: Long, val finalClass: Int,
    val classObservations: List<Int>, val summedConfidence: List<Double>)

@Serializable
data class VideoAnalysis(
    val total: FruitCounts,
    val perTree: Map<Int, FruitCounts>,
    val unassigned: FruitCounts,
    val visitedTrees: Set<Int>,
    val uncertainGpsFrames: Int,
    val metrics: ProcessingMetrics,
    val modelName: String = "best.onnx",
    val trackerName: String = "ByteTrack Kotlin (eksperimental)",
    val completedAt: Long,
    val gpsStatusFrames: Map<GpsMatchStatus, Int> = emptyMap(),
    val trackAuditPath: String? = null,
    val modelSha256: String? = null,
    val configId: String? = null,
)

