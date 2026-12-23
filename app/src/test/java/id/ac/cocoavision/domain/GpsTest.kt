package id.ac.cocoavision.domain

import id.ac.cocoavision.data.parseGpsTraceCsv
import id.ac.cocoavision.data.parseTreeLocationsCsv
import id.ac.cocoavision.data.treeLocationsCsv
import org.junit.Assert.*
import org.junit.Test

class GpsTest {
    private val step = 4.0 / 111195.0802
    private val trees = listOf(TreeLocation(1, 0.0, 0.0, .1), TreeLocation(2, 0.0, step, .1))

    @Test fun distanceForFourMeterSpacingIsAboutFourMeters() {
        assertEquals(4.0, distanceMeters(0.0, 0.0, 0.0, step), .01)
    }
    @Test fun weakGpsCannotResolveFourMeterSpacing() {
        val match = matchGps(0, listOf(GpsSample(0, 0.0, 0.0, 5.0)), trees)
        assertEquals(1, match.candidateTree)
        assertEquals(GpsMatchStatus.AMBIGUOUS, match.status)
        assertNull(match.assignedTree)
    }
    @Test fun reportedSmallUncertaintyCanProduceAClearNearestCandidate() {
        assertEquals(1, matchGps(0, listOf(GpsSample(0, 0.0, 0.0, .5)), trees).assignedTree)
    }
    @Test fun midpointStaysAmbiguousEvenWithSmallReportedUncertainty() {
        assertNull(matchGps(0, listOf(GpsSample(0, 0.0, step / 2, .1)), trees).assignedTree)
    }
    @Test fun missingAndStaleGpsNeverAssignsATree() {
        assertEquals(GpsMatchStatus.NO_TRACE, matchGps(0, emptyList(), trees).status)
        assertEquals(GpsMatchStatus.STALE_FIX, matchGps(5000, listOf(GpsSample(0, 0.0, 0.0, .1)), trees).status)
    }
    @Test fun unknownSurveyAccuracyDoesNotBecomeZeroError() {
        val match = matchGps(0, listOf(GpsSample(0, 0.0, 0.0, .1)), listOf(trees[0].copy(accuracyMeters = null)))
        assertEquals(GpsMatchStatus.UNKNOWN_ACCURACY, match.status)
        assertNull(match.assignedTree)
    }
    @Test fun farAwayVideoDoesNotAssignANearbyCandidateInAnotherPlace() {
        assertEquals(GpsMatchStatus.TOO_FAR, matchGps(0, listOf(GpsSample(0, 1.0, 1.0, .1)), trees).status)
    }
    @Test fun nearestTimestampIsSelectedWithoutInventingInterpolatedCoordinates() {
        val trace = listOf(GpsSample(0, 0.0, 0.0, .1), GpsSample(1000, 0.0, step, .1))
        assertEquals(1, matchGps(100, trace, trees).assignedTree)
        assertEquals(2, matchGps(900, trace, trees).assignedTree)
    }
    @Test fun invalidDuplicateAndUnknownTreeCoordinatesAreRejected() {
        assertNotNull(validateTreeLocations(trees + trees.first(), 2))
        assertNotNull(validateTreeLocations(listOf(trees.first().copy(latitude = 100.0)), 2))
        assertNotNull(validateTreeLocations(listOf(trees.first().copy(treeNumber = 3)), 2))
        assertNotNull(validateTreeLocations(listOf(trees[0], trees[0].copy(treeNumber = 2)), 2))
    }
    @Test fun traceRequiresOrderedRelativeTimestamps() {
        assertNotNull(validateGpsTrace(listOf(GpsSample(-1, 0.0, 0.0, 1.0)), 1000))
        assertNotNull(validateGpsTrace(listOf(GpsSample(0, 0.0, 0.0, 1.0), GpsSample(0, 0.0, 0.0, 1.0)), 1000))
        assertNotNull(validateGpsTrace(listOf(GpsSample(5000, 0.0, 0.0, 1.0)), 1000))
    }
    @Test fun traceCsvAllowsUnknownAccuracyButDoesNotInventIt() {
        val trace = parseGpsTraceCsv("time_ms,latitude,longitude,accuracy_m\n0,-8.1,113.2,\n1000,-8.1,113.3,4.5", 2000)
        assertNull(trace.first().accuracyMeters)
        assertEquals(4.5, trace.last().accuracyMeters!!, .001)
    }
    @Test fun coordinatesCsvPreservesTreeIdentityAndChecksHeader() {
        val result = parseTreeLocationsCsv("tree_number,latitude,longitude,accuracy_m\n2,-8.1,113.3,1\n1,-8.1,113.2,1", 2)
        assertEquals(listOf(1, 2), result.map { it.treeNumber })
        assertThrows(IllegalArgumentException::class.java) { parseTreeLocationsCsv("lat,lon\n0,0", 2) }
    }

