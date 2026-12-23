package id.ac.cocoavision.domain

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class ProcessingQueueTest {
    private fun result(n: Long) = VideoAnalysis(FruitCounts(n, 1, 0), emptyMap(), FruitCounts(n, 1, 0), emptySet(), 0,
        ProcessingMetrics(11, 0, 100, 5.0, 1, 30, 1024), completedAt = 1)
    private fun row(id: String = "row"): RowSurvey {
        val video = VideoSurvey("content://test/$id", "test.mp4", 1000, 1920, 1080)
        return RowSurvey(id, id, 1, right = video, left = video.copy(uri = video.uri + "left"), assignmentMode = AssignmentMode.ROW)
    }
    private fun session(id: String = "s", time: Long = 1) = Observation(id, "Kebun fixture", id, 1,
        HarvestParameters(25.0, 4.0, 1), time, time, listOf(row("$id-row")), mapVersionId = "map")

    @Test fun enteredParametersAreSnapshottedAndUsedSeparatelyForEachSession() {
        val map = GardenMap("map", 1, listOf(MappedTree("A", "R1", "P1", -6.0, 110.0)), "fixture.csv", "test", "checksum", 1)
        val garden = Garden("g", "Kebun fixture", "", "", 1, listOf(map))
        val first = createMappedSurvey("s1", garden, "A", HarvestParameters(55.0, 7.0, 3), 1)
        val second = createMappedSurvey("s2", garden, "A", HarvestParameters(100.0, 4.0, 1), 2)
        assertEquals(HarvestParameters(55.0, 7.0, 3), first.parameters)
        assertEquals(HarvestParameters(100.0, 4.0, 1), second.parameters)
        assertEquals(1, first.parameters.workersFor(701)); assertEquals(2, second.parameters.workersFor(701))
    }
    @Test fun onlySelectedActiveMappedSessionsWithCompletePairsAreQueued() {
        val valid = session("valid")
        val missing = session("missing").let { it.copy(rows = listOf(it.rows.single().copy(left = null))) }
        val final = session("final").copy(finalReport = FinalReport(FruitCounts.Zero, 0, 1, 1, 1))
        val archived = session("archived").copy(archivedAt = 2)
        val old = session("old").copy(mapVersionId = null)
        val unselected = session("unselected")
        val all = listOf(valid, missing, final, archived, old, unselected)
        assertEquals(listOf(QueuedRow("valid", "valid-row")), processingQueue(all, all.map { it.id }.toSet() - "unselected"))
    }
    @Test fun queueOrdersSessionsAndKeepsBothBlocksSeparate() {
        val a = session("a", 1); val b = session("b", 2)
        val plan = processingQueue(listOf(b, a), setOf("a", "b"))
        assertEquals(listOf(QueuedRow("a", "a-row"), QueuedRow("b", "b-row")), plan)
        assertTrue(processingQueue(listOf(a, b), emptySet()).isEmpty())
    }
    @Test fun alreadyProcessedRowsAreNotQueuedEvenBeforeReview() {
        val s = session()
        val r = s.rows.single().let { it.copy(right = it.right!!.copy(analysis = result(2)), left = it.left!!.copy(analysis = result(3))) }
        assertNull(r.reviewedAt); assertEquals(5L, r.totalCounts!!.ripe)
        assertTrue(processingQueue(listOf(s.copy(rows = listOf(r))), setOf(s.id)).isEmpty())
    }
    @Test fun rightResultIsCommittedBeforeLeftAndFinalRowStillNeedsReview() = runBlocking {
        val commits = mutableListOf<RowSurvey>(); val visited = mutableListOf<Side>()
        val finished = processSavedRow(row(), analyze = { _, side ->
            if (side == Side.LEFT) assertNotNull(commits.single().right!!.analysis)
            visited += side; result(if (side == Side.RIGHT) 2 else 3)
        }, persist = { commits += it })
        assertEquals(listOf(Side.RIGHT, Side.LEFT), visited); assertEquals(2, commits.size)
        assertEquals(FruitCounts(5, 2, 0), finished.totalCounts); assertNull(finished.reviewedAt)
    }
    @Test fun failedLeftRetainsRightAndRetryOnlyProcessesMissingSide() = runBlocking {
        var saved = row()
        try {
            processSavedRow(saved, analyze = { _, side -> if (side == Side.LEFT) error("Fixture decoder gagal") else result(4) }, persist = { saved = it })
            fail("Expected failed left")
        } catch (_: IllegalStateException) { }
        assertNotNull(saved.right!!.analysis); assertNull(saved.left!!.analysis); assertNull(saved.totalCounts)
        val retried = mutableListOf<Side>()
        val finished = processSavedRow(saved, analyze = { _, side -> retried += side; result(6) }, persist = { saved = it })
        assertEquals(listOf(Side.LEFT), retried); assertEquals(10L, finished.totalCounts!!.ripe)
        val calls = mutableListOf<Side>()
        processSavedRow(saved, analyze = { _, side -> calls += side; result(99) }, persist = { fail("No repeated writes expected") })
        assertTrue(calls.isEmpty()); assertEquals(10L, saved.totalCounts!!.ripe)
    }
    @Test fun oneFailureDoesNotStopOtherBlocksOrDoubleSuccessfulRows() = runBlocking {
        val tasks = listOf(QueuedRow("a", "a1"), QueuedRow("a", "a2"), QueuedRow("b", "b1"))
        val visited = mutableListOf<QueuedRow>(); val failed = mutableListOf<QueuedRow>()
        val summary = runProcessingQueue(tasks, process = { visited += it; if (it == tasks[1]) error("Video fixture rusak") }, failed = { item, _ -> failed += item })
        assertEquals(tasks, visited); assertEquals(listOf(tasks[0], tasks[2]), summary.succeeded)
        assertEquals(listOf(tasks[1]), failed); assertEquals("Video fixture rusak", summary.failed.single().message)
    }
    @Test fun cancellationStopsQueueWithoutReportingCancelledVideoAsSuccessOrFailure() = runBlocking {
        val tasks = listOf(QueuedRow("a", "a1"), QueuedRow("b", "b1"))
        val visited = mutableListOf<QueuedRow>()
        try {
            runProcessingQueue(tasks, process = { visited += it; throw CancellationException("Fixture cancel") }, failed = { _, _ -> fail("Cancellation must propagate") })
            fail("Expected cancellation")
        } catch (_: CancellationException) { }
        assertEquals(listOf(tasks.first()), visited)
    }
    @Test fun emptyOrIncompleteFramesNeverBecomeSuccessfulZero() = runBlocking {
        var committed = false
        try {
            processSavedRow(row(), analyze = { _, _ -> result(0).copy(metrics = result(0).metrics.copy(processedFrames = 0)) }, persist = { committed = true })
            fail("Expected invalid result")
        } catch (_: IllegalArgumentException) { }
        assertFalse(committed)
    }
    @Test fun queueDoesNotRewriteParametersInExistingSessions() = runBlocking {
        val old = session().copy(parameters = HarvestParameters(25.0, 4.0, 1))
        val rows = mutableListOf<RowSurvey>()
        processSavedRow(old.rows.single(), analyze = { _, _ -> result(2) }, persist = { rows += it })
        assertEquals(HarvestParameters(25.0, 4.0, 1), old.copy(rows = listOf(rows.last())).parameters)
    }
}
