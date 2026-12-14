package com.rastaguard.ai.sensors

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RoadImpactAnalyzerTest {

    @Test
    fun `smooth road driving and gentle braking do not trigger false pothole alerts`() {
        val analyzer = RoadImpactAnalyzer(cooldownMillis = 3500L)
        analyzer.dynamicThresholdMps2 = 12.5f

        var detectedCount = 0
        // Simulate 60 samples (1.2s at 50 Hz) with normal gravity (~9.81) + gentle braking (<= 2.5 m/s^2)
        for (i in 0 until 60) {
            val t = i * 20L
            val gentleBrake = if (i in 20..40) 2.2f else 0.4f
            val res = analyzer.onAccelerometerSample(gentleBrake, 0.3f, 9.81f + (i % 2) * 0.25f, t)
            if (res != null) detectedCount++
        }
        assertEquals(0, detectedCount)
    }

    @Test
    fun `sharp transient vertical pothole impact triggers once and respects cooldown`() {
        val analyzer = RoadImpactAnalyzer(cooldownMillis = 3500L)
        analyzer.dynamicThresholdMps2 = 12.5f

        // Warmup samples on flat road
        for (i in 0 until 15) {
            assertNull(analyzer.onAccelerometerSample(0.1f, 0.1f, 9.81f, i * 20L))
        }

        // Sharp vertical pothole hit (~60ms impulse) then recovery
        assertNull(analyzer.onAccelerometerSample(0.5f, 0.4f, 24.5f, 320L))
        assertNull(analyzer.onAccelerometerSample(0.6f, 0.3f, 27.0f, 340L))
        val detected = analyzer.onAccelerometerSample(0.2f, 0.2f, 10.1f, 360L)
        assertNotNull("Expected transient vertical pothole impact to trigger", detected)
        assertTrue((detected?.impactIntensity ?: 0f) in 0.30f..1.0f)

        // Immediate second bounce within 3500ms cooldown must NOT duplicate
        assertNull(analyzer.onAccelerometerSample(0.4f, 0.2f, 25.0f, 500L))
        assertNull(analyzer.onAccelerometerSample(0.2f, 0.1f, 9.9f, 540L))
    }

    @Test
    fun `gyroscope handling rotation suppresses accidental phone shake trigger`() {
        val analyzer = RoadImpactAnalyzer(cooldownMillis = 3500L)
        analyzer.dynamicThresholdMps2 = 12.5f

        for (i in 0 until 15) {
            analyzer.onAccelerometerSample(0.0f, 0.0f, 9.81f, i * 20L)
        }
        // User picks up/rotates phone strongly (gyro omega > 3.5 rad/s) right as accel spikes
        analyzer.onGyroSample(3.2f, 2.5f, 1.8f, 320L)
        assertNull(analyzer.onAccelerometerSample(2.0f, 1.5f, 24.5f, 330L))
        assertNull(analyzer.onAccelerometerSample(0.1f, 0.1f, 9.81f, 360L))
    }
}
