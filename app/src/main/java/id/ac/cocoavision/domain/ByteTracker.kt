package id.ac.cocoavision.domain

import kotlin.math.*

data class TrackedDetection(val id: Int, val detection: Detection)

class ByteTracker(
    private val highThreshold: Float = .25f,
    private val lowThreshold: Float = .1f,
    private val newTrackThreshold: Float = .35f,
    private val lostBufferMs: Long = 1000,
) {
    init {
        require(lowThreshold > 0 && lowThreshold <= highThreshold && highThreshold <= newTrackThreshold && newTrackThreshold <= 1)
        require(lostBufferMs >= 0)
    }
    private enum class State { TENTATIVE, TRACKED, LOST, REMOVED }
    private class Track(val id: Int, detection: Detection, val startedAt: Long, var state: State) {
        val filter = BoxKalman(detection.box)
        var lastSeen = startedAt
        var detection = detection
        fun update(value: Detection, timeMs: Long) {
            filter.update(value.box)
            detection = value
            lastSeen = timeMs
            state = State.TRACKED
        }
    }
    private val tracks = mutableListOf<Track>()
    private var nextId = 1
    private var frame = 0
    private var previousTimeMs: Long? = null

    fun update(detections: List<Detection>, timeMs: Long): List<TrackedDetection> {
        require(timeMs >= 0 && (previousTimeMs == null || timeMs > requireNotNull(previousTimeMs))) { "Waktu frame harus meningkat." }
        previousTimeMs = timeMs
        frame++
        tracks.filter { timeMs - it.lastSeen > lostBufferMs }.forEach { it.state = State.REMOVED }
        val high = detections.filter { it.score >= highThreshold }
        val low = detections.filter { it.score >= lowThreshold && it.score < highThreshold }
        val pool = tracks.filter { it.state == State.TRACKED || it.state == State.LOST }
        pool.forEach { it.filter.predict(it.state == State.LOST) }
        val first = associate(pool, high, .8, fuseScore = true)
        first.matches.forEach { (t, d) -> pool[t].update(high[d], timeMs) }
        val remainingActive = first.unmatchedRows.map { pool[it] }.filter { it.state == State.TRACKED }
        val second = associate(remainingActive, low, .5, fuseScore = false)
        second.matches.forEach { (t, d) -> remainingActive[t].update(low[d], timeMs) }
        second.unmatchedRows.forEach { remainingActive[it].state = State.LOST }
        val remainingHigh = first.unmatchedColumns.map { high[it] }
        val tentative = tracks.filter { it.state == State.TENTATIVE }
        val confirmed = associate(tentative, remainingHigh, .7, fuseScore = true)
        confirmed.matches.forEach { (t, d) -> tentative[t].update(remainingHigh[d], timeMs) }
        confirmed.unmatchedRows.forEach { tentative[it].state = State.REMOVED }
        confirmed.unmatchedColumns.forEach { index ->
            val item = remainingHigh[index]
            if (item.score >= newTrackThreshold) tracks += Track(nextId++, item, timeMs, if (frame == 1) State.TRACKED else State.TENTATIVE)
        }
        val active = tracks.filter { it.state == State.TRACKED }
        val lost = tracks.filter { it.state == State.LOST }
        active.forEach { a ->
            lost.forEach { b ->
                if (a.filter.box().iou(b.filter.box()) > .85f) {
                    if (a.lastSeen - a.startedAt >= b.lastSeen - b.startedAt) b.state = State.REMOVED else a.state = State.REMOVED
                }
            }
        }
        tracks.removeAll { it.state == State.REMOVED }
        return tracks.filter { it.state == State.TRACKED && it.lastSeen == timeMs }.map { TrackedDetection(it.id, it.detection) }
    }

    private fun associate(items: List<Track>, detections: List<Detection>, threshold: Double, fuseScore: Boolean): Assignment {
        val costs = Array(items.size) { t -> DoubleArray(detections.size) { d ->
            val overlap = items[t].filter.box().iou(detections[d].box).toDouble()
            1.0 - overlap * if (fuseScore) detections[d].score.toDouble() else 1.0
        } }
        return linearAssignment(costs, detections.size, threshold)
    }
}

data class Assignment(val matches: List<Pair<Int, Int>>, val unmatchedRows: List<Int>, val unmatchedColumns: List<Int>)

