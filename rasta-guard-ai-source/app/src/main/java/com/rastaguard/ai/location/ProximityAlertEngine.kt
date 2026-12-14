package com.rastaguard.ai.location

import com.rastaguard.ai.data.model.HazardProximityState
import com.rastaguard.ai.data.model.HazardTarget
import kotlin.math.roundToInt

/**
 * Pure Kotlin 50m proximity warning engine with per-hazard cooldown and exit-hysteresis
 * so drivers receive timely advance voice/vibration alerts without continuous spam.
 */
class ProximityAlertEngine(
    private val cooldownMillis: Long = 15_000L,
    private val hysteresisExitMeters: Float = 15f
) {
    private val lastAlertTimestampByHazard = mutableMapOf<String, Long>()
    private val activeInsideRadiusHazardIds = mutableSetOf<String>()

    fun evaluate(
        userLat: Double,
        userLon: Double,
        hazards: List<HazardTarget>,
        alertRadiusMeters: Float,
        isDemoMode: Boolean,
        nowMillis: Long
    ): HazardProximityState {
        if (hazards.isEmpty()) {
            return HazardProximityState(
                alertRadiusMeters = alertRadiusMeters,
                isDemoMode = isDemoMode,
                statusText = if (isDemoMode) {
                    "SIMULATED DEMO • No hazards loaded"
                } else {
                    "No geotagged pending hazards saved yet"
                }
            )
        }

        var nearest: HazardTarget? = null
        var minDist = Float.MAX_VALUE
        for (hazard in hazards) {
            val dist = GeoUtils.haversineDistanceMeters(
                userLat, userLon, hazard.latitude, hazard.longitude
            )
            if (dist < minDist) {
                minDist = dist
                nearest = hazard
            }
            // Clear hysteresis lock once user has moved safely past (radius + hysteresisExitMeters)
            if (dist > alertRadiusMeters + hysteresisExitMeters) {
                activeInsideRadiusHazardIds.remove(hazard.id)
            }
        }

        val target = nearest ?: return HazardProximityState(alertRadiusMeters = alertRadiusMeters)
        val bearing = GeoUtils.bearingDegrees(userLat, userLon, target.latitude, target.longitude)
        val withinRadius = minDist <= alertRadiusMeters

        var shouldTriggerNow = false
        if (withinRadius) {
            val lastAlert = lastAlertTimestampByHazard[target.id]
            val cooldownElapsed = lastAlert == null || (nowMillis - lastAlert) >= cooldownMillis
            val newlyEntered = !activeInsideRadiusHazardIds.contains(target.id)
            if (newlyEntered && cooldownElapsed) {
                shouldTriggerNow = true
                lastAlertTimestampByHazard[target.id] = nowMillis
                activeInsideRadiusHazardIds.add(target.id)
            }
        }

        val prefix = if (isDemoMode) "SIMULATED DEMO • " else ""
        val roundedMeters = minDist.roundToInt()
        val statusText = if (withinRadius) {
            "${prefix}POTHOLE $roundedMeters METER AWAY — SLOW DOWN"
        } else {
            "${prefix}Nearest hazard: ${roundedMeters}m ahead"
        }

        return HazardProximityState(
            nearestHazard = target,
            distanceMeters = minDist,
            bearingDegrees = bearing,
            isWithinAlertRadius = withinRadius,
            alertRadiusMeters = alertRadiusMeters,
            isDemoMode = isDemoMode,
            alertTriggeredNow = shouldTriggerNow,
            statusText = statusText
        )
    }

    fun reset() {
        lastAlertTimestampByHazard.clear()
        activeInsideRadiusHazardIds.clear()
    }
}
