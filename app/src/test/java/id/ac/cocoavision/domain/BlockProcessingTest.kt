package id.ac.cocoavision.domain

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class BlockProcessingTest {
    private fun video(row: Int, side: Side) = VideoSurvey("content://video/$row/${side.name}", "baris-$row-${side.name}.mp4", 2000, 1920, 1080)
    private fun row(number: Int) = RowSurvey("row-$number", "Baris $number", 10,
        right = video(number, Side.RIGHT), left = video(number, Side.LEFT), assignmentMode = AssignmentMode.GPS)
    private fun block(rows: List<RowSurvey> = (1..3).map(::row)) =
        Observation("block", "Kebun", "Lahan 1", 3, HarvestParameters(10.0, 1.0, 1), 1, 1, rows)
    private fun result(counts: FruitCounts = FruitCounts(1, 100, 50)) = VideoAnalysis(
        counts, emptyMap(), counts, emptySet(), 0,
        ProcessingMetrics(60, 0, 1000, 10.0, 50, 30, 12_239_947), completedAt = 1,
    )

    @Test fun sixVideosAreReadyForCountingWithoutTreeCoordinatesOrSegments() {
        val item = block()
        assertTrue(item.isReady)
        assertEquals(6, item.uploadedVideos)
        assertEquals(6, item.expectedVideos)
        assertNull(item.totalCounts)
        item.rows.forEach { row -> Side.entries.forEach { assertFalse(row.hasTreeAssignments(it)) } }
    }

    @Test fun twoCompleteRowsCannotStartTheCountingOfAThreeRowBlock() = runBlocking {
        val item = block(listOf(row(1), row(2)))
        assertFalse(item.isReady)
        assertEquals(4, item.uploadedVideos)
        var calls = 0
        try {
            analyzeBlock(item) { _, _ -> calls++; result() }
            fail("Penghitungan seharusnya menunggu seluruh baris.")
        } catch (_: IllegalArgumentException) { }
        assertEquals(0, calls)
    }

    @Test fun theMissingSixthVideoKeepsTheBlockPending() = runBlocking {
        val item = block(listOf(row(1), row(2), row(3).copy(left = null)))
        assertFalse(item.isReady)
        assertEquals(5, item.uploadedVideos)
        var called = false
        try {
            analyzeBlock(item) { _, _ -> called = true; result() }
            fail("Video keenam harus tersedia sebelum penghitungan.")
        } catch (_: IllegalArgumentException) { }
        assertFalse(called)
        assertNull(item.totalCounts)
    }

    @Test fun allSixVideosRunInOrderAndOnlyRipeFruitDeterminesWorkers() = runBlocking {
        val item = block()
        val order = mutableListOf<Pair<String, Side>>()
        val completed = analyzeBlock(item) { row, side -> order += row.id to side; result() }
        assertEquals((1..3).flatMap { number -> Side.entries.map { "row-$number" to it } }, order)
        assertEquals(FruitCounts(6, 600, 300), completed.totalCounts)
        assertEquals(1, completed.parameters.workersFor(requireNotNull(completed.totalCounts).ripe))
        assertEquals(3, completed.rows.sumOf { completed.parameters.workersFor(requireNotNull(it.totalCounts).ripe) })
        assertNull(item.totalCounts)
        completed.rows.forEach { row ->
            assertEquals(2L, row.totalCounts?.ripe)
            assertNull(row.countsForTree(1))
        }
    }

    @Test fun failureInTheLastRowDoesNotReturnAPartlyUpdatedBlock() = runBlocking {
        val old = result(FruitCounts(5, 0, 0))
        val item = block().let { source -> source.copy(rows = source.rows.map { row -> row.copy(
            right = row.right?.copy(analysis = old), left = row.left?.copy(analysis = old)) }) }
        var calls = 0
        try {
            analyzeBlock(item) { _, _ ->
                calls++
                check(calls < 5) { "Video tidak dapat dibaca." }
                result()
            }
            fail("Kegagalan video harus menghentikan sesi.")
        } catch (_: IllegalStateException) { }
        assertEquals(5, calls)
        assertEquals(FruitCounts(30, 0, 0), item.totalCounts)
        assertTrue(item.rows.all { it.right?.analysis == old && it.left?.analysis == old })
    }

    @Test fun cancellationPropagatesBeforeACompletedBlockIsReturned() = runBlocking {
        val item = block()
        var calls = 0
        try {
            analyzeBlock(item) { _, _ ->
                calls++
                if (calls == 2) throw CancellationException("Dibatalkan pengguna")
                result()
            }
            fail("Pembatalan tidak boleh dianggap sebagai hasil selesai.")
        } catch (_: CancellationException) { }
        assertEquals(2, calls)
        assertNull(item.totalCounts)
    }

    @Test fun invalidVideoMetadataDoesNotBecomeAReadyRow() {
        assertFalse(row(1).copy(right = video(1, Side.RIGHT).copy(durationMs = 0)).isReady)
        assertFalse(row(1).copy(left = video(1, Side.LEFT).copy(width = 0)).isReady)
    }
}
