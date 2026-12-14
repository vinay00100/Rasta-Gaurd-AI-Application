package com.rastaguard.ai.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rastaguard.ai.AppContainer
import com.rastaguard.ai.data.local.AppSettings
import com.rastaguard.ai.data.local.PotholeReportEntity
import com.rastaguard.ai.data.model.DemoRouteData
import com.rastaguard.ai.data.model.GeoPoint
import com.rastaguard.ai.data.model.HazardProximityState
import com.rastaguard.ai.data.model.PreloadedDemoPothole
import com.rastaguard.ai.location.DemoNavState
import com.rastaguard.ai.map.OfflineMapInfoState
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SmartMapUiState(
    val allReports: List<PotholeReportEntity> = emptyList(),
    val newlyDetectedIds: Set<Long> = emptySet(),
    val totalCount: Int = 0,
    val repairedCount: Int = 0,
    val pendingCount: Int = 0,
    val liveLocation: GeoPoint? = null,
    val hasLocationPermission: Boolean = false,
    val demoNavState: DemoNavState = DemoNavState(),
    val proximityState: HazardProximityState = HazardProximityState(),
    val settings: AppSettings = AppSettings(),
    val offlineMapInfo: OfflineMapInfoState = OfflineMapInfoState(),
    val demoCorridorHazards: List<PreloadedDemoPothole> = DemoRouteData.preloadedCorridorHazards
)

class SmartMapViewModel(private val container: AppContainer) : ViewModel() {

    val uiState: StateFlow<SmartMapUiState> = combine(
        container.repository.allReports,
        container.repository.newlyDetectedIds,
        container.repository.totalCount,
        container.repository.repairedCount,
        container.repository.pendingCount,
        container.hazardMonitor.liveLocation,
        container.hazardMonitor.hasLocationPermission,
        container.demoNavEngine.state,
        container.hazardMonitor.proximityState,
        container.settingsStore.settingsFlow,
        container.offlineMapManager.state
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val reports = values[0] as List<PotholeReportEntity>
        @Suppress("UNCHECKED_CAST")
        val newIds = values[1] as Set<Long>
        SmartMapUiState(
            allReports = reports,
            newlyDetectedIds = newIds,
            totalCount = values[2] as Int,
            repairedCount = values[3] as Int,
            pendingCount = values[4] as Int,
            liveLocation = values[5] as GeoPoint?,
            hasLocationPermission = values[6] as Boolean,
            demoNavState = values[7] as DemoNavState,
            proximityState = values[8] as HazardProximityState,
            settings = values[9] as AppSettings,
            offlineMapInfo = values[10] as OfflineMapInfoState
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = SmartMapUiState()
    )

    fun setDemoModeEnabled(enabled: Boolean) {
        container.proximityEngine.reset()
        container.demoNavEngine.setDemoModeEnabled(enabled)
    }

    fun startOrResumeDemo() {
        container.demoNavEngine.start(uiState.value.settings.demoSpeedMps)
    }

    fun pauseDemo() {
        container.demoNavEngine.pause()
    }

    fun resetDemo() {
        container.proximityEngine.reset()
        container.demoNavEngine.reset()
    }

    fun refreshLocationPermission() {
        container.hazardMonitor.refreshLocationTracking()
    }

    fun retryOfflineMapLoad() {
        container.offlineMapManager.ensureMapReady(forceReinstallBundled = true)
    }

    fun toggleReportStatus(report: PotholeReportEntity) {
        viewModelScope.launch {
            container.repository.toggleReportStatus(report)
        }
    }

    fun toggleDemoCorridorHazards() {
        viewModelScope.launch {
            container.settingsStore.updateShowDemoCorridorHazards(!uiState.value.settings.showDemoCorridorHazards)
        }
    }
}
