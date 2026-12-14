package com.rastaguard.ai.sensors

import com.rastaguard.ai.alerts.HazardAlertController
import com.rastaguard.ai.data.local.DetectionSource
import com.rastaguard.ai.data.local.HazardVerificationState
import com.rastaguard.ai.data.local.SettingsDataStore
import com.rastaguard.ai.data.model.DetectionBox
import com.rastaguard.ai.data.model.GeoPoint
import com.rastaguard.ai.data.repository.PotholeRepository
import com.rastaguard.ai.location.GeoUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

data class UnifiedHazardWarning(
    val id: Long,
    val title: String,
    val label: String,
    val source: DetectionSource,
    val verificationState: HazardVerificationState,
    val confidence: Float?,
    val impactIntensity: Float?,
    val peakAccelMps2: Float?,
    val timestampMillis: Long,
    val latitude: Double?,
    val longitude: Double?,
    val eventLogId: Long? = null,
    val isConfirmedSaved: Boolean = false
)

/**
 * Combines live YOLO11n AI Camera detections and Accelerometer Vibration Sensor impacts into one
 * deduplicated warning pipeline. Merges matching AI + Sensor detections occurring within a 4s time
 * window and <= 25m GPS distance into a single BOTH event instead of firing duplicate warnings.
 */
