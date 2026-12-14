package com.rastaguard.ai.data.model

import com.rastaguard.ai.data.local.HazardSeverity

enum class DemoHazardType {
    POTHOLE
}

enum class DemoHazardStatus {
    PENDING,
    REPAIRED
}

data class DemoHazard(
    val id: String,
    val type: DemoHazardType,
    val severity: HazardSeverity,
    val status: DemoHazardStatus,
    val latitude: Double,
    val longitude: Double,
    val roadName: String,
    val routeWaypointIndex: Int
)

/**
 * Presentation-ready preloaded NH52 demonstration pothole dataset strictly isolated from
 * user citizen reports (Room pothole_reports) and Citizen Safety Points.
 */
data class PreloadedDemoPothole(
    val id: String,
    val latitude: Double,
    val longitude: Double,
    val hazardType: String = "Pothole",
    val locality: String,
    val roadName: String,
    val severity: HazardSeverity,
    val status: DemoHazardStatus,
    val description: String,
    val timestampMillis: Long,
    val source: String = "DEMO DATA"
)

/**
 * Deterministic road-aligned NH52 Demo route between Ramganj Mandi and Morak,
 * plus 18 preloaded demonstration potholes along Ramganj Mandi -> Morak -> Dara -> Ravtha Road -> Kota.
 *
 * All coordinates are extracted directly from the bundled OpenStreetMap Mapsforge file
 * (nh52_corridor.map, bounds 24.50..25.30 N, 75.65..76.15 E).
 */
object DemoRouteData {

    val nh52RoadWaypoints: List<GeoPoint> = listOf(
        GeoPoint(24.689280, 76.023056, "NH52 Ramganj Mandi Outskirts (Start)"),
        GeoPoint(24.689987, 76.022399, "NH52 Bend Northbound"),
        GeoPoint(24.690897, 76.021206, "NH52 KM 0.26 — Hazard Zone"),
        GeoPoint(24.691546, 76.019956, "NH52 Morak Approach"),
        GeoPoint(24.691877, 76.019219, "NH52 Straight"),
        GeoPoint(24.692004, 76.018935, "NH52 Curve"),
        GeoPoint(24.692479, 76.017876, "NH52 Bridge Approach"),
        GeoPoint(24.693018, 76.017047, "NH52 Bridge South"),
        GeoPoint(24.693302, 76.016651, "NH52 Overbridge"),
        GeoPoint(24.693714, 76.016218, "NH52 Overbridge North"),
        GeoPoint(24.694183, 76.015758, "NH52 Toward Morak"),
        GeoPoint(24.694827, 76.015305, "NH52 Segment B"),
        GeoPoint(24.695528, 76.014948, "NH52 Segment C"),
        GeoPoint(24.696444, 76.014553, "NH52 Morak Corridor End")
    )

    // Backward-compatible alias used by unit tests/existing callers
    val nh52Waypoints: List<GeoPoint> = nh52RoadWaypoints

    /**
     * Single fixed predefined demo pothole placed directly on OSM NH52 node [2]
     * (~260.3m road distance ahead of start [0]), strictly separate from Room database.
     */
    val fixedDemoHazard = DemoHazard(
        id = "NH52_POTHOLE_01",
        type = DemoHazardType.POTHOLE,
        severity = HazardSeverity.HIGH,
        status = DemoHazardStatus.PENDING,
        latitude = 24.690897,
        longitude = 76.021206,
        roadName = "NH52 • Ramganj Mandi → Morak",
        routeWaypointIndex = 2
    )

    val simulatedHazards: List<HazardTarget> = listOf(
        HazardTarget(
            id = fixedDemoHazard.id,
            latitude = fixedDemoHazard.latitude,
            longitude = fixedDemoHazard.longitude,
            label = "NH52 DEMO HAZARD (${fixedDemoHazard.id})",
            severity = fixedDemoHazard.severity.name,
            isSimulated = true,
            confidence = null
        )
    )

    private const val BASE_DEMO_TS = 1765324800000L // Deterministic presentation base timestamp

