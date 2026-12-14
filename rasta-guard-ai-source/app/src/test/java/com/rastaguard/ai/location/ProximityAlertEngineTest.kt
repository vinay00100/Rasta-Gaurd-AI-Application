package com.rastaguard.ai.location

import com.rastaguard.ai.data.model.HazardTarget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProximityAlertEngineTest {

    private val hazard = HazardTarget(
        id = "H1",
        latitude = 24.64940,
        longitude = 75.94642,
        label = "Test Pothole",
        severity = "HIGH",
        isSimulated = false
    )

    @Test
    fun `triggers alert once at 50m boundary and respects hysteresis until exit`() {
        val engine = ProximityAlertEngine(cooldownMillis = 15_000L, hysteresisExitMeters = 15f)

        // ~111m south of hazard -> outside 50m radius
        val farState = engine.evaluate(
            userLat = 24.64840,
            userLon = 75.94642,
            hazards = listOf(hazard),
            alertRadiusMeters = 50f,
            isDemoMode = false,
            nowMillis = 1_000L
        )
        assertFalse(farState.isWithinAlertRadius)
        assertFalse(farState.alertTriggeredNow)

        // ~44m south of hazard -> enters 50m radius -> triggers alert
        val enterState = engine.evaluate(
            userLat = 24.64900,
            userLon = 75.94642,
            hazards = listOf(hazard),
            alertRadiusMeters = 50f,
            isDemoMode = false,
            nowMillis = 5_000L
        )
        assertTrue(enterState.isWithinAlertRadius)
        assertTrue(enterState.alertTriggeredNow)
        assertEquals(44.5f, enterState.distanceMeters ?: 0f, 3f)

        // Still inside radius 2s later -> withinRadius remains true, but does NOT re-trigger
        val stillInside = engine.evaluate(
            userLat = 24.64915,
            userLon = 75.94642,
            hazards = listOf(hazard),
            alertRadiusMeters = 50f,
            isDemoMode = false,
            nowMillis = 7_000L
        )
        assertTrue(stillInside.isWithinAlertRadius)
        assertFalse(stillInside.alertTriggeredNow)

        // Move > 65m away (50m + 15m hysteresis) and wait past cooldown -> re-arms
        engine.evaluate(
            userLat = 24.65010,
            userLon = 75.94642,
            hazards = listOf(hazard),
            alertRadiusMeters = 50f,
            isDemoMode = false,
            nowMillis = 25_000L
        )
        val reEnter = engine.evaluate(
            userLat = 24.64910,
            userLon = 75.94642,
            hazards = listOf(hazard),
            alertRadiusMeters = 50f,
            isDemoMode = false,
            nowMillis = 30_000L
        )
        assertTrue(reEnter.isWithinAlertRadius)
        assertTrue(reEnter.alertTriggeredNow)
    }

    @Test
    fun `demo route simulated hazard triggers within 50m with simulated flag`() {
        val engine = ProximityAlertEngine()
        val simHazard = com.rastaguard.ai.data.model.DemoRouteData.simulatedHazards.first()
        val state = engine.evaluate(
            userLat = simHazard.latitude - 0.0003, // ~33m south
            userLon = simHazard.longitude,
            hazards = com.rastaguard.ai.data.model.DemoRouteData.simulatedHazards,
            alertRadiusMeters = 50f,
            isDemoMode = true,
            nowMillis = 10_000L
        )
        assertTrue(state.isDemoMode)
        assertTrue(state.isWithinAlertRadius)
        assertTrue(state.alertTriggeredNow)
        assertTrue(state.statusText.startsWith("SIMULATED DEMO"))
    }
}
