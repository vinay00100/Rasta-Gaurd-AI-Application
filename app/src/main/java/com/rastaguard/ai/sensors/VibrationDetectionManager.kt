package com.rastaguard.ai.sensors

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.abs
import kotlin.math.sqrt

data class SensorImpactDetection(
    val timestampMillis: Long,
    val peakDynamicAccelMps2: Float,
    val peakVerticalAccelMps2: Float,
    val totalAccelMps2: Float,
    val impactIntensity: Float,
    val durationMs: Long,
    val label: String = "Possible Pothole"
)

data class SensorMonitorTelemetry(
    val isMonitoring: Boolean = false,
    val hasAccelerometer: Boolean = false,
    val hasGyroscope: Boolean = false,
    val currentDynamicAccelMps2: Float = 0f,
    val lastImpactIntensity: Float = 0f,
    val isPhoneHandlingSuppressed: Boolean = false
)

/**
 * Pure Kotlin road-impact filter for TYPE_ACCELEROMETER + optional TYPE_GYROSCOPE readings.
 *
 * Uses:
 * 1) Low-pass filter gravity removal (seeded cleanly on startup to avoid initial 9.8 m/s^2 spike).
 * 2) Gravity-aligned vertical impact projection (orientation-independent across dashboard mounts).
 * 3) Adaptive ambient roughness baseline + transient impulse duration check (30ms..420ms) to filter
 *    smooth acceleration, braking, and steady rough roads.
 * 4) Gyroscope rotation suppression to reject intentional hand pickup / twisting.
 * 5) Post-impact cooldown to prevent duplicate alerts per pothole.
 */
class RoadImpactAnalyzer(
    private val cooldownMillis: Long = 3_500L,
    private val minWarmupSamples: Int = 10,
    private val minImpactDurationMs: Long = 25L,
    private val maxImpactDurationMs: Long = 450L,
    private val gyroHandlingThresholdRadSec: Float = 3.5f
) {
    private val gravity = FloatArray(3)
    private var hasGravitySeed = false
    private var sampleCount = 0
    private var ambientNoiseBaseline = 0f

    private var lastGyroMag = 0f
    private var lastGyroHighAtMs = 0L

    private var candidateActive = false
    private var candidateStartMs = 0L
    private var candidatePeakDynamic = 0f
    private var candidatePeakVertical = 0f
    private var candidatePeakTotal = 0f
    private var lastEmitMillis = -cooldownMillis

    @Volatile
    var dynamicThresholdMps2: Float = 12.5f

    var currentDynamicAccel: Float = 0f
        private set

    var isHandlingSuppressed: Boolean = false
        private set

    fun onGyroSample(rx: Float, ry: Float, rz: Float, timestampMillis: Long) {
        val omega = sqrt(rx * rx + ry * ry + rz * rz)
        lastGyroMag = omega
        if (omega > gyroHandlingThresholdRadSec) {
            lastGyroHighAtMs = timestampMillis
            isHandlingSuppressed = true
        } else if (timestampMillis - lastGyroHighAtMs > 500L) {
            isHandlingSuppressed = false
        }
    }

    fun onAccelerometerSample(
        ax: Float,
        ay: Float,
        az: Float,
        timestampMillis: Long
    ): SensorImpactDetection? {
        val totalMag = sqrt(ax * ax + ay * ay + az * az)

        if (!hasGravitySeed) {
            gravity[0] = ax
            gravity[1] = ay
            gravity[2] = az
            hasGravitySeed = true
            sampleCount = 1
            currentDynamicAccel = 0f
            return null
        }

        // Low-pass filter isolates gravity (~50 Hz -> alpha 0.82)
        val alpha = 0.82f
        gravity[0] = alpha * gravity[0] + (1f - alpha) * ax
        gravity[1] = alpha * gravity[1] + (1f - alpha) * ay
        gravity[2] = alpha * gravity[2] + (1f - alpha) * az

        val lx = ax - gravity[0]
        val ly = ay - gravity[1]
        val lz = az - gravity[2]

        val dynMag = sqrt(lx * lx + ly * ly + lz * lz)
        currentDynamicAccel = dynMag

        sampleCount++
        if (sampleCount <= minWarmupSamples) {
            ambientNoiseBaseline = ambientNoiseBaseline * 0.7f + dynMag * 0.3f
            return null
        }

        // Vertical component projected along gravity vector (mount-angle independent)
        val gNorm = sqrt(gravity[0] * gravity[0] + gravity[1] * gravity[1] + gravity[2] * gravity[2])
            .coerceAtLeast(1f)
        val verticalMag = abs((lx * gravity[0] + ly * gravity[1] + lz * gravity[2]) / gNorm)

        // Update slow ambient vibration floor only during non-spike movement
        if (!candidateActive && dynMag < dynamicThresholdMps2 * 0.65f) {
            ambientNoiseBaseline = (ambientNoiseBaseline * 0.94f + dynMag * 0.06f).coerceAtMost(4.5f)
        }

        val handlingActive = isHandlingSuppressed && (timestampMillis - lastGyroHighAtMs <= 500L)
        if (handlingActive) {
            candidateActive = false
            return null
        }

        val adaptiveThreshold = dynamicThresholdMps2 + ambientNoiseBaseline * 0.35f
        val effectiveShock = maxOf(verticalMag * 1.15f, dynMag)

        if (effectiveShock >= adaptiveThreshold) {
            if (!candidateActive) {
                candidateActive = true
                candidateStartMs = timestampMillis
                candidatePeakDynamic = dynMag
                candidatePeakVertical = verticalMag
                candidatePeakTotal = totalMag
            } else {
                candidatePeakDynamic = maxOf(candidatePeakDynamic, dynMag)
                candidatePeakVertical = maxOf(candidatePeakVertical, verticalMag)
                candidatePeakTotal = maxOf(candidatePeakTotal, totalMag)
                // Prevent long sustained shaking/braking (> maxImpactDurationMs) from masquerading as a single pothole drop
                if (timestampMillis - candidateStartMs > maxImpactDurationMs) {
                    candidateActive = false
                }
            }
            return null
        }

        // Shock returned below half threshold -> validate transient pothole impulse completion
        if (candidateActive && dynMag < adaptiveThreshold * 0.6f) {
            val duration = (timestampMillis - candidateStartMs).coerceAtLeast(minImpactDurationMs)
            candidateActive = false
            if (duration <= maxImpactDurationMs &&
                candidatePeakVertical >= dynamicThresholdMps2 * 0.55f &&
                (timestampMillis - lastEmitMillis) >= cooldownMillis
            ) {
                lastEmitMillis = timestampMillis
                val intensity = ((candidatePeakDynamic - adaptiveThreshold * 0.5f) / 14f)
                    .coerceIn(0.30f, 1.0f)
                return SensorImpactDetection(
                    timestampMillis = timestampMillis,
                    peakDynamicAccelMps2 = candidatePeakDynamic,
                    peakVerticalAccelMps2 = candidatePeakVertical,
                    totalAccelMps2 = candidatePeakTotal,
                    impactIntensity = intensity,
                    durationMs = duration
                )
            }
        }
        return null
    }

    fun reset() {
        hasGravitySeed = false
        sampleCount = 0
        ambientNoiseBaseline = 0f
        lastGyroMag = 0f
        lastGyroHighAtMs = 0L
        candidateActive = false
        currentDynamicAccel = 0f
        isHandlingSuppressed = false
        lastEmitMillis = -cooldownMillis
    }
}