    /**
     * 18 preloaded demonstration potholes distributed geographically across mapped roads in
     * Ramganj Mandi -> Morak -> Dara -> Ravtha Road -> Kota within nh52_corridor.map bounds.
     */
    val preloadedCorridorHazards: List<PreloadedDemoPothole> = listOf(
        // --- Ramganj Mandi (4 markers) ---
        PreloadedDemoPothole(
            id = "DEMO-RGM-01",
            latitude = 24.650716,
            longitude = 75.941504,
            locality = "Ramganj Mandi",
            roadName = "SH9A Link Road, Ramganj Mandi",
            severity = HazardSeverity.HIGH,
            status = DemoHazardStatus.PENDING,
            description = "Deep asphalt edge crater near heavy stone-truck turnoff.",
            timestampMillis = BASE_DEMO_TS - 3_600_000L * 2
        ),
        PreloadedDemoPothole(
            id = "DEMO-RGM-02",
            latitude = 24.658413,
            longitude = 76.034920,
            locality = "Ramganj Mandi",
            roadName = "NH52 South Entry, Ramganj Mandi",
            severity = HazardSeverity.HIGH,
            status = DemoHazardStatus.PENDING,
            description = "Multi-wheel rutting and sunken carriageway surface on NH52 northbound lane.",
            timestampMillis = BASE_DEMO_TS - 3_600_000L * 5
        ),
        PreloadedDemoPothole(
            id = "DEMO-RGM-03",
            latitude = 24.668203,
            longitude = 76.033004,
            locality = "Ramganj Mandi",
            roadName = "NH52 Bypass Junction, Ramganj Mandi",
            severity = HazardSeverity.MEDIUM,
            status = DemoHazardStatus.PENDING,
            description = "Moderate surface breakup before highway merge curve.",
            timestampMillis = BASE_DEMO_TS - 3_600_000L * 8
        ),
        PreloadedDemoPothole(
            id = "DEMO-RGM-04",
            latitude = 24.680895,
            longitude = 76.028360,
            locality = "Ramganj Mandi",
            roadName = "NH52 North Outskirts, Ramganj Mandi",
            severity = HazardSeverity.LOW,
            status = DemoHazardStatus.REPAIRED,
            description = "Previously reported shoulder depression patched with hot-mix asphalt.",
            timestampMillis = BASE_DEMO_TS - 3_600_000L * 24
        ),

        // --- Morak (4 markers) ---
        PreloadedDemoPothole(
            id = "DEMO-MRK-01",
            latitude = 24.716741,
            longitude = 75.990357,
            locality = "Morak",
            roadName = "NH52 Morak Toll Approach",
            severity = HazardSeverity.HIGH,
            status = DemoHazardStatus.PENDING,
            description = "Severe wheel-track pothole on high-speed freight lane near Morak.",
            timestampMillis = BASE_DEMO_TS - 3_600_000L * 4
        ),
        PreloadedDemoPothole(
            id = "DEMO-MRK-02",
            latitude = 24.727235,
            longitude = 75.958209,
            locality = "Morak",
            roadName = "Morak Station Collector Road",
            severity = HazardSeverity.MEDIUM,
            status = DemoHazardStatus.PENDING,
            description = "Broken culvert edge causing sudden dip for two-wheelers.",
            timestampMillis = BASE_DEMO_TS - 3_600_000L * 11
        ),
        PreloadedDemoPothole(
            id = "DEMO-MRK-03",
            latitude = 24.730024,
            longitude = 75.993336,
            locality = "Morak",
            roadName = "Old National Highway NH52, Morak",
            severity = HazardSeverity.LOW,
            status = DemoHazardStatus.REPAIRED,
            description = "Surface crack cluster filled and sealed after monsoon inspection.",
            timestampMillis = BASE_DEMO_TS - 3_600_000L * 36
        ),
        PreloadedDemoPothole(
            id = "DEMO-MRK-04",
            latitude = 24.758737,
            longitude = 75.989145,
            locality = "Morak",
            roadName = "NH52 Morak–Dara Stretch",
            severity = HazardSeverity.MEDIUM,
            status = DemoHazardStatus.PENDING,
            description = "Uneven bitumen patch along northbound highway shoulder.",
            timestampMillis = BASE_DEMO_TS - 3_600_000L * 14
        ),

        // --- Dara (3 markers) ---
        PreloadedDemoPothole(
            id = "DEMO-DAR-01",
            latitude = 24.812726,
            longitude = 75.995731,
            locality = "Dara",
            roadName = "NH52 Dara Ghat Pass",
            severity = HazardSeverity.HIGH,
            status = DemoHazardStatus.PENDING,
            description = "Sharp pothole inside narrow ghat curve requiring early speed reduction.",
            timestampMillis = BASE_DEMO_TS - 3_600_000L * 3
        ),
        PreloadedDemoPothole(
            id = "DEMO-DAR-02",
            latitude = 24.834953,
            longitude = 76.004794,
            locality = "Dara",
            roadName = "NH52 Dara Town Crossing",
            severity = HazardSeverity.MEDIUM,
            status = DemoHazardStatus.PENDING,
            description = "Sunken utility trench depression across outer slow lane.",
            timestampMillis = BASE_DEMO_TS - 3_600_000L * 16
        ),
        PreloadedDemoPothole(
            id = "DEMO-DAR-03",
            latitude = 24.851854,
            longitude = 75.981295,
            locality = "Dara",
            roadName = "NH52 Dara North Valley",
            severity = HazardSeverity.LOW,
            status = DemoHazardStatus.REPAIRED,
            description = "Resurfaced expansion-joint dip north of Dara forest corridor.",
            timestampMillis = BASE_DEMO_TS - 3_600_000L * 48
        ),

        // --- Ravtha Road (3 markers) ---
        PreloadedDemoPothole(
            id = "DEMO-RAV-01",
            latitude = 24.909711,
            longitude = 75.932021,
            locality = "Ravtha Road",
            roadName = "Ravtha Road Link Highway",
            severity = HazardSeverity.HIGH,
            status = DemoHazardStatus.PENDING,
            description = "Cluster of deep monsoon potholes approaching Ravtha railway crossing.",
            timestampMillis = BASE_DEMO_TS - 3_600_000L * 6
        ),
        PreloadedDemoPothole(
            id = "DEMO-RAV-02",
            latitude = 24.935955,
            longitude = 75.948135,
            locality = "Ravtha Road",
            roadName = "NH52 Mandana–Ravtha Road Junction",
            severity = HazardSeverity.MEDIUM,
            status = DemoHazardStatus.PENDING,
            description = "Aggregate ravelling and shallow depression near deceleration lane.",
            timestampMillis = BASE_DEMO_TS - 3_600_000L * 19
        ),
        PreloadedDemoPothole(
            id = "DEMO-RAV-03",
            latitude = 24.967091,
            longitude = 75.934482,
            locality = "Ravtha Road",
            roadName = "NH52 Ravtha–Anantpura Stretch",
            severity = HazardSeverity.LOW,
            status = DemoHazardStatus.REPAIRED,
            description = "Repaired tarmac section checked during corridor demo baseline.",
            timestampMillis = BASE_DEMO_TS - 3_600_000L * 54
        ),

        // --- Kota (4 markers) ---
        PreloadedDemoPothole(
            id = "DEMO-KOT-01",
            latitude = 25.048963,
            longitude = 75.877532,
            locality = "Kota",
            roadName = "NH52 Kota Southern Approach",
            severity = HazardSeverity.MEDIUM,
            status = DemoHazardStatus.PENDING,
            description = "Corrugated road cutout near logistics yard entrance.",
            timestampMillis = BASE_DEMO_TS - 3_600_000L * 7
        ),
        PreloadedDemoPothole(
            id = "DEMO-KOT-02",
            latitude = 25.097690,
            longitude = 75.855540,
            locality = "Kota",
            roadName = "NH27 / NH52 Kota Bypass Interchange",
            severity = HazardSeverity.HIGH,
            status = DemoHazardStatus.PENDING,
            description = "Wide circular pothole on bypass ramp requiring cautious braking.",
            timestampMillis = BASE_DEMO_TS - 3_600_000L * 1
        ),
        PreloadedDemoPothole(
            id = "DEMO-KOT-03",
            latitude = 25.144587,
            longitude = 75.853718,
            locality = "Kota",
            roadName = "NH52 Vigyan Nagar Flyover, Kota",
            severity = HazardSeverity.HIGH,
            status = DemoHazardStatus.PENDING,
            description = "Exposed steel joint gap and asphalt spalling near flyover descent.",
            timestampMillis = BASE_DEMO_TS - 3_600_000L * 9
        ),
        PreloadedDemoPothole(
            id = "DEMO-KOT-04",
            latitude = 25.170114,
            longitude = 75.852007,
            locality = "Kota",
            roadName = "NH52 Chhawani Flyover, Kota",
            severity = HazardSeverity.LOW,
            status = DemoHazardStatus.REPAIRED,
            description = "Cold-patch pothole repair completed at urban flyover lane.",
            timestampMillis = BASE_DEMO_TS - 3_600_000L * 72
        )
    )
}
