package com.rastaguard.ai.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rastaguard.ai.AppContainer
import com.rastaguard.ai.data.local.PotholeReportEntity
import com.rastaguard.ai.data.local.ReportStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class ReportFilter {
    ALL,
    PENDING,
    REPAIRED
}

data class ReportsUiState(
    val filter: ReportFilter = ReportFilter.ALL,
    val searchQuery: String = "",
    val reports: List<PotholeReportEntity> = emptyList(),
    val newlyDetectedIds: Set<Long> = emptySet(),
    val totalCount: Int = 0,
    val pendingCount: Int = 0,
    val repairedCount: Int = 0
)

class ReportsViewModel(private val container: AppContainer) : ViewModel() {

    private val _filter = MutableStateFlow(ReportFilter.ALL)
    private val _searchQuery = MutableStateFlow("")

    val uiState: StateFlow<ReportsUiState> = combine(
        _filter,
        _searchQuery,
        container.repository.allReports,
        container.repository.newlyDetectedIds
    ) { filter, query, all, newIds ->
        val trimmed = query.trim()
        val byStatus = when (filter) {
            ReportFilter.ALL -> all
            ReportFilter.PENDING -> all.filter { it.status == ReportStatus.PENDING.name }
            ReportFilter.REPAIRED -> all.filter { it.status == ReportStatus.REPAIRED.name }
        }
        val filtered = if (trimmed.isEmpty()) {
            byStatus
        } else {
            byStatus.filter { r ->
                r.label.contains(trimmed, ignoreCase = true) ||
                    r.roadName.contains(trimmed, ignoreCase = true) ||
                    r.severity.contains(trimmed, ignoreCase = true) ||
                    r.status.contains(trimmed, ignoreCase = true) ||
                    r.notes.contains(trimmed, ignoreCase = true) ||
                    (r.latitude != null && r.longitude != null &&
                        "%.5f, %.5f".format(r.latitude, r.longitude).contains(trimmed, ignoreCase = true))
            }
        }
        ReportsUiState(
            filter = filter,
            searchQuery = query,
            reports = filtered,
            newlyDetectedIds = newIds,
            totalCount = all.size,
            pendingCount = all.count { it.status == ReportStatus.PENDING.name },
            repairedCount = all.count { it.status == ReportStatus.REPAIRED.name }
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = ReportsUiState()
    )

    fun setFilter(filter: ReportFilter) {
        _filter.value = filter
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun toggleStatus(report: PotholeReportEntity) {
        viewModelScope.launch {
            container.repository.toggleReportStatus(report)
        }
    }

    fun deleteReport(report: PotholeReportEntity) {
        viewModelScope.launch {
            container.repository.deleteReport(report)
        }
    }
}
