package id.ac.cocoavision.domain

import java.math.BigDecimal
import java.math.RoundingMode
import kotlinx.serialization.Serializable

@Serializable
enum class Side(val label: String) {
    RIGHT("Kanan"), LEFT("Kiri");
    val opposite: Side get() = if (this == RIGHT) LEFT else RIGHT
}

@Serializable
data class HarvestParameters(val productivity: Double, val hoursPerDay: Double, val targetDays: Int,
    val productivityReference: ProductivityReference? = null) {
    fun validate(): String? = when {
        !productivity.isFinite() || productivity <= 0 -> "Produktivitas harus lebih dari nol."
        !hoursPerDay.isFinite() || hoursPerDay <= 0 || hoursPerDay > 24 -> "Jam efektif harus lebih dari nol dan paling banyak 24 jam per hari."
        targetDays <= 0 -> "Target hari harus berupa bilangan bulat lebih dari nol."
        productivityReference?.validate() != null -> productivityReference?.validate()
        productivityReference != null && productivity != productivityReference.podsPerPersonDay / productivityReference.assumedHoursPerDay -> "Nilai Q tidak sesuai konversi sumber acuannya."
        else -> null
    }

    fun workersFor(totalRipe: Long): Int {
        require(validate() == null) { validate().orEmpty() }
        require(totalRipe >= 0)
        val capacity = BigDecimal.valueOf(productivity)
            .multiply(BigDecimal.valueOf(hoursPerDay))
            .multiply(BigDecimal.valueOf(targetDays.toLong()))
        return BigDecimal.valueOf(totalRipe).divide(capacity, 0, RoundingMode.CEILING).intValueExact()
    }
}

@Serializable
data class FruitCounts(val ripe: Long, val unripe: Long, val rotten: Long) {
    init { require(ripe >= 0 && unripe >= 0 && rotten >= 0) }
    operator fun plus(other: FruitCounts) = FruitCounts(
        Math.addExact(ripe, other.ripe),
        Math.addExact(unripe, other.unripe),
        Math.addExact(rotten, other.rotten),
    )
    companion object { val Zero = FruitCounts(0, 0, 0) }
}

@Serializable
data class TreeSegment(val treeNumber: Int, val startMs: Long, val endMs: Long)

@Serializable
data class VideoSurvey(
    val uri: String,
    val name: String,
    val durationMs: Long,
    val width: Int,
    val height: Int,
    val frameRate: Double? = null,
    val segments: List<TreeSegment> = emptyList(),
    val counts: Map<Int, FruitCounts>? = null,
    val gpsSamples: List<GpsSample> = emptyList(),
    val gpsSource: String? = null,
    val analysis: VideoAnalysis? = null,
    val acceptedAt: Long? = null,
    val rotationDegrees: Int = 0,
    val sha256: String? = null,
    val sourceUri: String? = null,
    val gpsStatus: String = "tidak_dicatat",
) {
    fun hasAllTrees(treeCount: Int): Boolean =
        (1..treeCount).all { tree -> segments.count { it.treeNumber == tree } == 1 } &&
            segments.size == treeCount &&
            segments.all { validateSegment(it, treeCount, durationMs, segments) == null }
}

