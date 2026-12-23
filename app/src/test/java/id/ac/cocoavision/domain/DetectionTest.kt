package id.ac.cocoavision.domain

import org.junit.Assert.*
import org.junit.Test

class DetectionTest {
    private val box = Box(0f, 0f, 10f, 10f)
    @Test fun intersectionOverUnionHandlesDisjointAndIdenticalBoxes() {
        assertEquals(1f, box.iou(box), .0001f)
        assertEquals(0f, box.iou(Box(20f, 20f, 30f, 30f)), .0001f)
    }
    @Test fun suppressionIsClassAwareAndRetainsTheHigherScore() {
        val result = suppressOverlaps(listOf(Detection(box, 0, .9f), Detection(box, 0, .7f), Detection(box, 1, .8f)))
        assertEquals(2, result.size)
        assertEquals(.9f, result.first().score, .0001f)
    }
    @Test fun decoderReversesLetterboxPaddingForLandscapeVideo() {
        val output = Array(7) { FloatArray(8400) }
        output[0][0] = 320f; output[1][0] = 320f; output[2][0] = 100f; output[3][0] = 100f; output[4][0] = .9f
        val detection = decodeYolo(output, 1920, 1080).single()
        assertEquals(0, detection.classId)
        assertEquals(810f, detection.box.left, .01f)
        assertEquals(390f, detection.box.top, .01f)
        assertEquals(1110f, detection.box.right, .01f)
        assertEquals(690f, detection.box.bottom, .01f)
    }
    @Test fun decoderRejectsInvalidBoxesAndNonFiniteScores() {
        val output = Array(7) { FloatArray(8400) }
        output[4][0] = Float.NaN
        output[4][1] = .9f; output[2][1] = -1f
        assertTrue(decodeYolo(output, 1920, 1080).isEmpty())
    }
    @Test fun unsupportedModelOutputIsRejected() {
        assertThrows(IllegalArgumentException::class.java) { decodeYolo(Array(84) { FloatArray(8400) }, 1920, 1080) }
    }

    @Test fun decoderReversesPortraitPaddingAndSelectsRottenClass() {
        val output = Array(7) { FloatArray(8400) }
        output[0][0] = 320f; output[1][0] = 320f
        output[2][0] = 100f; output[3][0] = 100f; output[6][0] = .9f
        val detection = decodeYolo(output, 1080, 1920).single()
        assertEquals(2, detection.classId)
        assertEquals(Box(390f, 810f, 690f, 1110f), detection.box)
    }

    @Test fun roundedResizeDimensionsRestoreTheEntireOriginalImage() {
        val transform = LetterboxTransform(1920, 1081)
        val restored = transform.restore(Box(transform.left.toFloat(), transform.top.toFloat(),
            (transform.left + transform.resizedWidth).toFloat(), (transform.top + transform.resizedHeight).toFloat()))
        assertEquals(0f, restored.left, .001f)
        assertEquals(0f, restored.top, .001f)
        assertEquals(1920f, restored.right, .001f)
        assertEquals(1081f, restored.bottom, .001f)
    }

    @Test fun boxesInThePaddingAreExcludedAndEdgeBoxesAreClipped() {
        val output = Array(7) { FloatArray(8400) }
        output[0][0] = 100f; output[1][0] = 50f; output[2][0] = 20f; output[3][0] = 20f; output[4][0] = .9f
        assertTrue(decodeYolo(output, 1920, 1080).isEmpty())
        output[0][0] = 0f; output[1][0] = 140f
        val box = decodeYolo(output, 1920, 1080).single().box
        assertEquals(0f, box.left, .001f)
        assertEquals(0f, box.top, .001f)
        assertTrue(box.width > 0f && box.height > 0f)
    }

    @Test fun anyCorruptedClassScoreRejectsTheCandidate() {
        val output = Array(7) { FloatArray(8400) }
        output[0][0] = 320f; output[1][0] = 320f
        output[2][0] = 20f; output[3][0] = 20f
        output[4][0] = .9f; output[6][0] = Float.POSITIVE_INFINITY
        assertTrue(decodeYolo(output, 640, 640).isEmpty())
    }
}