/**
 * Lifecycle-managed Android SensorManager wrapper automatically controlled by Live AI Scanner.
 */
class VibrationDetectionManager(context: Context) : SensorEventListener {

    private val sensorManager: SensorManager? =
        context.applicationContext.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val accelerometer: Sensor? = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private val gyroscope: Sensor? = sensorManager?.getDefaultSensor(Sensor.TYPE_GYROSCOPE)

    private val analyzer = RoadImpactAnalyzer()

    private val _telemetry = MutableStateFlow(
        SensorMonitorTelemetry(
            isMonitoring = false,
            hasAccelerometer = accelerometer != null,
            hasGyroscope = gyroscope != null
        )
    )
    val telemetry: StateFlow<SensorMonitorTelemetry> = _telemetry.asStateFlow()

    private val _impactEvents = MutableSharedFlow<SensorImpactDetection>(extraBufferCapacity = 8)
    val impactEvents: SharedFlow<SensorImpactDetection> = _impactEvents.asSharedFlow()

    @Volatile
    private var isRegistered = false

    fun updateThreshold(thresholdMps2: Float) {
        analyzer.dynamicThresholdMps2 = thresholdMps2.coerceIn(8.5f, 20.0f)
    }

    fun startMonitoring() {
        if (isRegistered || accelerometer == null || sensorManager == null) return
        analyzer.reset()
        sensorManager.registerListener(this, accelerometer, SensorManager.SENSOR_DELAY_GAME)
        gyroscope?.let {
            sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME)
        }
        isRegistered = true
        _telemetry.value = _telemetry.value.copy(
            isMonitoring = true,
            currentDynamicAccelMps2 = 0f,
            isPhoneHandlingSuppressed = false
        )
    }

    fun stopMonitoring() {
        if (!isRegistered) return
        sensorManager?.unregisterListener(this)
        isRegistered = false
        analyzer.reset()
        _telemetry.value = _telemetry.value.copy(
            isMonitoring = false,
            currentDynamicAccelMps2 = 0f,
            isPhoneHandlingSuppressed = false
        )
    }

    override fun onSensorChanged(event: SensorEvent) {
        val nowMs = System.currentTimeMillis()
        when (event.sensor.type) {
            Sensor.TYPE_GYROSCOPE -> {
                analyzer.onGyroSample(event.values[0], event.values[1], event.values[2], nowMs)
            }
            Sensor.TYPE_ACCELEROMETER -> {
                val detection = analyzer.onAccelerometerSample(
                    event.values[0],
                    event.values[1],
                    event.values[2],
                    nowMs
                )
                val currentDyn = analyzer.currentDynamicAccel
                val handled = analyzer.isHandlingSuppressed
                val cur = _telemetry.value
                if (detection != null) {
                    _telemetry.value = cur.copy(
                        currentDynamicAccelMps2 = currentDyn,
                        lastImpactIntensity = detection.impactIntensity,
                        isPhoneHandlingSuppressed = handled
                    )
                    _impactEvents.tryEmit(detection)
                } else if (kotlin.math.abs(cur.currentDynamicAccelMps2 - currentDyn) > 0.35f ||
                    cur.isPhoneHandlingSuppressed != handled
                ) {
                    _telemetry.value = cur.copy(
                        currentDynamicAccelMps2 = currentDyn,
                        isPhoneHandlingSuppressed = handled
                    )
                }
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}
