package com.rastaguard.ai.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rastaguard.ai.AppContainer
import com.rastaguard.ai.data.local.AppSettings
import com.rastaguard.ai.data.local.PotholeReportEntity
import com.rastaguard.ai.data.model.GeoPoint
import com.rastaguard.ai.data.model.HazardProximityState
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class HomeUiState(
    val totalDetected: Int = 0,
    val repairedCount: Int = 0,
    val pendingCount: Int = 0,
    val availableSafetyPoints: Int = 0,
    val totalEarnedPoints: Int = 0,
    val totalRedeemedPoints: Int = 0,
    val recentReports: List<PotholeReportEntity> = emptyList(),
    val proximityState: HazardProximityState = HazardProximityState(),
    val liveLocation: GeoPoint? = null,
    val hasLocationPermission: Boolean = false,
    val settings: AppSettings = AppSettings()
)

class HomeViewModel(private val container: AppContainer) : ViewModel() {

    val uiState: StateFlow<HomeUiState> = combine(
        container.repository.totalCount,
        container.repository.repairedCount,
        container.repository.pendingCount,
        container.repository.allReports,
        container.hazardMonitor.proximityState,
        container.hazardMonitor.liveLocation,
        container.hazardMonitor.hasLocationPermission,
        container.settingsStore.settingsFlow,
        container.rewardsRepository.availablePoints,
        container.rewardsRepository.totalEarnedPoints,
        container.rewardsRepository.totalRedeemedPoints
    ) { values ->
        val total = values[0] as Int
        val repaired = values[1] as Int
        val pending = values[2] as Int
        @Suppress("UNCHECKED_CAST")
        val reports = values[3] as List<PotholeReportEntity>
        val proximity = values[4] as HazardProximityState
        val loc = values[5] as GeoPoint?
        val hasPerm = values[6] as Boolean
        val settings = values[7] as AppSettings
        val availPts = values[8] as Int
        val earnedPts = values[9] as Int
        val redeemedPts = values[10] as Int

        HomeUiState(
            totalDetected = total,
            repairedCount = repaired,
            pendingCount = pending,
            availableSafetyPoints = availPts,
            totalEarnedPoints = earnedPts,
            totalRedeemedPoints = redeemedPts,
            recentReports = reports.take(3),
            proximityState = proximity,
            liveLocation = loc,
            hasLocationPermission = hasPerm,
            settings = settings
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = HomeUiState()
    )

    fun toggleNightMode() {
        viewModelScope.launch {
            container.settingsStore.updateNightModeEnabled(!uiState.value.settings.nightModeEnabled)
        }
    }

    fun onLocationPermissionResult() {
        container.hazardMonitor.refreshLocationTracking()
    }
}
