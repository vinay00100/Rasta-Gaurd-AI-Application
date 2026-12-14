package com.rastaguard.ai.data.model

data class GeoPoint(
    val latitude: Double,
    val longitude: Double,
    val name: String = ""
)

data class HazardTarget(
    val id: String,
    val latitude: Double,
    val longitude: Double,
    val label: String,
    val severity: String,
    val isSimulated: Boolean,
    val confidence: Float? = null
)

data class HazardProximityState(
    val nearestHazard: HazardTarget? = null,
    val distanceMeters: Float? = null,
    val bearingDegrees: Float? = null,
    val isWithinAlertRadius: Boolean = false,
    val alertRadiusMeters: Float = 50f,
    val isDemoMode: Boolean = false,
    val alertTriggeredNow: Boolean = false,
    val statusText: String = "Monitoring road hazards"
)
