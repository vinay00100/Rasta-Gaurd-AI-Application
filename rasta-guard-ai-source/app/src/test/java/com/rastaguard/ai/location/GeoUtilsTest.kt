package com.rastaguard.ai.location

import com.rastaguard.ai.data.model.DemoRouteData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GeoUtilsTest {

    @Test
    fun `haversine distance between identical coordinates is zero`() {
        val d = GeoUtils.haversineDistanceMeters(24.6476, 75.9465, 24.6476, 75.9465)
        assertEquals(0f, d, 0.001f)
    }

    @Test
    fun `haversine distance matches known Ramganj Mandi to Kota NH52 span`() {
        val straightMeters = GeoUtils.haversineDistanceMeters(
            24.64760, 75.94650,
            25.18000, 75.86480
        )
        // Straight-line Ramganj Mandi to Kota is ~59-61 km (road NH52 is ~65 km)
        assertTrue("Expected ~59-62 km, got $straightMeters m", straightMeters in 57_000f..63_000f)
    }

    @Test
    fun `one degree latitude difference is approximately 111 km`() {
        val dist = GeoUtils.haversineDistanceMeters(24.0, 75.0, 25.0, 75.0)
        assertEquals(111_195f, dist, 500f)
    }
}
