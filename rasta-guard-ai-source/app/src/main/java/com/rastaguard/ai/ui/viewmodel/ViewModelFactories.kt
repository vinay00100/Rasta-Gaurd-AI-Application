package com.rastaguard.ai.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.rastaguard.ai.AppContainer

fun appViewModelFactory(container: AppContainer): ViewModelProvider.Factory {
    return object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return when {
                modelClass.isAssignableFrom(HomeViewModel::class.java) -> HomeViewModel(container) as T
                modelClass.isAssignableFrom(ScannerViewModel::class.java) -> ScannerViewModel(container) as T
                modelClass.isAssignableFrom(SmartMapViewModel::class.java) -> SmartMapViewModel(container) as T
                modelClass.isAssignableFrom(ReportsViewModel::class.java) -> ReportsViewModel(container) as T
                modelClass.isAssignableFrom(PwdPortalViewModel::class.java) -> PwdPortalViewModel(container) as T
                modelClass.isAssignableFrom(SettingsViewModel::class.java) -> SettingsViewModel(container) as T
                modelClass.isAssignableFrom(RewardsViewModel::class.java) -> RewardsViewModel(container) as T
                else -> throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
            }
        }
    }
}
