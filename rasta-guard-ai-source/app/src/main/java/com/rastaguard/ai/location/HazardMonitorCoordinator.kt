package com.rastaguard.ai.location

import com.rastaguard.ai.alerts.HazardAlertController
import com.rastaguard.ai.data.local.SettingsDataStore
import com.rastaguard.ai.data.model.GeoPoint
import com.rastaguard.ai.data.model.HazardProximityState
import com.rastaguard.ai.data.model.HazardTarget
import com.rastaguard.ai.data.repository.PotholeRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Coordinates real GPS proximity alerts (FusedLocationProvider + Room pending reports)
 * OR completely isolated NH52 Demo progressive stage alerts.
 */
class HazardMonitorCoordinator(
    private val scope: CoroutineScope,
    private val locationTracker: LocationTracker,
    private val repository: PotholeRepository,
    private val settingsStore: SettingsDataStore,
    private val proximityEngine: ProximityAlertEngine,
    private val demoNavEngine: DemoNavigationEngine,
    private val alertController: HazardAlertController
) {
    private val _liveLocation = MutableStateFlow<GeoPoint?>(null)
    val liveLocation: StateFlow<GeoPoint?> = _liveLocation.asStateFlow()

    private val _hasLocationPermission = MutableStateFlow(locationTracker.hasLocationPermission())
    val hasLocationPermission: StateFlow<Boolean> = _hasLocationPermission.asStateFlow()

    private var locationJob: Job? = null
    private var lastFiredDemoStage: DemoWarningStage? = null

    val proximityState: StateFlow<HazardProximityState> = combine(
        _liveLocation,
        repository.pendingGeotaggedReports,
        demoNavEngine.state,
        settingsStore.settingsFlow
    ) { liveLoc, pendingReports, demoState, settings ->
        if (demoState.isActive) {
            val hazard = demoState.hazard
            val target = HazardTarget(
                id = hazard.id,
                latitude = hazard.latitude,
                longitude = hazard.longitude,
                label = "NH52 DEMO HAZARD",
                severity = hazard.severity.name,
                isSimulated = true,
                confidence = null
            )
            val dist = demoState.distanceToHazardMeters
            val activeStage = demoState.warningStage
            val newStage = demoState.lastSpokenEvent

            // Fire TTS + vibration strictly once per newly entered stage while Demo is running
            var triggeredNow = false
            if (demoState.isRunning && newStage != null && newStage != lastFiredDemoStage) {
                lastFiredDemoStage = newStage
                triggeredNow = true
                val spoken = when (newStage) {
                    DemoWarningStage.APPROACH_75M -> "Pothole ahead, 75 meters. Slow down."
                    DemoWarningStage.WARNING_50M -> "Warning! Pothole ${dist.roundToInt()} meters ahead. Slow down."
                    DemoWarningStage.CRITICAL_20M -> "Critical hazard! Pothole ${dist.roundToInt()} meters ahead."
                    DemoWarningStage.IMMINENT_10M -> "Pothole ahead! ${dist.roundToInt()} meters away. Slow down."
                    DemoWarningStage.NONE -> null
                }
                if (spoken != null) {
                    alertController.triggerCustomWarning(
                        spokenMessage = spoken,
                        enableTts = settings.ttsEnabled,
                        enableVibration = settings.vibrationEnabled
                    )
                }
            } else if (!demoState.hasStarted && activeStage == DemoWarningStage.NONE) {
                lastFiredDemoStage = null
            }

            val bearing = GeoUtils.bearingDegrees(
                demoState.currentPosition.latitude,
                demoState.currentPosition.longitude,
                hazard.latitude,
                hazard.longitude
            )

            HazardProximityState(
                nearestHazard = target,
                distanceMeters = dist,
                bearingDegrees = bearing,
                isWithinAlertRadius = activeStage != DemoWarningStage.NONE,
                alertRadiusMeters = 75f,
                isDemoMode = true,
                alertTriggeredNow = triggeredNow,
                statusText = if (activeStage != DemoWarningStage.NONE) {
                    demoState.warningHeadline
                } else {
                    "NH52 Demo • ${dist.roundToInt()} m to ${hazard.id}"
                }
            )
        } else {
            lastFiredDemoStage = null
            val targets = pendingReports.mapNotNull { report ->
                val lat = report.latitude ?: return@mapNotNull null
                val lon = report.longitude ?: return@mapNotNull null
                HazardTarget(
                    id = "RPT-${report.id}",
                    latitude = lat,
                    longitude = lon,
                    label = "${report.label} • ${report.roadName}",
                    severity = report.severity,
                    isSimulated = false,
                    confidence = report.confidence
                )
            }
            if (liveLoc == null) {
                HazardProximityState(
                    alertRadiusMeters = settings.alertRadiusMeters,
                    isDemoMode = false,
                    statusText = if (_hasLocationPermission.value) {
                        "Acquiring live GPS fix..."
                    } else {
                        "Grant Location permission for live ${settings.alertRadiusMeters.roundToInt()}m GPS alerts"
                    }
                )
            } else {
                val evaluated = proximityEngine.evaluate(
                    userLat = liveLoc.latitude,
                    userLon = liveLoc.longitude,
                    hazards = targets,
                    alertRadiusMeters = settings.alertRadiusMeters,
                    isDemoMode = false,
                    nowMillis = System.currentTimeMillis()
                )
                if (evaluated.alertTriggeredNow) {
                    alertController.triggerAlert(
                        distanceMeters = (evaluated.distanceMeters ?: settings.alertRadiusMeters).roundToInt(),
                        isSimulated = false,
                        enableTts = settings.ttsEnabled,
                        enableVibration = settings.vibrationEnabled
                    )
                }
                evaluated
            }
        }
    }.stateIn(
        scope = scope,
        started = SharingStarted.Eagerly,
        initialValue = HazardProximityState()
    )

    fun refreshLocationTracking() {
        val granted = locationTracker.hasLocationPermission()
        _hasLocationPermission.value = granted
        if (!granted) {
            locationJob?.cancel()
            locationJob = null
            return
        }
        if (locationJob?.isActive == true) return
        locationJob = scope.launch {
            locationTracker.getBestLastLocation()?.let { _liveLocation.value = it }
            locationTracker.observeLocationUpdates(1500L).collect { point ->
                _liveLocation.value = point
            }
        }
    }

    suspend fun getCurrentGpsForReport(): GeoPoint? {
        return _liveLocation.value ?: locationTracker.getBestLastLocation()?.also {
            _liveLocation.value = it
        }
    }
}
