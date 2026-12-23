package id.ac.cocoavision.domain

import id.ac.cocoavision.data.surveyCsv
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test

class SurveyTest {
    private val parameters = HarvestParameters(30.0, 5.0, 2)
    private val first = TreeSegment(1, 0, 1000)
    private val second = TreeSegment(2, 1000, 2000)
    private val video = VideoSurvey("content://test/right", "right.mp4", 2000, 1920, 1080, segments = listOf(first, second))

    private fun observation(rows: List<RowSurvey> = emptyList(), expected: Int = 1) =
        Observation("test", "Kebun uji", "Blok uji", expected, parameters, 1, 1, rows)

    @Test fun laborRoundsUpOnlyAtBlockLevel() {
        assertEquals(1, parameters.workersFor(300))
        assertEquals(2, parameters.workersFor(301))
        assertEquals(0, parameters.workersFor(0))
    }

    @Test fun decimalCapacityDoesNotAddAnExtraWorker() {
        assertEquals(1, HarvestParameters(0.1, 10.0, 1).workersFor(1))
        assertEquals(2, HarvestParameters(0.1, 10.0, 1).workersFor(2))
    }

    @Test fun invalidParametersAreRejected() {
        listOf(
            HarvestParameters(0.0, 8.0, 1), HarvestParameters(Double.NaN, 8.0, 1),
            HarvestParameters(Double.POSITIVE_INFINITY, 8.0, 1), HarvestParameters(10.0, 25.0, 1),
            HarvestParameters(10.0, 0.0, 1), HarvestParameters(10.0, 8.0, 0),
        ).forEach { assertNotNull(it.validate()) }
    }

    @Test fun negativeFruitCountsAreRejected() {
        assertThrows(IllegalArgumentException::class.java) { FruitCounts(-1, 0, 0) }
        assertThrows(IllegalArgumentException::class.java) { parameters.workersFor(-1) }
    }

    @Test fun adjacentSegmentsAreAllowedAndOverlapIsRejected() {
        assertNull(validateSegment(second, 2, 2000, listOf(first)))
        assertNotNull(validateSegment(second.copy(startMs = 999), 2, 2000, listOf(first)))
    }

    @Test fun replacingTheSameTreeDoesNotOverlapItself() {
        assertNull(validateSegment(first.copy(endMs = 900), 2, 2000, listOf(first, second)))
    }

    @Test fun segmentMustFitTheVideoAndHavePositiveDuration() {
        assertNotNull(validateSegment(TreeSegment(1, -1, 900), 2, 2000, emptyList()))
        assertNotNull(validateSegment(TreeSegment(1, 1000, 1000), 2, 2000, emptyList()))
        assertNotNull(validateSegment(TreeSegment(1, 0, 2001), 2, 2000, emptyList()))
        assertNotNull(validateSegment(TreeSegment(3, 0, 500), 2, 2000, emptyList()))
    }

    @Test fun leftVideoMayVisitTreeIdentitiesInReverseOrder() {
        val reverse = video.copy(segments = listOf(second.copy(treeNumber = 1), first.copy(treeNumber = 2)))
        assertTrue(reverse.hasAllTrees(2))
    }

    @Test fun everyTreeNeedsExactlyOneValidSegment() {
        assertTrue(video.hasAllTrees(2))
        assertFalse(video.copy(segments = listOf(first)).hasAllTrees(2))
        assertFalse(video.copy(segments = listOf(first, first)).hasAllTrees(2))
        assertFalse(video.copy(segments = listOf(first, second.copy(startMs = 500))).hasAllTrees(2))
    }

    @Test fun missingAnalysisIsNotZeroFruit() {
        val row = RowSurvey("row", "01", 2, video, video.copy(uri = "content://test/left"))
        assertTrue(row.isReady)
        assertNull(row.countsForTree(1))
        assertNull(row.totalCounts)
        assertNull(observation(listOf(row)).totalCounts)
    }

