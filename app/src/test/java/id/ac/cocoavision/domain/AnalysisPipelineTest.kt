package id.ac.cocoavision.domain

import id.ac.cocoavision.data.surveyCsv
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test

class AnalysisPipelineTest {
    @Test fun decodedFruitTracksAreCountedOnceAndUncertainGpsRemainsUnassigned() {
        val output = Array(7) { FloatArray(8400) }
        for (index in 0..1) {
            output[0][index] = 100f + index * 300f
            output[1][index] = 320f
            output[2][index] = 50f; output[3][index] = 80f
            output[4 + index][index] = .9f
        }
        val matcher = GpsMatcher(listOf(GpsSample(0, -8.0, 113.0, .1)), listOf(TreeLocation(1, -8.0, 113.0, .1)))
        val counter = TrackCounter()
        val tracker = ByteTracker()
        for (frame in 0..5) {
            val timeMs = frame * 33L
            counter.observe(tracker.update(decodeYolo(output, 1920, 1080), timeMs), matcher.match(timeMs).assignedTree)
        }
        counter.observe(listOf(TrackedDetection(999, Detection(Box(0f, 0f, 10f, 10f), 2, .9f))),
            matcher.match(5000).assignedTree)
        val counts = counter.finish()
        assertEquals(FruitCounts(1, 1, 1), counts.total)
        assertEquals(FruitCounts(1, 1, 0), counts.perTree[1])
        assertEquals(FruitCounts(0, 0, 1), counts.unassigned)
        assertEquals(counts.total, counts.perTree.values.fold(counts.unassigned, FruitCounts::plus))
    }

    @Test fun gpsDiagnosticsSurviveStorageAndAreIncludedInTheCsv() {
        val result = VideoAnalysis(FruitCounts.Zero, mapOf(1 to FruitCounts.Zero), FruitCounts.Zero, setOf(1), 2,
            ProcessingMetrics(3, 0, 100, null, 0, 30, 12_000_000), completedAt = 123,
            gpsStatusFrames = mapOf(GpsMatchStatus.CLEAR_NEAREST to 1, GpsMatchStatus.AMBIGUOUS to 2))
        val video = VideoSurvey("content://video", "kakao.mp4", 100, 1920, 1080, analysis = result)
        val item = Observation("survey", "Kebun", "Blok", 1, HarvestParameters(10.0, 6.0, 1), 0, 0,
            listOf(RowSurvey("row", "Baris 1", 1, right = video)))
        val restored = Json.decodeFromString<Observation>(Json.encodeToString(item))
        assertEquals(result, restored.rows.single().right!!.analysis)
        assertTrue(surveyCsv(restored).contains("\"AMBIGUOUS\",\"2\""))
        val oldJson = Json.encodeToString(result).replace(",\"gpsStatusFrames\":{\"CLEAR_NEAREST\":1,\"AMBIGUOUS\":2}", "")
        assertTrue(Json.decodeFromString<VideoAnalysis>(oldJson).gpsStatusFrames.isEmpty())
    }
}
