package id.ac.cocoavision.domain

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test
import id.ac.cocoavision.data.surveyCsv

class GardenFlowTest {
    private val header = "block_id,row_id,tree_id,latitude,longitude"
    private fun validation(text: String): GardenValidation = parseGardenCsv(text).let { validateGardenCsv(it, inferColumns(it.headers)) }
    private fun garden(): Garden {
        val trees = validation("$header\n01,001,0001,-6,110\n01,002,0001,-6.001,110").trees
        return Garden("garden", "Kebun uji unit", "", "", 1, listOf(GardenMap("map1", 1, trees, "test.csv", "test", "checksum", 1)))
    }
    private fun analysis(n: Long) = VideoAnalysis(FruitCounts(n, 0, 0), emptyMap(), FruitCounts(n, 0, 0), emptySet(), 0,
        ProcessingMetrics(11, 0, 100, 5.0, 1, 30, 1024), completedAt = 5)
    private fun completedRows(session: Observation): Observation = session.copy(rows = session.rows.map {
        val video = VideoSurvey("content://test/${it.id}", "test.mp4", 1000, 1920, 1080, analysis = analysis(2))
        it.copy(right = video, left = video.copy(uri = video.uri + "left"), reviewedAt = 6)
    })

    @Test fun stringIdsKeepLeadingZerosAndTreeIdsCanRepeatAcrossRows() {
        val result = validation("$header\n01,001,0001,-6,110\n01,002,0001,-6.001,110")
        assertTrue(result.canSave); assertEquals(2, result.uniqueTrees); assertEquals(2, result.rows)
        assertEquals("0001", result.trees.first().code); assertEquals("01", result.trees.first().block)
    }
    @Test fun duplicateCompositeIdRejectsWholeImport() {
        val result = validation("$header\nA,1,P1,-6,110\nA,1,P1,-6.001,110")
        assertFalse(result.canSave); assertTrue(result.errors.any { it.record == 3 && "berulang" in it.message })
    }
    @Test fun sharedCoordinatesWarnWithoutDroppingDifferentTrees() {
        val result = validation("$header\nA,1,P1,-6,110\nA,1,P2,-6,110")
        assertTrue(result.canSave); assertEquals(2, result.trees.size); assertTrue(result.warnings.any { "Koordinat sama" in it.message })
        assertNull(result.trees.first().accuracyMeters)
    }
    @Test fun bomSemicolonAliasesAndQuotedNewlineAreRead() {
        val result = validation("\uFEFFBlok;Baris;Pohon;Lintang;Bujur;Catatan\r\nA;01;P01;-6,1;110,2;\"catatan; dengan\nbaris dan \"\"kutip\"\"\"")
        assertTrue(result.canSave); assertEquals(-6.1, result.trees.single().latitude, .00001)
        assertEquals("catatan; dengan\nbaris dan \"kutip\"", result.trees.single().notes)
    }
    @Test fun utmNonfiniteCoordinatesAndZeroOrderAreRejected() {
        val result = validation("$header,tree_order\nA,1,P1,900000,110,1\nA,1,P2,NaN,110,2\nA,1,P3,-6,110,0")
        assertFalse(result.canSave); assertEquals(3, result.errors.size)
    }
    @Test fun repeatedTreeOrderIsOnlyInvalidWithinItsRow() {
        assertTrue(validation("$header,tree_order\nA,1,P1,-6,110,1\nA,2,P1,-6,110,1").canSave)
        assertFalse(validation("$header,tree_order\nA,1,P1,-6,110,1\nA,1,P2,-6,110,1").canSave)
    }
    @Test fun requiredColumnsCannotShareTheSameSourceColumn() {
        val table = parseGardenCsv("$header\nA,1,P1,-6,110")
        assertFalse(validateGardenCsv(table, inferColumns(table.headers).copy(tree = "row_id")).canSave)
    }
    @Test fun newMapDoesNotChangeExistingSessionSnapshot() {
        val g = garden(); val session = createMappedSurvey("s", g, "01", HarvestParameters(10.0, 8.0, 1), 1)
        val nextMap = g.activeMap!!.copy(id = "map2", version = 2, trees = g.activeMap!!.trees.drop(1))
        val next = createMappedSurvey("s2", g.copy(maps = g.maps + nextMap), "01", session.parameters, 2)
        assertEquals(2, session.rows.size); assertEquals(1, next.rows.size)
        assertEquals("map1", session.mapVersionId); assertEquals("map2", next.mapVersionId)
        assertEquals(AssignmentMode.ROW, session.rows.first().assignmentMode)
        assertEquals(MapDifference(0, 1, 0), compareMaps(g.activeMap!!.trees, nextMap.trees))
    }
    @Test fun resultsMustAllBeReviewedBeforeFinalizing() {
        val s = completedRows(createMappedSurvey("s", garden(), "01", HarvestParameters(1.0, 3.0, 1), 1))
        val pending = s.copy(rows = s.rows.map { it.copy(reviewedAt = null) })
        assertNotNull(pending.totalCounts); assertFalse(pending.canFinalize)
        assertTrue(runCatching { finalizeSurvey(pending, 10) }.isFailure)
        val final = finalizeSurvey(s, 10)
        assertEquals(8L, final.finalReport!!.counts.ripe); assertEquals(3, final.finalReport!!.workers)
        assertTrue(runCatching { finalizeSurvey(final, 11) }.isFailure)
    }
    @Test fun replacingVideoInvalidatesReviewAndNeverAddsOldCounts() {
        val s = completedRows(createMappedSurvey("s", garden(), "01", HarvestParameters(10.0, 8.0, 1), 1))
        val old = s.rows.first(); val replacement = old.right!!.copy(uri = "content://new", analysis = null)
        val row = old.withVideo(Side.RIGHT, replacement)
        assertNull(row.reviewedAt); assertNull(row.totalCounts)
        assertEquals(4L, row.withVideo(Side.RIGHT, replacement.copy(analysis = analysis(2))).totalCounts!!.ripe)
    }
    @Test fun completeZeroDetectionsIsValidAndUnknownIsNeverZero() {
        val s = completedRows(createMappedSurvey("s", garden(), "01", HarvestParameters(10.0, 8.0, 1), 1))
        val zero = s.copy(rows = s.rows.map { it.copy(right = it.right!!.copy(analysis = analysis(0)), left = it.left!!.copy(analysis = analysis(0))) })
        assertEquals(0, finalizeSurvey(zero, 10).finalReport!!.workers)
        assertNull(zero.rows.first().copy(left = null).totalCounts)
    }
    @Test fun finalReportAndMapRoundTripThroughSavedJson() {
        val s = finalizeSurvey(completedRows(createMappedSurvey("s", garden(), "01", HarvestParameters(10.0, 8.0, 1), 1)), 10)
        assertEquals(s, Json.decodeFromString<Observation>(Json.encodeToString(s)))
    }
    @Test fun invalidVideoMetadataCannotBecomeCompletedRow() {
        val s = completedRows(createMappedSurvey("s", garden(), "01", HarvestParameters(10.0, 8.0, 1), 1))
        assertNull(s.rows.first().copy(right = s.rows.first().right!!.copy(durationMs = 0)).totalCounts)
        assertNull(s.rows.first().copy(left = s.rows.first().left!!.copy(analysis = analysis(0).copy(metrics = analysis(0).metrics.copy(processedFrames = 0)))).totalCounts)
    }
    @Test fun csvDistinguishesDraftLaborFromFinalLaborAndKeepsProvenance() {
        val s = completedRows(createMappedSurvey("s", garden(), "01", HarvestParameters(1.0, 3.0, 1), 1)).copy(modelId = "model", configId = "config")
        val draft = surveyCsv(s)
        assertTrue(draft.contains("\"TK_final_orang\",\"\""))
        val csv = surveyCsv(finalizeSurvey(s, 10))
        assertTrue(csv.contains("\"TK_final_orang\",\"3\""))
        assertTrue(csv.contains("\"map_version_id\",\"map1\""))
        assertTrue(csv.contains("\"model_sha256\",\"model\""))
        assertTrue(csv.contains("\"stride\"")); assertFalse(csv.contains("perkiraan posisi kamera"))
    }
    @Test fun oldObservationJsonStillLoadsWithoutMappedGardenFields() {
        val old = """{"id":"old","farm":"Kebun lama","block":"A","expectedRows":1,"parameters":{"productivity":10.0,"hoursPerDay":8.0,"targetDays":1},"createdAt":1,"updatedAt":1}"""
        val session = Json.decodeFromString<Observation>(old)
        assertNull(session.mapVersionId); assertNull(session.finalReport); assertNull(session.appVersion)
        assertFalse(session.canFinalize)
    }
    @Test fun naturalOrderPlacesRowTwoBeforeTen() {
        assertEquals(listOf("R1", "R2", "R10"), listOf("R10", "R2", "R1").sortedWith(naturalCodeOrder))
    }
    @Test fun trackMajorityWinsOverHigherConfidenceMinorityAndAuditMatches() {
        val counter = TrackCounter()
        fun track(c: Int, p: Float) = listOf(TrackedDetection(7, Detection(Box(0f, 0f, 1f, 1f), c, p)))
        counter.observe(track(0, .2f), null, 0); counter.observe(track(0, .2f), null, 33); counter.observe(track(1, .99f), null, 66)
        assertEquals(FruitCounts(1, 0, 0), counter.finish().total)
        val audit = counter.audit().single()
        assertEquals(listOf(2, 1, 0), audit.classObservations); assertEquals(0, audit.finalClass); assertEquals(66L, audit.lastMs)
    }
    @Test fun tiedTrackVotesUseConfidenceThenSmallestClassId() {
        val counter = TrackCounter()
        fun add(cls: Int, p: Float) = counter.observe(listOf(TrackedDetection(1, Detection(Box(0f, 0f, 1f, 1f), cls, p))), null)
        add(1, .8f); add(0, .4f); assertEquals(FruitCounts(0, 1, 0), counter.finish().total)
        add(0, .4f); add(1, 0f); assertEquals(FruitCounts(1, 0, 0), counter.finish().total)
    }
}
