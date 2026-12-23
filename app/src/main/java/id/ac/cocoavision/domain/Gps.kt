package id.ac.cocoavision.domain

import kotlin.math.*
import kotlinx.serialization.Serializable

@Serializable
data class TreeLocation(val treeNumber: Int, val latitude: Double, val longitude: Double, val accuracyMeters: Double? = null)

@Serializable
data class GpsSample(val timeMs: Long, val latitude: Double, val longitude: Double, val accuracyMeters: Double? = null)

@Serializable
enum class AssignmentMode { MANUAL, GPS, ROW }

@Serializable
data class GpsSettings(val maxFixGapMs: Long = 2500, val maxCameraDistanceMeters: Double = 12.0) {
    init {
        require(maxFixGapMs >= 0)
        require(maxCameraDistanceMeters.isFinite() && maxCameraDistanceMeters > 0)
    }
}

enum class GpsMatchStatus { CLEAR_NEAREST, AMBIGUOUS, NO_TRACE, STALE_FIX, UNKNOWN_ACCURACY, TOO_FAR, NO_TREES }

data class GpsMatch(
    val candidateTree: Int?, val status: GpsMatchStatus,
    val distanceMeters: Double? = null, val accuracyMeters: Double? = null,
    val fixTimeMs: Long? = null, val fixGapMs: Long? = null,
) {
    val assignedTree: Int? get() = candidateTree.takeIf { status == GpsMatchStatus.CLEAR_NEAREST }
}

fun validCoordinate(latitude: Double, longitude: Double): Boolean =
    latitude.isFinite() && longitude.isFinite() && latitude in -90.0..90.0 && longitude in -180.0..180.0

fun validAccuracy(value: Double?): Boolean = value == null || (value.isFinite() && value > 0)

fun distanceMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
    val latitudeDelta = Math.toRadians(lat2 - lat1)
    val longitudeDelta = Math.toRadians(lon2 - lon1)
    val a = sin(latitudeDelta / 2).pow(2) + cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(longitudeDelta / 2).pow(2)
    return 6371008.8 * 2 * atan2(sqrt(a.coerceIn(0.0, 1.0)), sqrt((1 - a).coerceIn(0.0, 1.0)))
}

class GpsMatcher(samples: List<GpsSample>, trees: List<TreeLocation>, private val settings: GpsSettings = GpsSettings()) {
    private val samples = samples.toList()
    private val trees = trees.toList()
    private val matches = mutableMapOf<Int, GpsMatch>()

    init {
        require(samples.all { it.timeMs >= 0 && validCoordinate(it.latitude, it.longitude) && validAccuracy(it.accuracyMeters) }) { "Jejak GPS tidak valid." }
        require(samples.zipWithNext().all { (a, b) -> a.timeMs < b.timeMs }) { "Waktu GPS harus berurutan dan tidak berulang." }
        require(validateTreeLocations(trees, trees.maxOfOrNull { it.treeNumber } ?: 0) == null) { "Koordinat pohon tidak valid." }
    }

    fun match(timeMs: Long): GpsMatch {
        require(timeMs >= 0)
        if (trees.isEmpty()) return GpsMatch(null, GpsMatchStatus.NO_TREES)
        if (samples.isEmpty()) return GpsMatch(null, GpsMatchStatus.NO_TRACE)
        val found = samples.binarySearch { it.timeMs.compareTo(timeMs) }
        val insertion = if (found >= 0) found else -found - 1
        val index = listOf(insertion - 1, insertion).filter { it in samples.indices }.minBy { abs(samples[it].timeMs - timeMs) }
        val sample = samples[index]
        val gap = abs(sample.timeMs - timeMs)
        if (gap > settings.maxFixGapMs) return GpsMatch(null, GpsMatchStatus.STALE_FIX,
            accuracyMeters = sample.accuracyMeters, fixTimeMs = sample.timeMs, fixGapMs = gap)
        return matches.getOrPut(index) { matchPosition(sample) }.copy(fixTimeMs = sample.timeMs, fixGapMs = gap)
    }

    private fun matchPosition(sample: GpsSample): GpsMatch {
        val distances = trees.map { it to distanceMeters(sample.latitude, sample.longitude, it.latitude, it.longitude) }
        val nearest = distances.minBy { it.second }
        fun result(status: GpsMatchStatus) = GpsMatch(nearest.first.treeNumber, status, nearest.second, sample.accuracyMeters)
        if (nearest.second > settings.maxCameraDistanceMeters) return result(GpsMatchStatus.TOO_FAR)
        val accuracy = sample.accuracyMeters ?: return result(GpsMatchStatus.UNKNOWN_ACCURACY)
        if (trees.any { it.accuracyMeters == null }) return result(GpsMatchStatus.UNKNOWN_ACCURACY)
        val upperDistance = nearest.second + accuracy + requireNotNull(nearest.first.accuracyMeters)
        val insideRange = upperDistance < settings.maxCameraDistanceMeters
        val separated = distances.all { (tree, distance) ->
            tree.treeNumber == nearest.first.treeNumber || upperDistance < distance - accuracy - requireNotNull(tree.accuracyMeters)
        }
        return result(if (insideRange && separated) GpsMatchStatus.CLEAR_NEAREST else GpsMatchStatus.AMBIGUOUS)
    }
}

fun matchGps(timeMs: Long, samples: List<GpsSample>, trees: List<TreeLocation>, settings: GpsSettings = GpsSettings()): GpsMatch =
    GpsMatcher(samples, trees, settings).match(timeMs)

data class TimedGpsMatch(val timeMs: Long, val match: GpsMatch)

fun previewGpsTrace(durationMs: Long, matcher: GpsMatcher): List<TimedGpsMatch> {
    require(durationMs in 1..7_200_000) { "Pratinjau GPS mendukung video sampai dua jam." }
    return (0L until durationMs step 1000).map { TimedGpsMatch(it, matcher.match(it)) }
}

fun validateTreeLocations(locations: List<TreeLocation>, treeCount: Int): String? = when {
    locations.any { it.treeNumber !in 1..treeCount } -> "Nomor pohon berada di luar daftar baris."
    locations.map { it.treeNumber }.distinct().size != locations.size -> "Nomor pohon berulang pada koordinat."
    locations.any { !validCoordinate(it.latitude, it.longitude) || !validAccuracy(it.accuracyMeters) } -> "Koordinat atau ketelitian pohon tidak valid."
    locations.map { it.latitude to it.longitude }.distinct().size != locations.size -> "Dua pohon memiliki koordinat persis sama. Periksa pengukurannya."
    else -> null
}

fun validateGpsTrace(samples: List<GpsSample>, durationMs: Long): String? = when {
    durationMs <= 0 -> "Durasi video harus lebih dari nol."
    samples.isEmpty() -> "Jejak GPS masih kosong. Rekam video + GPS atau impor CSV jejak GPS."
    samples.any { it.timeMs < 0 || (it.timeMs > durationMs && it.timeMs - durationMs > 1000) } -> "Waktu GPS berada di luar durasi video. time_ms harus dihitung dari awal video."
    samples.any { !validCoordinate(it.latitude, it.longitude) || !validAccuracy(it.accuracyMeters) } -> "Ada koordinat atau ketelitian GPS yang tidak valid."
    samples.zipWithNext().any { (a, b) -> b.timeMs <= a.timeMs } -> "Waktu GPS harus berurutan dan tidak boleh berulang."
    else -> null
}

