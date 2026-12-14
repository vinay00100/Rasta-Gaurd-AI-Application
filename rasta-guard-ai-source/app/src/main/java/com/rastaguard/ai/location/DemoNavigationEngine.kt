package com.rastaguard.ai.location

import com.rastaguard.ai.data.model.DemoHazard
import com.rastaguard.ai.data.model.DemoRouteData
import com.rastaguard.ai.data.model.GeoPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

enum class DemoWarningStage(val thresholdMeters: Float) {
    NONE(Float.MAX_VALUE),
    APPROACH_75M(75f),
    WARNING_50M(50f),
    CRITICAL_20M(20f),
    IMMINENT_10M(10f)
}

data class DemoWarningEvaluation(
    val activeStage: DemoWarningStage = DemoWarningStage.NONE,
    val newlyTriggeredStage: DemoWarningStage? = null,
    val distanceMeters: Float = 0f,
    val headline: String = "",
    val subheadline: String = "",
    val actionPrompt: String = "",
    val spokenMessage: String? = null
)

/**
 * Pure Kotlin deterministic distance-based warning engine for NH52 Demo Mode.
 * Evaluates actual simulated Haversine distance against fixed threshold stages:
 * > 75m (none), <= 75m, <= 50m, <= 20m, <= 10m.
 * Each stage triggers strictly once per approach and resets when simulation resets.
 */
class DemoWarningEngine {

    private val triggeredStages = mutableSetOf<DemoWarningStage>()

    fun evaluate(
        vehiclePos: GeoPoint,
        hazard: DemoHazard,
        vehicleSegmentIndex: Int
    ): DemoWarningEvaluation {
        val distance = GeoUtils.haversineDistanceMeters(
            vehiclePos.latitude,
            vehiclePos.longitude,
            hazard.latitude,
            hazard.longitude
        )
        val roundedMeters = distance.roundToInt()

        // Once the vehicle has cleared > 25m past the hazard waypoint, clear active warning
        val passedHazard = vehicleSegmentIndex >= hazard.routeWaypointIndex && distance > 25f
        if (passedHazard || distance > 75f) {
            return DemoWarningEvaluation(
                activeStage = DemoWarningStage.NONE,
                newlyTriggeredStage = null,
                distanceMeters = distance
            )
        }

        val currentStage = when {
            distance <= 10f -> DemoWarningStage.IMMINENT_10M
            distance <= 20f -> DemoWarningStage.CRITICAL_20M
            distance <= 50f -> DemoWarningStage.WARNING_50M
            else -> DemoWarningStage.APPROACH_75M
        }

        val newlyTriggered = if (triggeredStages.add(currentStage)) currentStage else null

        val (headline, subheadline, actionPrompt, spoken) = when (currentStage) {
            DemoWarningStage.IMMINENT_10M -> Quad(
                "POTHOLE AHEAD",
                "${hazard.id} • $roundedMeters METRES AWAY",
                "SLOW DOWN",
                "Pothole ahead. $roundedMeters meters away. Slow down immediately."
            )
            DemoWarningStage.CRITICAL_20M -> Quad(
                "CRITICAL PROXIMITY WARNING",
                "${hazard.id} • $roundedMeters METRES AWAY",
                "REDUCE SPEED NOW",
                "Critical proximity warning. Pothole $roundedMeters meters ahead."
            )
            DemoWarningStage.WARNING_50M -> Quad(
                "APPROACHING HAZARD WARNING",
                "${hazard.id} • $roundedMeters METRES AWAY",
                "SLOW DOWN",
                "Warning. Pothole $roundedMeters meters ahead on NH52. Slow down."
            )
            DemoWarningStage.APPROACH_75M -> Quad(
                "POTHOLE AHEAD — 75 METERS. SLOW DOWN",
                "${hazard.id} • $roundedMeters m ahead",
                "PREPARE TO SLOW",
                "Pothole ahead, 75 meters. Slow down."
            )
            DemoWarningStage.NONE -> Quad("", "", "", null)
        }

        return DemoWarningEvaluation(
            activeStage = currentStage,
            newlyTriggeredStage = newlyTriggered,
            distanceMeters = distance,
            headline = headline,
            subheadline = subheadline,
            actionPrompt = actionPrompt,
            spokenMessage = if (newlyTriggered != null) spoken else null
        )
    }

    fun reset() {
        triggeredStages.clear()
    }

    private data class Quad(
        val a: String,
        val b: String,
        val c: String,
        val d: String?
    )
}

data class DemoNavState(
    val isActive: Boolean = false,
    val isRunning: Boolean = false,
    val hasStarted: Boolean = false,
    val isCompleted: Boolean = false,
    val currentPosition: GeoPoint = DemoRouteData.nh52RoadWaypoints.first(),
    val segmentIndex: Int = 0,
    val segmentFraction: Double = 0.0,
    val simulatedSpeedMps: Float = 14f,
    val routeLabel: String = "NH52 DEMO: Ramganj Mandi → Morak",
    val hazard: DemoHazard = DemoRouteData.fixedDemoHazard,
    val distanceToHazardMeters: Float = GeoUtils.haversineDistanceMeters(
        DemoRouteData.nh52RoadWaypoints.first().latitude,
        DemoRouteData.nh52RoadWaypoints.first().longitude,
        DemoRouteData.fixedDemoHazard.latitude,
        DemoRouteData.fixedDemoHazard.longitude
    ),
    val warningStage: DemoWarningStage = DemoWarningStage.NONE,
    val warningHeadline: String = "",
    val warningSubheadline: String = "",
    val warningActionPrompt: String = "",
    val lastSpokenEvent: DemoWarningStage? = null
)

