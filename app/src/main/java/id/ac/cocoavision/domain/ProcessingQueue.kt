package id.ac.cocoavision.domain

import kotlinx.coroutines.CancellationException

data class QueuedRow(val sessionId: String, val rowId: String)
data class QueueFailure(val item: QueuedRow, val message: String)
data class QueueSummary(val succeeded: List<QueuedRow>, val failed: List<QueueFailure>)

fun RowSurvey.hasProcessedSide(side: Side): Boolean = video(side)?.analysis?.metrics?.processedFrames?.let { it > 0 } == true

fun processingQueue(sessions: List<Observation>, selectedIds: Set<String>): List<QueuedRow> = sessions
    .filter { it.id in selectedIds && it.mapVersionId != null && it.finalReport == null && it.archivedAt == null }
    .sortedWith(compareBy<Observation> { it.createdAt }.thenBy { it.id })
    .flatMap { session -> session.rows.filter { it.isReady && it.totalCounts == null }.map { QueuedRow(session.id, it.id) } }

/** Commit each side before starting the next; only an unfinished side is retried. */
suspend fun processSavedRow(
    initial: RowSurvey,
    analyze: suspend (RowSurvey, Side) -> VideoAnalysis,
    persist: suspend (RowSurvey) -> Unit,
): RowSurvey {
    require(initial.isReady) { "Lengkapi video kanan dan kiri sebelum mengolah baris." }
    var row = initial.copy(reviewedAt = null, lastError = null)
    for (side in Side.entries) {
        if (row.hasProcessedSide(side)) continue
        val result = analyze(row, side)
        require(result.metrics.processedFrames > 0) { "Tidak ada frame yang berhasil diproses." }
        row = row.withVideo(side, requireNotNull(row.video(side)).copy(analysis = result, counts = null))
        persist(row)
    }
    require(row.totalCounts != null) { "Hasil kedua sisi belum lengkap." }
    return row
}

/** One failed row does not discard completed rows or stop other blocks. */
suspend fun runProcessingQueue(
    items: List<QueuedRow>,
    process: suspend (QueuedRow) -> Unit,
    failed: suspend (QueuedRow, Exception) -> Unit,
): QueueSummary {
    val successes = mutableListOf<QueuedRow>(); val failures = mutableListOf<QueueFailure>()
    for (item in items) {
        try { process(item); successes += item }
        catch (cancelled: CancellationException) { throw cancelled }
        catch (error: Exception) {
            failed(item, error)
            failures += QueueFailure(item, error.message ?: "Pengolahan gagal.")
        }
    }
    return QueueSummary(successes, failures)
}