    @Test fun aThirdTreeWithLargerSurveyUncertaintyCanMakeTheNearestAmbiguous() {
        val locations = trees + TreeLocation(3, 0.0, step * 2, 10.0)
        val match = matchGps(0, listOf(GpsSample(0, 0.0, 0.0, .1)), locations)
        assertEquals(GpsMatchStatus.AMBIGUOUS, match.status)
        assertNull(match.assignedTree)
    }

    @Test fun unknownAccuracyOnAnyRivalPreventsAnAutomaticAssignment() {
        val locations = trees + TreeLocation(3, 0.0, step * 2, null)
        assertEquals(GpsMatchStatus.UNKNOWN_ACCURACY,
            matchGps(0, listOf(GpsSample(0, 0.0, 0.0, .1)), locations).status)
    }

    @Test fun uncertaintyAndDistanceMustBothFitTheCameraRange() {
        val sample = listOf(GpsSample(0, 0.0, step * 2.75, 1.0))
        assertEquals(GpsMatchStatus.AMBIGUOUS, matchGps(0, sample, listOf(trees.first())).status)
        val separatedTrees = listOf(trees.first(), TreeLocation(2, 0.0, step * 20, .1))
        assertEquals(GpsMatchStatus.AMBIGUOUS, matchGps(0, sample, separatedTrees).status)
    }

    @Test fun equidistantTimestampsPreferTheEarlierFixAndReportItsTime() {
        val match = matchGps(500, listOf(GpsSample(0, 0.0, 0.0, .1), GpsSample(1000, 0.0, step, .1)), trees)
        assertEquals(1, match.assignedTree)
        assertEquals(0L, match.fixTimeMs)
        assertEquals(500L, match.fixGapMs)
    }

    @Test fun cachedPositionStillChecksTheTimeGapForEveryFrame() {
        val matcher = GpsMatcher(listOf(GpsSample(0, 0.0, 0.0, .1)), trees)
        assertEquals(1, matcher.match(0).assignedTree)
        val stale = matcher.match(2501)
        assertEquals(GpsMatchStatus.STALE_FIX, stale.status)
        assertEquals(2501L, stale.fixGapMs)
        assertNull(stale.assignedTree)
    }

    @Test fun previewIncludesMissingGpsPeriodsBetweenFixes() {
        val trace = listOf(GpsSample(0, 0.0, 0.0, .1), GpsSample(10_000, 0.0, step, .1))
        val preview = previewGpsTrace(10_001, GpsMatcher(trace, trees))
        assertEquals(11, preview.size)
        assertEquals(5, preview.count { it.match.status == GpsMatchStatus.STALE_FIX })
        assertEquals(setOf(1, 2), preview.mapNotNull { it.match.assignedTree }.toSet())
        assertEquals(1, previewGpsTrace(1, GpsMatcher(trace, trees)).size)
    }

    @Test fun matchingRejectsUnorderedAndInvalidInputRatherThanUsingBinarySearchOnIt() {
        assertThrows(IllegalArgumentException::class.java) {
            GpsMatcher(listOf(GpsSample(1000, 0.0, 0.0), GpsSample(0, 0.0, 0.0)), trees)
        }
        assertThrows(IllegalArgumentException::class.java) {
            GpsMatcher(listOf(GpsSample(0, Double.NaN, 0.0)), trees)
        }
        assertThrows(IllegalArgumentException::class.java) { GpsSettings(maxFixGapMs = -1) }
        assertThrows(IllegalArgumentException::class.java) { GpsSettings(maxCameraDistanceMeters = Double.NaN) }
    }

    @Test fun exportedCoordinatesCanBeImportedWithoutLosingAccuracyOrTreeNumbers() {
        val locations = listOf(TreeLocation(2, -8.1, 113.21, null), TreeLocation(1, -8.1, 113.2, .75))
        assertEquals(locations.sortedBy { it.treeNumber }, parseTreeLocationsCsv("\uFEFF" + treeLocationsCsv(locations), 2))
    }
}

