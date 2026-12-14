package com.rastaguard.ai.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rastaguard.ai.AppContainer
import com.rastaguard.ai.data.local.AppSettings
import com.rastaguard.ai.data.local.PotholeReportEntity
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class PwdPortalUiState(
    val configuredUrl: String = AppSettings.DEFAULT_PWD_PORTAL_URL,
    val pendingReports: List<PotholeReportEntity> = emptyList(),
    val latestReport: PotholeReportEntity? = null
)

class PwdPortalViewModel(private val container: AppContainer) : ViewModel() {

    val uiState: StateFlow<PwdPortalUiState> = combine(
        container.settingsStore.settingsFlow,
        container.repository.allReports
    ) { settings, reports ->
        val pending = reports.filter { it.status == "PENDING" }
        PwdPortalUiState(
            configuredUrl = settings.pwdPortalUrl,
            pendingReports = pending,
            latestReport = pending.firstOrNull() ?: reports.firstOrNull()
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = PwdPortalUiState()
    )

    fun updatePortalUrl(url: String) {
        viewModelScope.launch {
            container.settingsStore.updatePwdPortalUrl(url)
        }
    }

    fun resetPortalUrl() {
        viewModelScope.launch {
            container.settingsStore.updatePwdPortalUrl(AppSettings.DEFAULT_PWD_PORTAL_URL)
        }
    }

    fun formatProofSummary(report: PotholeReportEntity): String {
        val gps = if (report.latitude != null && report.longitude != null) {
            "%.6f, %.6f".format(report.latitude, report.longitude)
        } else {
            "GPS Unavailable"
        }
        return buildString {
            appendLine("RASTA GUARD AI — Pothole Hazard Report")
            appendLine("Hazard: ${report.label} (${(report.confidence * 100).toInt()}% AI confidence)")
            appendLine("Severity: ${report.severity}")
            appendLine("Location: ${report.roadName}")
            appendLine("GPS: $gps")
            appendLine("Source: ${report.sourceMode}")
            appendLine("Status: ${report.status}")
        }.trim()
    }
}