/**
 * Deterministic road-aligned demo simulator along real OSM NH52 trunk geometry.
 * Strictly isolated from live FusedLocationProvider GPS and Room database.
 */
class DemoNavigationEngine(private val scope: CoroutineScope) {

    private val warningEngine = DemoWarningEngine()

    private val _state = MutableStateFlow(buildEvaluatedState(
        cur = DemoNavState(),
        isActive = false,
        isRunning = false,
        hasStarted = false,
        isCompleted = false
    ))
    val state: StateFlow<DemoNavState> = _state.asStateFlow()

    private var tickerJob: Job? = null

    fun setDemoModeEnabled(enabled: Boolean) {
        if (!enabled) {
            pause()
            _state.value = _state.value.copy(isActive = false, isRunning = false)
        } else {
            val cur = _state.value
            _state.value = buildEvaluatedState(
                cur = cur,
                isActive = true,
                isRunning = cur.isRunning,
                hasStarted = cur.hasStarted,
                isCompleted = cur.isCompleted
            )
        }
    }

    fun start(speedMps: Float) {
        val base = if (_state.value.isCompleted) {
            warningEngine.reset()
            _state.value.copy(
                segmentIndex = 0,
                segmentFraction = 0.0,
                currentPosition = DemoRouteData.nh52RoadWaypoints.first(),
                isCompleted = false
            )
        } else {
            _state.value
        }

        _state.value = buildEvaluatedState(
            cur = base.copy(simulatedSpeedMps = speedMps),
            isActive = true,
            isRunning = true,
            hasStarted = true,
            isCompleted = false
        )

        tickerJob?.cancel()
        tickerJob = scope.launch {
            val tickMs = 200L
            while (isActive && _state.value.isRunning) {
                delay(tickMs)
                if (_state.value.isRunning) {
                    advanceBySeconds(tickMs / 1000.0)
                }
            }
        }
    }

    fun pause() {
        tickerJob?.cancel()
        tickerJob = null
        _state.value = _state.value.copy(isRunning = false)
    }

    fun reset() {
        pause()
        warningEngine.reset()
        val initial = _state.value.copy(
            segmentIndex = 0,
            segmentFraction = 0.0,
            currentPosition = DemoRouteData.nh52RoadWaypoints.first(),
            hasStarted = false,
            isCompleted = false
        )
        _state.value = buildEvaluatedState(
            cur = initial,
            isActive = _state.value.isActive,
            isRunning = false,
            hasStarted = false,
            isCompleted = false
        )
    }

    fun updateSpeed(speedMps: Float) {
        _state.value = _state.value.copy(simulatedSpeedMps = speedMps)
    }

    private fun advanceBySeconds(dtSeconds: Double) {
        val waypoints = DemoRouteData.nh52RoadWaypoints
        val cur = _state.value
        if (cur.segmentIndex >= waypoints.lastIndex) {
            pause()
            _state.value = cur.copy(isCompleted = true, isRunning = false)
            return
        }

        var remainingMeters = cur.simulatedSpeedMps * dtSeconds
        var nextIndex = cur.segmentIndex
        var nextFraction = cur.segmentFraction

        while (remainingMeters > 0.0 && nextIndex < waypoints.lastIndex) {
            val start = waypoints[nextIndex]
            val end = waypoints[nextIndex + 1]
            val segMeters = GeoUtils.haversineDistanceMeters(
                start.latitude, start.longitude, end.latitude, end.longitude
            ).toDouble().coerceAtLeast(0.5)
            val distToSegEnd = segMeters * (1.0 - nextFraction)
            if (remainingMeters >= distToSegEnd) {
                remainingMeters -= distToSegEnd
                nextIndex += 1
                nextFraction = 0.0
            } else {
                nextFraction += remainingMeters / segMeters
                remainingMeters = 0.0
            }
        }

        if (nextIndex >= waypoints.lastIndex) {
            pause()
            val endPos = waypoints.last()
            val finishedState = cur.copy(
                segmentIndex = waypoints.lastIndex,
                segmentFraction = 0.0,
                currentPosition = endPos
            )
            _state.value = buildEvaluatedState(
                cur = finishedState,
                isActive = cur.isActive,
                isRunning = false,
                hasStarted = true,
                isCompleted = true
            )
            return
        }

        val updatedPos = GeoUtils.interpolate(
            waypoints[nextIndex],
            waypoints[nextIndex + 1],
            nextFraction
        )
        val movedState = cur.copy(
            segmentIndex = nextIndex,
            segmentFraction = nextFraction,
            currentPosition = updatedPos
        )
        _state.value = buildEvaluatedState(
            cur = movedState,
            isActive = cur.isActive,
            isRunning = true,
            hasStarted = true,
            isCompleted = false
        )
    }

    private fun buildEvaluatedState(
        cur: DemoNavState,
        isActive: Boolean,
        isRunning: Boolean,
        hasStarted: Boolean,
        isCompleted: Boolean
    ): DemoNavState {
        val eval = warningEngine.evaluate(
            vehiclePos = cur.currentPosition,
            hazard = cur.hazard,
            vehicleSegmentIndex = cur.segmentIndex
        )
        return cur.copy(
            isActive = isActive,
            isRunning = isRunning,
            hasStarted = hasStarted,
            isCompleted = isCompleted,
            distanceToHazardMeters = eval.distanceMeters,
            warningStage = eval.activeStage,
            warningHeadline = eval.headline,
            warningSubheadline = eval.subheadline,
            warningActionPrompt = eval.actionPrompt,
            lastSpokenEvent = eval.newlyTriggeredStage
        )
    }
}
