package com.rastaguard.ai.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ListAlt
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Settings
import androidx.compose.ui.graphics.vector.ImageVector

sealed class NavRoute(
    val route: String,
    val label: String,
    val icon: ImageVector
) {
    data object Home : NavRoute("home", "Home", Icons.Default.Home)
    data object Scanner : NavRoute("scanner", "Scanner", Icons.Default.CameraAlt)
    data object SmartMap : NavRoute("map", "Map", Icons.Default.Map)
    data object Reports : NavRoute("reports", "Reports", Icons.AutoMirrored.Filled.ListAlt)
    data object PwdPortal : NavRoute("pwd", "PWD", Icons.Default.AccountBalance)
    data object Rewards : NavRoute("rewards", "Rewards", Icons.Default.CardGiftcard)
    data object Settings : NavRoute("settings", "Settings", Icons.Default.Settings)

    companion object {
        val bottomBarItems: List<NavRoute>
            get() = listOf(Home, Scanner, SmartMap, Reports, PwdPortal)
    }
}