fun linearAssignment(cost: Array<DoubleArray>, columns: Int, threshold: Double): Assignment {
    val rows = cost.size
    require(columns >= 0 && threshold.isFinite() && threshold >= 0)
    require(cost.all { it.size == columns && it.all(Double::isFinite) })
    if (rows == 0 || columns == 0) return Assignment(emptyList(), (0 until rows).toList(), (0 until columns).toList())
    val width = columns + rows
    val u = DoubleArray(rows + 1); val v = DoubleArray(width + 1)
    val p = IntArray(width + 1); val way = IntArray(width + 1)
    for (i in 1..rows) {
        p[0] = i
        var j0 = 0
        val best = DoubleArray(width + 1) { Double.POSITIVE_INFINITY }
        val used = BooleanArray(width + 1)
        do {
            used[j0] = true
            val i0 = p[j0]
            var delta = Double.POSITIVE_INFINITY; var j1 = 0
            for (j in 1..width) if (!used[j]) {
                val raw = if (j <= columns) cost[i0 - 1][j - 1] else threshold + 1e-8
                val value = (if (raw <= threshold || j > columns) raw else 1e6) - u[i0] - v[j]
                if (value < best[j]) { best[j] = value; way[j] = j0 }
                if (best[j] < delta) { delta = best[j]; j1 = j }
            }
            for (j in 0..width) if (used[j]) { u[p[j]] += delta; v[j] -= delta } else best[j] -= delta
            j0 = j1
        } while (p[j0] != 0)
        do { val previous = way[j0]; p[j0] = p[previous]; j0 = previous } while (j0 != 0)
    }
    val matched = (1..columns).mapNotNull { j ->
        val i = p[j] - 1
        if (i >= 0 && cost[i][j - 1] <= threshold) i to j - 1 else null
    }
    val matchedRows = matched.map { it.first }.toSet(); val matchedColumns = matched.map { it.second }.toSet()
    return Assignment(matched, (0 until rows).filterNot { it in matchedRows }, (0 until columns).filterNot { it in matchedColumns })
}

private class BoxKalman(initial: Box) {
    private val mean = DoubleArray(8)
    private var covariance = Array(8) { DoubleArray(8) }
    init {
        val measurement = measurement(initial)
        measurement.copyInto(mean)
        val h = measurement[3]
        val std = doubleArrayOf(2 * h / 20, 2 * h / 20, 1e-2, 2 * h / 20, 10 * h / 160, 10 * h / 160, 1e-5, 10 * h / 160)
        for (i in 0..7) covariance[i][i] = std[i] * std[i]
    }
    fun predict(lost: Boolean) {
        if (lost) mean[7] = 0.0
        val transition = identity(8)
        for (i in 0..3) { transition[i][i + 4] = 1.0; mean[i] += mean[i + 4] }
        covariance = multiply(multiply(transition, covariance), transpose(transition))
        val h = mean[3].coerceAtLeast(1.0)
        val std = doubleArrayOf(h / 20, h / 20, 1e-2, h / 20, h / 160, h / 160, 1e-5, h / 160)
        for (i in 0..7) covariance[i][i] += std[i] * std[i]
    }
    fun update(box: Box) {
        val h = mean[3].coerceAtLeast(1.0)
        val innovation = Array(4) { i -> DoubleArray(4) { j -> covariance[i][j] } }
        val std = doubleArrayOf(h / 20, h / 20, .1, h / 20)
        for (i in 0..3) innovation[i][i] += std[i] * std[i]
        val cross = Array(8) { i -> DoubleArray(4) { j -> covariance[i][j] } }
        val gain = multiply(cross, inverse(innovation))
        val observation = measurement(box)
        val delta = DoubleArray(4) { observation[it] - mean[it] }
        for (i in 0..7) mean[i] += (0..3).sumOf { gain[i][it] * delta[it] }
        val reduction = multiply(multiply(gain, innovation), transpose(gain))
        covariance = Array(8) { i -> DoubleArray(8) { j ->
            val value = ((covariance[i][j] - reduction[i][j]) + (covariance[j][i] - reduction[j][i])) / 2
            if (i == j) value.coerceAtLeast(1e-10) else value
        } }
    }
    fun box(): Box {
        val height = mean[3].coerceAtLeast(1.0)
        val width = (mean[2] * height).coerceAtLeast(1.0)
        return Box((mean[0] - width / 2).toFloat(), (mean[1] - height / 2).toFloat(), (mean[0] + width / 2).toFloat(), (mean[1] + height / 2).toFloat())
    }
    private fun measurement(box: Box): DoubleArray {
        val height = box.height.toDouble().coerceAtLeast(1e-3)
        return doubleArrayOf((box.left + box.right) / 2.0, (box.top + box.bottom) / 2.0, box.width / height, height)
    }
}

private fun identity(size: Int) = Array(size) { i -> DoubleArray(size) { j -> if (i == j) 1.0 else 0.0 } }
private fun transpose(matrix: Array<DoubleArray>) = Array(matrix[0].size) { i -> DoubleArray(matrix.size) { j -> matrix[j][i] } }
private fun multiply(a: Array<DoubleArray>, b: Array<DoubleArray>) = Array(a.size) { i -> DoubleArray(b[0].size) { j -> a[i].indices.sumOf { k -> a[i][k] * b[k][j] } } }
private fun inverse(matrix: Array<DoubleArray>): Array<DoubleArray> {
    val size = matrix.size
    val a = Array(size) { i -> DoubleArray(size * 2) { j -> if (j < size) matrix[i][j] else if (j - size == i) 1.0 else 0.0 } }
    for (column in 0 until size) {
        val pivot = (column until size).maxBy { abs(a[it][column]) }
        val row = a[pivot]; a[pivot] = a[column]; a[column] = row
        require(abs(a[column][column]) > 1e-15) { "Kalman covariance tidak dapat diinvers." }
        val divisor = a[column][column]
        for (j in 0 until size * 2) a[column][j] /= divisor
        for (i in 0 until size) if (i != column) {
            val factor = a[i][column]
            for (j in 0 until size * 2) a[i][j] -= factor * a[column][j]
        }
    }
    return Array(size) { i -> DoubleArray(size) { j -> a[i][j + size] } }
}