    @Test fun countsSumBothSidesForEachTreeAndThenTheBlock() {
        val right = video.copy(counts = mapOf(1 to FruitCounts(1, 2, 3), 2 to FruitCounts(4, 5, 6)))
        val left = video.copy(uri = "content://test/left", counts = mapOf(1 to FruitCounts(7, 8, 9), 2 to FruitCounts(10, 11, 12)))
        val row = RowSurvey("row", "01", 2, right, left)
        assertEquals(FruitCounts(8, 10, 12), row.countsForTree(1))
        assertEquals(FruitCounts(22, 26, 30), row.totalCounts)
        assertEquals(FruitCounts(22, 26, 30), observation(listOf(row)).totalCounts)
        assertNull(observation(listOf(row), expected = 2).totalCounts)
    }

    @Test fun incompleteOrUnmarkedRowsCannotProduceABlockTotal() {
        val count = mapOf(1 to FruitCounts.Zero)
        val row = RowSurvey("row", "01", 2, video.copy(counts = count), video.copy(counts = count))
        assertNull(observation(listOf(row)).totalCounts)
        assertNull(observation().totalCounts)
    }

    @Test fun timestampsAcceptIndonesianDecimalsWithoutOverflow() {
        assertEquals(1250L, parseTimestampMs("1,25"))
        assertEquals(1250L, parseTimestampMs("1.25"))
        assertNull(parseTimestampMs("-1"))
        assertNull(parseTimestampMs("NaN"))
        assertNull(parseTimestampMs("100000000000000000000000000"))
        assertNull(parseDecimal("Infinity"))
    }

    @Test fun csvLeavesUnprocessedCountsBlankAndQuotesNames() {
        val row = RowSurvey("row", "Baris, \"A\"", 1)
        val csv = surveyCsv(observation(listOf(row)))
        assertTrue(csv.contains("\"Baris, \"\"A\"\"\""))
        assertTrue(csv.contains("\"\",\"\",\"\",\"video belum dipilih\""))
        assertTrue(csv.contains("\"total_matang_blok\",\"\""))
    }

    @Test fun csvTreatsSpreadsheetFormulaInNamesAsText() {
        val csv = surveyCsv(observation().copy(farm = "=SUM(A1:A2)"))
        assertTrue(csv.contains("\"'=SUM(A1:A2)\""))
    }

    @Test fun savedObservationPreservesVideoSidesTreeIdentityAndNullCounts() {
        val row = RowSurvey("row", "01", 2, video, video.copy(uri = "content://test/left", segments = listOf(second.copy(treeNumber = 1), first.copy(treeNumber = 2))))
        val source = observation(listOf(row))
        val restored = Json.decodeFromString<Observation>(Json.encodeToString(source))
        assertEquals(source, restored)
        assertEquals(1000L, restored.rows.single().left?.segments?.first { it.treeNumber == 1 }?.startMs)
        assertNull(restored.totalCounts)
    }

    @Test fun switchingAssignmentModePreservesSourceDataAndInvalidatesBothSides() {
        val trace = listOf(GpsSample(0, -8.0, 113.0, 1.0))
        val locations = listOf(TreeLocation(1, -8.0, 113.0, 1.0), TreeLocation(2, -8.0, 113.0001, 1.0))
        val result = VideoAnalysis(FruitCounts.Zero, emptyMap(), FruitCounts.Zero, emptySet(), 0,
            ProcessingMetrics(1, 0, 100, null, 0, 30, 12), completedAt = 1)
        val source = video.copy(gpsSamples = trace, counts = mapOf(1 to FruitCounts.Zero), analysis = result)
        val row = RowSurvey("row", "01", 2, source, source.copy(uri = "content://test/left"), locations)
        assertSame(row, row.withAssignmentMode(AssignmentMode.MANUAL))
        val gps = row.withAssignmentMode(AssignmentMode.GPS)
        assertTrue(gps.isReady)
        assertNull(gps.totalCounts)
        assertEquals(locations, gps.treeLocations)
        listOf(gps.right!!, gps.left!!).forEach {
            assertEquals(trace, it.gpsSamples)
            assertEquals(video.segments, it.segments)
            assertNull(it.counts)
            assertNull(it.analysis)
        }
        assertTrue(gps.withAssignmentMode(AssignmentMode.MANUAL).isReady)
    }
}

