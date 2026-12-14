package com.rastaguard.ai.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "rasta_guard_settings")

data class AppSettings(
    val confidenceThreshold: Float = 0.35f,
    val alertRadiusMeters: Float = 50f,
    val ttsEnabled: Boolean = true,
    val vibrationEnabled: Boolean = true,
    val nightModeEnabled: Boolean = false,
    val autoFollowGps: Boolean = true,
    val cpuThreads: Int = 2,
    val useNnapi: Boolean = false,
    val pwdPortalUrl: String = DEFAULT_PWD_PORTAL_URL,
    val demoSpeedMps: Float = 14f, // ~50 km/h simulated highway speed along NH52
    val sensorDetectionEnabled: Boolean = true,
    val sensorImpactThresholdMps2: Float = 12.5f,
    val showDemoCorridorHazards: Boolean = true
) {
    companion object {
        // Configurable official public grievance / road portal URL (no invented backend API)
        const val DEFAULT_PWD_PORTAL_URL = "https://pgportal.gov.in/"
    }
}

class SettingsDataStore(private val context: Context) {

    private object Keys {
        val CONFIDENCE_THRESHOLD = floatPreferencesKey("confidence_threshold")
        val ALERT_RADIUS_METERS = floatPreferencesKey("alert_radius_meters")
        val TTS_ENABLED = booleanPreferencesKey("tts_enabled")
        val VIBRATION_ENABLED = booleanPreferencesKey("vibration_enabled")
        val NIGHT_MODE_ENABLED = booleanPreferencesKey("night_mode_enabled")
        val AUTO_FOLLOW_GPS = booleanPreferencesKey("auto_follow_gps")
        val CPU_THREADS = intPreferencesKey("cpu_threads")
        val USE_NNAPI = booleanPreferencesKey("use_nnapi")
        val PWD_PORTAL_URL = stringPreferencesKey("pwd_portal_url")
        val DEMO_SPEED_MPS = floatPreferencesKey("demo_speed_mps")
        val SENSOR_DETECTION_ENABLED = booleanPreferencesKey("sensor_detection_enabled")
        val SENSOR_IMPACT_THRESHOLD = floatPreferencesKey("sensor_impact_threshold")
        val SHOW_DEMO_CORRIDOR_HAZARDS = booleanPreferencesKey("show_demo_corridor_hazards")
    }

    val settingsFlow: Flow<AppSettings> = context.settingsDataStore.data.map { prefs ->
        AppSettings(
            confidenceThreshold = (prefs[Keys.CONFIDENCE_THRESHOLD] ?: 0.35f).coerceIn(0.15f, 0.85f),
            alertRadiusMeters = (prefs[Keys.ALERT_RADIUS_METERS] ?: 50f).coerceIn(20f, 150f),
            ttsEnabled = prefs[Keys.TTS_ENABLED] ?: true,
            vibrationEnabled = prefs[Keys.VIBRATION_ENABLED] ?: true,
            nightModeEnabled = prefs[Keys.NIGHT_MODE_ENABLED] ?: false,
            autoFollowGps = prefs[Keys.AUTO_FOLLOW_GPS] ?: true,
            cpuThreads = (prefs[Keys.CPU_THREADS] ?: 2).coerceIn(1, 4),
            useNnapi = prefs[Keys.USE_NNAPI] ?: false,
            pwdPortalUrl = prefs[Keys.PWD_PORTAL_URL]?.takeIf { it.isNotBlank() }
                ?: AppSettings.DEFAULT_PWD_PORTAL_URL,
            demoSpeedMps = (prefs[Keys.DEMO_SPEED_MPS] ?: 14f).coerceIn(5f, 30f),
            sensorDetectionEnabled = prefs[Keys.SENSOR_DETECTION_ENABLED] ?: true,
            sensorImpactThresholdMps2 = (prefs[Keys.SENSOR_IMPACT_THRESHOLD] ?: 12.5f).coerceIn(8.5f, 20.0f),
            showDemoCorridorHazards = prefs[Keys.SHOW_DEMO_CORRIDOR_HAZARDS] ?: true
        )
    }

    suspend fun updateConfidenceThreshold(value: Float) {
        context.settingsDataStore.edit { it[Keys.CONFIDENCE_THRESHOLD] = value.coerceIn(0.15f, 0.85f) }
    }

    suspend fun updateAlertRadiusMeters(value: Float) {
        context.settingsDataStore.edit { it[Keys.ALERT_RADIUS_METERS] = value.coerceIn(20f, 150f) }
    }

    suspend fun updateTtsEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.TTS_ENABLED] = enabled }
    }

    suspend fun updateVibrationEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.VIBRATION_ENABLED] = enabled }
    }

    suspend fun updateNightModeEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.NIGHT_MODE_ENABLED] = enabled }
    }

    suspend fun updateAutoFollowGps(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.AUTO_FOLLOW_GPS] = enabled }
    }

    suspend fun updateCpuThreads(threads: Int) {
        context.settingsDataStore.edit { it[Keys.CPU_THREADS] = threads.coerceIn(1, 4) }
    }

    suspend fun updateUseNnapi(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.USE_NNAPI] = enabled }
    }

    suspend fun updatePwdPortalUrl(url: String) {
        context.settingsDataStore.edit { it[Keys.PWD_PORTAL_URL] = url.trim() }
    }

    suspend fun updateDemoSpeedMps(speedMps: Float) {
        context.settingsDataStore.edit { it[Keys.DEMO_SPEED_MPS] = speedMps.coerceIn(5f, 30f) }
    }

    suspend fun updateSensorDetectionEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.SENSOR_DETECTION_ENABLED] = enabled }
    }

    suspend fun updateSensorImpactThreshold(thresholdMps2: Float) {
        context.settingsDataStore.edit { it[Keys.SENSOR_IMPACT_THRESHOLD] = thresholdMps2.coerceIn(8.5f, 20.0f) }
    }

    suspend fun updateShowDemoCorridorHazards(show: Boolean) {
        context.settingsDataStore.edit { it[Keys.SHOW_DEMO_CORRIDOR_HAZARDS] = show }
    }
}
