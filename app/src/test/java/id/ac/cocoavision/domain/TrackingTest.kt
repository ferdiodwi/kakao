package id.ac.cocoavision.domain

import org.junit.Assert.*
import org.junit.Test

class TrackingTest {
    private fun detection(x: Float = 0f, score: Float = .9f, cls: Int = 0) = Detection(Box(x, 0f, x + 20f, 40f), cls, score)
    @Test fun HungarianMatchingAvoidsGreedyAssignmentErrors() {
        val result = linearAssignment(arrayOf(doubleArrayOf(.1, .2), doubleArrayOf(.11, .99)), 2, .8)
        assertEquals(setOf(0 to 1, 1 to 0), result.matches.toSet())
    }
    @Test fun assignmentCanLeaveBothSidesUnmatched() {
        val result = linearAssignment(arrayOf(doubleArrayOf(.9)), 1, .8)
        assertTrue(result.matches.isEmpty())
        assertEquals(listOf(0), result.unmatchedRows)
        assertEquals(listOf(0), result.unmatchedColumns)
    }
    @Test fun sameFruitKeepsItsIdAcrossFramesAndLowConfidenceAssociation() {
        val tracker = ByteTracker()
        val id = tracker.update(listOf(detection()), 0).single().id
        assertEquals(id, tracker.update(listOf(detection(1f)), 33).single().id)
        assertEquals(id, tracker.update(listOf(detection(2f, .2f)), 66).single().id)
        assertEquals(id, tracker.update(listOf(detection(3f)), 99).single().id)
    }
    @Test fun lostFruitCanBeReactivatedWithinTheBuffer() {
        val tracker = ByteTracker()
        val id = tracker.update(listOf(detection()), 0).single().id
        assertTrue(tracker.update(emptyList(), 33).isEmpty())
        assertEquals(id, tracker.update(listOf(detection()), 66).single().id)
    }

    @Test fun anExpiredLostFruitCannotReactivateItsOldId() {
        val tracker = ByteTracker()
        val oldId = tracker.update(listOf(detection()), 0).single().id
        tracker.update(emptyList(), 33)
        assertTrue(tracker.update(listOf(detection()), 1001).isEmpty())
        assertNotEquals(oldId, tracker.update(listOf(detection()), 1034).single().id)
    }

    @Test fun aLongGapBetweenDecodedFramesExpiresEvenAnActiveTrack() {
        val tracker = ByteTracker()
        val oldId = tracker.update(listOf(detection()), 0).single().id
        assertTrue(tracker.update(listOf(detection()), 2000).isEmpty())
        assertNotEquals(oldId, tracker.update(listOf(detection()), 2033).single().id)
    }
    @Test fun newLowConfidenceDetectionDoesNotCreateATrack() {
        assertTrue(ByteTracker().update(listOf(detection(score = .2f)), 0).isEmpty())
    }
    @Test fun trackerStateDoesNotLeakBetweenVideos() {
        assertEquals(1, ByteTracker().update(listOf(detection()), 0).single().id)
        assertEquals(1, ByteTracker().update(listOf(detection()), 0).single().id)
    }
    @Test fun counterCountsOneIdOnceDespiteClassChanges() {
        val counter = TrackCounter()
        counter.observe(listOf(TrackedDetection(1, detection(cls = 0))), 1)
        counter.observe(listOf(TrackedDetection(1, detection(cls = 1, score = .5f))), 1)
        val result = counter.finish()
        assertEquals(FruitCounts(1, 0, 0), result.total)
        assertEquals(result.total, result.perTree[1])
    }
    @Test fun ambiguousTreeVotesAndMissingGpsStayUnassigned() {
        val counter = TrackCounter()
        val item = listOf(TrackedDetection(1, detection()))
        counter.observe(item, 1); counter.observe(item, 2)
        counter.observe(listOf(TrackedDetection(2, detection(cls = 2))), null)
        val result = counter.finish()
        assertEquals(FruitCounts(1, 0, 1), result.unassigned)
        assertEquals(result.total, result.perTree.values.fold(result.unassigned, FruitCounts::plus))
    }
    @Test fun mostlyMissingGpsCannotBecomeConfidentFromOneFix() {
        val counter = TrackCounter()
        val item = listOf(TrackedDetection(1, detection()))
        counter.observe(item, null); counter.observe(item, null); counter.observe(item, 1)
        assertEquals(FruitCounts(1, 0, 0), counter.finish().unassigned)
    }
    @Test fun visitedTreeWithNoDetectedFruitHasZeroWhileUnvisitedTreeIsAbsent() {
        val counter = TrackCounter()
        counter.observe(emptyList(), 1)
        assertEquals(FruitCounts.Zero, counter.finish().perTree[1])
        assertNull(counter.finish().perTree[2])
    }
}

