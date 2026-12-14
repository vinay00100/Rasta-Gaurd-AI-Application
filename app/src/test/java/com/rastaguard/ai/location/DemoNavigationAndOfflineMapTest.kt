package com.rastaguard.ai.location

import com.rastaguard.ai.data.model.DemoHazardStatus
import com.rastaguard.ai.data.model.DemoRouteData
import com.rastaguard.ai.data.model.GeoPoint
import com.rastaguard.ai.map.OfflineMapManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DemoNavigationAndOfflineMapTest {

    @Test
    fun `demo road route is non-empty and fixed hazard lies directly on road node`() {
        val waypoints = DemoRouteData.nh52RoadWaypoints
        val hazard = DemoRouteData.fixedDemoHazard
        assertTrue(waypoints.size >= 10)
        val hazardPt = waypoints[hazard.routeWaypointIndex]
        assertEquals(hazard.latitude, hazardPt.latitude, 0.000001)
        assertEquals(hazard.longitude, hazardPt.longitude, 0.000001)

        val initialDist = GeoUtils.haversineDistanceMeters(
            waypoints.first().latitude,
            waypoints.first().longitude,
            hazard.latitude,
            hazard.longitude
        )
        assertTrue("Expected > 200m clear approach ahead of hazard, got $initialDist", initialDist > 200f)
    }

    @Test
    fun `progressive distance warning engine fires 75m, 50m, 20m, 10m stages once per approach and resets`() {
        val engine = DemoWarningEngine()
        val hazard = DemoRouteData.fixedDemoHazard
        val start = DemoRouteData.nh52RoadWaypoints[1]
        val end = GeoPoint(hazard.latitude, hazard.longitude)
        val segLen = GeoUtils.haversineDistanceMeters(start.latitude, start.longitude, end.latitude, end.longitude)

        fun posAtMetersFromHazard(metersAway: Float): GeoPoint {
            val fraction = ((segLen - metersAway) / segLen).toDouble().coerceIn(0.0, 1.0)
            return GeoUtils.interpolate(start, end, fraction)
        }

        // > 75m: no warning
        val far = engine.evaluate(posAtMetersFromHazard(90f), hazard, 1)
        assertEquals(DemoWarningStage.NONE, far.activeStage)
        assertNull(far.newlyTriggeredStage)

        // <= 75m: triggers 75m stage once
        val s75 = engine.evaluate(posAtMetersFromHazard(72f), hazard, 1)
        assertEquals(DemoWarningStage.APPROACH_75M, s75.activeStage)
        assertEquals(DemoWarningStage.APPROACH_75M, s75.newlyTriggeredStage)

        // Still in 75m band (60m): activeStage holds, newlyTriggeredStage is null
        val s60 = engine.evaluate(posAtMetersFromHazard(60f), hazard, 1)
        assertEquals(DemoWarningStage.APPROACH_75M, s60.activeStage)
        assertNull(s60.newlyTriggeredStage)

        // <= 50m
        val s50 = engine.evaluate(posAtMetersFromHazard(48f), hazard, 1)
        assertEquals(DemoWarningStage.WARNING_50M, s50.activeStage)
        assertEquals(DemoWarningStage.WARNING_50M, s50.newlyTriggeredStage)

        // <= 20m
        val s20 = engine.evaluate(posAtMetersFromHazard(18f), hazard, 1)
        assertEquals(DemoWarningStage.CRITICAL_20M, s20.activeStage)
        assertEquals(DemoWarningStage.CRITICAL_20M, s20.newlyTriggeredStage)

        // <= 10m
        val s10 = engine.evaluate(posAtMetersFromHazard(9f), hazard, 1)
        assertEquals(DemoWarningStage.IMMINENT_10M, s10.activeStage)
        assertEquals(DemoWarningStage.IMMINENT_10M, s10.newlyTriggeredStage)
        assertEquals("POTHOLE AHEAD", s10.headline)

        // Repeated frame at 8m: no repeat trigger
        val s8 = engine.evaluate(posAtMetersFromHazard(8f), hazard, 1)
        assertNull(s8.newlyTriggeredStage)

        // Reset re-arms stages
        engine.reset()
        val re75 = engine.evaluate(posAtMetersFromHazard(72f), hazard, 1)
        assertEquals(DemoWarningStage.APPROACH_75M, re75.newlyTriggeredStage)
    }

    @Test
    fun `offline map metadata covers NH52 towns and ODbL attribution`() {
        assertTrue(OfflineMapManager.MAP_COVERAGE.contains("Ramganj Mandi"))
        assertTrue(OfflineMapManager.MAP_COVERAGE.contains("Morak"))
        assertTrue(OfflineMapManager.MAP_COVERAGE.contains("Kota"))
        assertEquals("© OpenStreetMap contributors", OfflineMapManager.OSM_ATTRIBUTION)
    }

    @Test
    fun `preloaded NH52 demo potholes are 15-20 distinct points within offline map bounds`() {
        val demoList = DemoRouteData.preloadedCorridorHazards
        assertTrue("Expected 15-20 demo hazards, got ${demoList.size}", demoList.size in 15..20)
        assertEquals(demoList.size, demoList.map { it.id }.toSet().size)

        val localities = demoList.map { it.locality }.toSet()
        assertTrue(localities.contains("Ramganj Mandi"))
        assertTrue(localities.contains("Morak"))
        assertTrue(localities.contains("Dara"))
        assertTrue(localities.contains("Ravtha Road"))
        assertTrue(localities.contains("Kota"))

        assertTrue(demoList.any { it.status == DemoHazardStatus.PENDING })
        assertTrue(demoList.any { it.status == DemoHazardStatus.REPAIRED })

        for (h in demoList) {
            assertEquals("DEMO DATA", h.source)
            assertTrue("Lat out of NH52 bounds for ${h.id}", h.latitude in 24.50..25.30)
            assertTrue("Lon out of NH52 bounds for ${h.id}", h.longitude in 75.65..76.15)
        }
    }
}