class UnifiedHazardDetectionManager(
    private val scope: CoroutineScope,
    private val repository: PotholeRepository,
    private val settingsStore: SettingsDataStore,
    private val alertController: HazardAlertController
) {
    private val fusionTimeWindowMs = 4_000L
    private val fusionSpatialWindowMeters = 25f
    private val alertCooldownMs = 2_800L

    private val lock = Any()
    private var warningSeq = 0L
    private var lastAiTimestampMs = 0L
    private var lastAiBox: DetectionBox? = null
    private var lastAiLocation: GeoPoint? = null

    private var lastSensorTimestampMs = 0L
    private var lastSensorImpact: SensorImpactDetection? = null
    private var lastSensorLocation: GeoPoint? = null

    private var lastWarningAlertMillis = 0L

    private val _activeWarning = MutableStateFlow<UnifiedHazardWarning?>(null)
    val activeWarning: StateFlow<UnifiedHazardWarning?> = _activeWarning.asStateFlow()

    fun onAiDetections(detections: List<DetectionBox>, location: GeoPoint?, timestampMillis: Long = System.currentTimeMillis()) {
        val top = detections.maxByOrNull { it.confidence } ?: return
        val warningToShow: UnifiedHazardWarning?
        var shouldTriggerFeedback = false

        synchronized(lock) {
            lastAiTimestampMs = timestampMillis
            lastAiBox = top
            lastAiLocation = location

            val matchedSensor = lastSensorImpact?.takeIf {
                (timestampMillis - lastSensorTimestampMs) <= fusionTimeWindowMs &&
                    withinSpatialWindow(location, lastSensorLocation)
            }

            val current = _activeWarning.value
            val isDuplicateAiWarning = matchedSensor == null &&
                current != null &&
                (current.source == DetectionSource.AI_CAMERA || current.source == DetectionSource.BOTH) &&
                (timestampMillis - current.timestampMillis) < alertCooldownMs

            if (isDuplicateAiWarning) return

            val source = if (matchedSensor != null) DetectionSource.BOTH else DetectionSource.AI_CAMERA
            val verification = HazardVerificationState.AI_CONFIRMED
            val title = if (source == DetectionSource.BOTH) {
                "POTHOLE CONFIRMED AHEAD! (AI + SENSOR)"
            } else {
                "POTHOLE DETECTED AHEAD!"
            }

            warningSeq++
            warningToShow = UnifiedHazardWarning(
                id = warningSeq,
                title = title,
                label = top.label,
                source = source,
                verificationState = verification,
                confidence = top.confidence,
                impactIntensity = matchedSensor?.impactIntensity,
                peakAccelMps2 = matchedSensor?.peakDynamicAccelMps2,
                timestampMillis = timestampMillis,
                latitude = location?.latitude,
                longitude = location?.longitude
            )

            // Upgrade immediately when merging to BOTH; otherwise honor feedback cooldown
            val isUpgradeToBoth = matchedSensor != null && current?.source != DetectionSource.BOTH
            if (isUpgradeToBoth || (timestampMillis - lastWarningAlertMillis) >= alertCooldownMs) {
                lastWarningAlertMillis = timestampMillis
                shouldTriggerFeedback = true
            }
            _activeWarning.value = warningToShow
        }

        if (warningToShow != null) {
            persistLogAndMaybeFeedback(warningToShow, shouldTriggerFeedback)
        }
    }

    fun onSensorImpact(impact: SensorImpactDetection, location: GeoPoint?) {
        val ts = impact.timestampMillis
        val warningToShow: UnifiedHazardWarning?
        var shouldTriggerFeedback = false

        synchronized(lock) {
            lastSensorTimestampMs = ts
            lastSensorImpact = impact
            lastSensorLocation = location

            val matchedAi = lastAiBox?.takeIf {
                (ts - lastAiTimestampMs) <= fusionTimeWindowMs &&
                    withinSpatialWindow(location, lastAiLocation)
            }

            val current = _activeWarning.value
            val source = if (matchedAi != null) DetectionSource.BOTH else DetectionSource.VIBRATION_SENSOR
            val verification = if (matchedAi != null) {
                HazardVerificationState.AI_CONFIRMED
            } else {
                HazardVerificationState.SENSOR_POSSIBLE
            }
            val title = if (source == DetectionSource.BOTH) {
                "POTHOLE CONFIRMED AHEAD! (AI + SENSOR)"
            } else {
                "POSSIBLE POTHOLE DETECTED (SENSOR)"
            }

            warningSeq++
            warningToShow = UnifiedHazardWarning(
                id = warningSeq,
                title = title,
                label = matchedAi?.label ?: impact.label,
                source = source,
                verificationState = verification,
                confidence = matchedAi?.confidence,
                impactIntensity = impact.impactIntensity,
                peakAccelMps2 = impact.peakDynamicAccelMps2,
                timestampMillis = ts,
                latitude = location?.latitude,
                longitude = location?.longitude
            )

            val isUpgradeToBoth = matchedAi != null && current?.source != DetectionSource.BOTH
            if (isUpgradeToBoth || (ts - lastWarningAlertMillis) >= alertCooldownMs) {
                lastWarningAlertMillis = ts
                shouldTriggerFeedback = true
            }
            _activeWarning.value = warningToShow
        }

        if (warningToShow != null) {
            persistLogAndMaybeFeedback(warningToShow, shouldTriggerFeedback)
        }
    }

    fun markActiveWarningConfirmed(reportId: Long) {
        _activeWarning.value = _activeWarning.value?.copy(
            verificationState = HazardVerificationState.USER_CONFIRMED,
            isConfirmedSaved = true
        )
    }

    fun dismissWarning() {
        _activeWarning.value = null
    }

    private fun withinSpatialWindow(a: GeoPoint?, b: GeoPoint?): Boolean {
        if (a == null || b == null) return true // Indoors / no GPS lock falls back cleanly to time window
        return GeoUtils.haversineDistanceMeters(a.latitude, a.longitude, b.latitude, b.longitude) <= fusionSpatialWindowMeters
    }

    private fun persistLogAndMaybeFeedback(warning: UnifiedHazardWarning, triggerFeedback: Boolean) {
        scope.launch(Dispatchers.IO) {
            val logId = runCatching {
                repository.logDetectionEvent(
                    timestampMillis = warning.timestampMillis,
                    detectionSource = warning.source,
                    verificationState = warning.verificationState,
                    label = warning.label,
                    confidence = warning.confidence ?: 0f,
                    impactIntensity = warning.impactIntensity ?: 0f,
                    latitude = warning.latitude,
                    longitude = warning.longitude
                )
            }.getOrNull()

            if (logId != null && _activeWarning.value?.id == warning.id) {
                _activeWarning.value = _activeWarning.value?.copy(eventLogId = logId)
            }

            if (triggerFeedback) {
                val settings = settingsStore.settingsFlow.first()
                val spoken = when (warning.source) {
                    DetectionSource.BOTH -> "Pothole confirmed ahead by camera and vibration sensor. Slow down."
                    DetectionSource.AI_CAMERA -> "${warning.label} detected ahead."
                    DetectionSource.VIBRATION_SENSOR -> "Possible pothole impact detected. Drive carefully."
                }
                alertController.triggerCustomWarning(
                    spokenMessage = spoken,
                    enableTts = settings.ttsEnabled,
                    enableVibration = settings.vibrationEnabled,
                    playTone = true
                )
            }
        }
    }
}