@Serializable
data class RowSurvey(
    val id: String,
    val name: String,
    val treeCount: Int,
    val right: VideoSurvey? = null,
    val left: VideoSurvey? = null,
    val treeLocations: List<TreeLocation> = emptyList(),
    val assignmentMode: AssignmentMode = AssignmentMode.MANUAL,
    val mappedTrees: List<MappedTree> = emptyList(),
    val reviewedAt: Long? = null,
    val lastError: String? = null,
) {
    fun video(side: Side): VideoSurvey? = if (side == Side.RIGHT) right else left
    fun withVideo(side: Side, video: VideoSurvey): RowSurvey =
        if (side == Side.RIGHT) copy(right = video, reviewedAt = null, lastError = null) else copy(left = video, reviewedAt = null, lastError = null)
    fun withAssignmentMode(mode: AssignmentMode): RowSurvey = if (mode == assignmentMode) this else copy(
        assignmentMode = mode,
        right = right?.copy(counts = null, analysis = null),
        left = left?.copy(counts = null, analysis = null),
    )
    val isReady: Boolean get() = listOf(right, left).all {
        it != null && it.durationMs > 0 && it.width > 0 && it.height > 0
    }
    fun hasTreeAssignments(side: Side): Boolean = when (assignmentMode) {
        AssignmentMode.MANUAL -> video(side)?.hasAllTrees(treeCount) == true
        AssignmentMode.GPS -> treeLocations.size == treeCount && validateTreeLocations(treeLocations, treeCount) == null &&
            video(side)?.let { validateGpsTrace(it.gpsSamples, it.durationMs) == null } == true
        AssignmentMode.ROW -> false
    }
    fun countsForTree(tree: Int): FruitCounts? {
        if (tree !in 1..treeCount) return null
        val first = right?.analysis?.perTree?.get(tree) ?: right?.counts?.get(tree) ?: return null
        val second = left?.analysis?.perTree?.get(tree) ?: left?.counts?.get(tree) ?: return null
        return first + second
    }
    val totalCounts: FruitCounts? get() {
        if (assignmentMode == AssignmentMode.ROW && (!isReady || right?.analysis?.metrics?.processedFrames?.let { it <= 0 } == true || left?.analysis?.metrics?.processedFrames?.let { it <= 0 } == true)) return null
        if (right?.analysis != null && left?.analysis != null) return right.analysis.total + left.analysis.total
        if (!isReady || !Side.entries.all(::hasTreeAssignments)) return null
        return (1..treeCount).map { countsForTree(it) ?: return null }.fold(FruitCounts.Zero, FruitCounts::plus)
    }
    val workflowStatus: String get() = when {
        reviewedAt != null && totalCounts != null -> "Selesai"
        totalCounts != null -> "Perlu ditinjau"
        lastError != null -> "Pengolahan gagal"
        isReady -> "Siap diproses"
        right != null || left != null -> "Rekaman belum lengkap"
        else -> "Belum direkam"
    }
}

@Serializable
data class Observation(
    val id: String,
    val farm: String,
    val block: String,
    val expectedRows: Int,
    val parameters: HarvestParameters,
    val createdAt: Long,
    val updatedAt: Long,
    val rows: List<RowSurvey> = emptyList(),
    val gardenId: String? = null,
    val mapVersionId: String? = null,
    val mapVersionNumber: Int? = null,
    val mapSourceSha256: String? = null,
    val snapshotTrees: List<MappedTree> = emptyList(),
    val finalReport: FinalReport? = null,
    val archivedAt: Long? = null,
    val modelId: String? = null,
    val configId: String? = null,
    val coverageDirectionConfirmedAt: Long? = null,
    val configSnapshot: String? = null,
    val appVersion: String? = null,
    val deviceInfo: String? = null,
    val parameterNote: String? = null,
) {
    val totalCounts: FruitCounts? get() {
        if (rows.size != expectedRows) return null
        return rows.map { it.totalCounts ?: return null }.fold(FruitCounts.Zero, FruitCounts::plus)
    }
    val uploadedVideos: Int get() = rows.sumOf { listOfNotNull(it.right, it.left).size }
    val expectedVideos: Int get() = expectedRows * 2
    val completedRows: Int get() = rows.count { it.reviewedAt != null && it.totalCounts != null }
    val canFinalize: Boolean get() = mapVersionId != null && expectedRows > 0 && rows.size == expectedRows && completedRows == expectedRows
    val isReady: Boolean get() = expectedRows > 0 && rows.size == expectedRows && rows.all { it.isReady }
    val status: String get() = when {
        finalReport != null -> "Selesai"
        canFinalize -> "Siap diselesaikan"
        totalCounts != null -> "Perlu ditinjau"
        isReady -> "Siap diproses"
        else -> "Draf pengamatan"
    }
}

fun validateSegment(segment: TreeSegment, treeCount: Int, durationMs: Long, existing: List<TreeSegment>): String? = when {
    segment.treeNumber !in 1..treeCount -> "Nomor pohon tidak ada pada baris ini."
    segment.startMs < 0 || segment.endMs > durationMs -> "Penanda harus berada dalam durasi video."
    segment.endMs <= segment.startMs -> "Waktu akhir harus lebih besar dari waktu awal."
    existing.any { it.treeNumber != segment.treeNumber && segment.startMs < it.endMs && segment.endMs > it.startMs } ->
        "Rentang waktu bertumpuk dengan pohon lain. Periksa batas antar pohon."
    else -> null
}

fun parseDecimal(text: String): Double? = text.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() }

fun parseTimestampMs(text: String): Long? {
    val number = text.trim().replace(',', '.').toBigDecimalOrNull() ?: return null
    if (number < BigDecimal.ZERO) return null
    return runCatching { number.multiply(BigDecimal(1000)).setScale(0, RoundingMode.HALF_UP).longValueExact() }.getOrNull()
}

