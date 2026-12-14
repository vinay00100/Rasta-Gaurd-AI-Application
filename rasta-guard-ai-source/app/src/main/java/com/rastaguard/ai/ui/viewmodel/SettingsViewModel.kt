package com.rastaguard.ai.ui.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rastaguard.ai.AppContainer
import com.rastaguard.ai.data.local.AppSettings
import com.rastaguard.ai.map.OfflineMapInfoState
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(private val container: AppContainer) : ViewModel() {

    val settings: StateFlow<AppSettings> = container.settingsStore.settingsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = AppSettings()
    )

    val offlineMapInfo: StateFlow<OfflineMapInfoState> = container.offlineMapManager.state

    fun setConfidenceThreshold(value: Float) = viewModelScope.launch {
        container.settingsStore.updateConfidenceThreshold(value)
    }

    fun setAlertRadiusMeters(value: Float) = viewModelScope.launch {
        container.settingsStore.updateAlertRadiusMeters(value)
    }

    fun setTtsEnabled(enabled: Boolean) = viewModelScope.launch {
        container.settingsStore.updateTtsEnabled(enabled)
    }

    fun setVibrationEnabled(enabled: Boolean) = viewModelScope.launch {
        container.settingsStore.updateVibrationEnabled(enabled)
    }

    fun setNightModeEnabled(enabled: Boolean) = viewModelScope.launch {
        container.settingsStore.updateNightModeEnabled(enabled)
    }

    fun setAutoFollowGps(enabled: Boolean) = viewModelScope.launch {
        container.settingsStore.updateAutoFollowGps(enabled)
    }

    fun setCpuThreads(threads: Int) = viewModelScope.launch {
        container.settingsStore.updateCpuThreads(threads)
    }

    fun setUseNnapi(enabled: Boolean) = viewModelScope.launch {
        container.settingsStore.updateUseNnapi(enabled)
    }

    fun setPwdPortalUrl(url: String) = viewModelScope.launch {
        container.settingsStore.updatePwdPortalUrl(url)
    }

    fun setDemoSpeedMps(speedMps: Float) = viewModelScope.launch {
        container.settingsStore.updateDemoSpeedMps(speedMps)
        container.demoNavEngine.updateSpeed(speedMps)
    }

    fun setSensorDetectionEnabled(enabled: Boolean) = viewModelScope.launch {
        container.settingsStore.updateSensorDetectionEnabled(enabled)
    }

    fun setSensorImpactThreshold(thresholdMps2: Float) = viewModelScope.launch {
        container.settingsStore.updateSensorImpactThreshold(thresholdMps2)
    }

    fun setShowDemoCorridorHazards(show: Boolean) = viewModelScope.launch {
        container.settingsStore.updateShowDemoCorridorHazards(show)
    }

    fun reinstallBundledMap() {
        container.offlineMapManager.ensureMapReady(forceReinstallBundled = true)
    }

    fun importCustomMap(uri: Uri, onResult: (Result<Long>) -> Unit) {
        container.offlineMapManager.importReplacementMap(uri, onResult)
    }

    fun testVoiceAndVibration() {
        val cfg = settings.value
        container.alertController.triggerAlert(
            distanceMeters = cfg.alertRadiusMeters.toInt(),
            isSimulated = true,
            enableTts = cfg.ttsEnabled,
            enableVibration = cfg.vibrationEnabled
        )
    }
}
