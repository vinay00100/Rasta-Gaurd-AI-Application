package com.rastaguard.ai.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class YoloPostProcessorTest {

    @Test
    fun `decode un-letterboxes normalized channel-first output accurately`() {
        // 960x720 image letterboxed into 320x320 => scale = 0.33333, padX = 0, padY = 40
        val transform = LetterboxTransform.create(
            sourceWidth = 960,
            sourceHeight = 720,
            inputWidth = 320,
            inputHeight = 320
        )

        val anchors = 4
        val channels = 6
        val flat = FloatArray(channels * anchors)
        // Anchor 0: Pothole at normalized center (0.5, 0.5), size (0.25, 0.25) on 320x320 canvas
        // On 960x720, y = 0.5 corresponds to pixel y=160 -> (160-40)/0.3333 / 720 = 0.5
        // h = 0.25*320 = 80px -> 80/0.3333 / 720 = 0.3333 -> top=0.3333, bottom=0.6667
        flat[0 * anchors + 0] = 0.5f // cx
        flat[1 * anchors + 0] = 0.5f // cy
        flat[2 * anchors + 0] = 0.25f // w
        flat[3 * anchors + 0] = 0.25f // h
        flat[4 * anchors + 0] = 0.92f // class 0 Pothole
        flat[5 * anchors + 0] = 0.04f // class 1 Sewage-Manhole

        // Anchor 1: Overlapping lower-confidence pothole (should be suppressed by NMS)
        flat[0 * anchors + 1] = 0.51f
        flat[1 * anchors + 1] = 0.50f
        flat[2 * anchors + 1] = 0.24f
        flat[3 * anchors + 1] = 0.24f
        flat[4 * anchors + 1] = 0.78f
        flat[5 * anchors + 1] = 0.01f

        // Anchor 2: Below threshold
        flat[0 * anchors + 2] = 0.2f
        flat[1 * anchors + 2] = 0.2f
        flat[2 * anchors + 2] = 0.1f
        flat[3 * anchors + 2] = 0.1f
        flat[4 * anchors + 2] = 0.15f
        flat[5 * anchors + 2] = 0.05f

        // Anchor 3: Distinct Sewage-Manhole
        flat[0 * anchors + 3] = 0.20f
        flat[1 * anchors + 3] = 0.40f
        flat[2 * anchors + 3] = 0.12f
        flat[3 * anchors + 3] = 0.12f
        flat[4 * anchors + 3] = 0.03f
        flat[5 * anchors + 3] = 0.81f

        val results = YoloPostProcessor.decode(
            flatOutput = flat,
            dim1 = channels,
            dim2 = anchors,
            transform = transform,
            confidenceThreshold = 0.35f,
            iouThreshold = 0.45f
        )

        assertEquals(2, results.size)
        val first = results[0]
        assertEquals("Pothole", first.label)
        assertEquals(0.92f, first.confidence, 0.001f)
        assertEquals(0.375f, first.left, 0.01f)
        assertEquals(0.625f, first.right, 0.01f)
        assertEquals(0.333f, first.top, 0.01f)
        assertEquals(0.667f, first.bottom, 0.01f)

        val second = results[1]
        assertEquals("Sewage-Manhole", second.label)
        assertTrue(second.confidence >= 0.80f)
    }
}
