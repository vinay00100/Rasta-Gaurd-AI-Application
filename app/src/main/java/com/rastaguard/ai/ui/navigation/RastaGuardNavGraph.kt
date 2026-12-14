package com.rastaguard.ai.ui.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.rastaguard.ai.AppContainer
import com.rastaguard.ai.ui.components.ProximityAlertBanner
import com.rastaguard.ai.ui.screens.HomeScreen
import com.rastaguard.ai.ui.screens.PwdPortalScreen
import com.rastaguard.ai.ui.screens.ReportsScreen
import com.rastaguard.ai.ui.screens.RewardsScreen
import com.rastaguard.ai.ui.screens.ScannerScreen
import com.rastaguard.ai.ui.screens.SettingsScreen
import com.rastaguard.ai.ui.screens.SmartMapScreen
import com.rastaguard.ai.ui.theme.BorderGreen
import com.rastaguard.ai.ui.theme.BrightGreenAccent
import com.rastaguard.ai.ui.theme.GreenLightTint
import com.rastaguard.ai.ui.theme.MainBackground
import com.rastaguard.ai.ui.theme.PrimaryGreen
import com.rastaguard.ai.ui.theme.SecondaryBackground
import com.rastaguard.ai.ui.theme.TextPrimary
import com.rastaguard.ai.ui.theme.TextSecondary
import com.rastaguard.ai.ui.viewmodel.HomeViewModel
import com.rastaguard.ai.ui.viewmodel.PwdPortalViewModel
import com.rastaguard.ai.ui.viewmodel.ReportsViewModel
import com.rastaguard.ai.ui.viewmodel.RewardsViewModel
import com.rastaguard.ai.ui.viewmodel.ScannerViewModel
import com.rastaguard.ai.ui.viewmodel.SettingsViewModel
import com.rastaguard.ai.ui.viewmodel.SmartMapViewModel
import com.rastaguard.ai.ui.viewmodel.appViewModelFactory

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RastaGuardScaffold(container: AppContainer) {
    val navController = rememberNavController()
    val factory = appViewModelFactory(container)
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: NavRoute.Home.route
    val proximityState by container.hazardMonitor.proximityState.collectAsStateWithLifecycle()

    fun navigateTo(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    Scaffold(
        topBar = {
            Column {
                TopAppBar(
                    navigationIcon = {
                        if (currentRoute == NavRoute.Settings.route || currentRoute == NavRoute.Rewards.route) {
                            IconButton(onClick = { navController.popBackStack() }) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Back",
                                    tint = TextPrimary
                                )
                            }
                        }
                    },
                    title = {
                        if (currentRoute == NavRoute.Settings.route) {
                            Column {
                                Text(
                                    text = "Settings",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = TextPrimary
                                )
                                Text(
                                    text = "Detection, Offline Map & Alert Preferences",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary
                                )
                            }
                        } else if (currentRoute == NavRoute.Rewards.route) {
                            Column {
                                Text(
                                    text = "Citizen Rewards",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = TextPrimary
                                )
                                Text(
                                    text = "Redeem Safety Points • 1000 pts = ₹100",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = BrightGreenAccent
                                )
                            }
                        } else {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(RoundedCornerShape(9.dp))
                                        .background(GreenLightTint),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Shield,
                                        contentDescription = "Rasta Guard Logo",
                                        tint = PrimaryGreen,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Column {
                                    Text(
                                        text = "RASTA GUARD AI",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = TextPrimary
                                    )
                                    Text(
                                        text = "Suraksha Kavach",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = BrightGreenAccent
                                    )
                                }
                            }
                        }
                    },
                    actions = {
                        if (currentRoute != NavRoute.Rewards.route) {
                            IconButton(onClick = { navigateTo(NavRoute.Rewards.route) }) {
                                Icon(
                                    imageVector = Icons.Default.CardGiftcard,
                                    contentDescription = "Rewards",
                                    tint = BrightGreenAccent
                                )
                            }
                        }
                        if (currentRoute != NavRoute.Settings.route) {
                            IconButton(onClick = { navigateTo(NavRoute.Settings.route) }) {
                                Icon(
                                    imageVector = Icons.Default.Settings,
                                    contentDescription = "Settings",
                                    tint = TextPrimary
                                )
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = SecondaryBackground,
                        titleContentColor = TextPrimary
                    )
                )
                HorizontalDivider(thickness = 1.dp, color = BorderGreen)
            }
        },
        bottomBar = {
            Column {
                HorizontalDivider(thickness = 1.dp, color = BorderGreen)
                NavigationBar(
                    containerColor = SecondaryBackground,
                    tonalElevation = 0.dp
                ) {
                    NavRoute.bottomBarItems.forEach { item ->
                        NavigationBarItem(
                            selected = currentRoute == item.route,
                            onClick = { navigateTo(item.route) },
                            icon = { Icon(item.icon, contentDescription = item.label) },
                            label = { Text(item.label, maxLines = 1, softWrap = false) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = BrightGreenAccent,
                                selectedTextColor = BrightGreenAccent,
                                indicatorColor = GreenLightTint,
                                unselectedIconColor = TextSecondary,
                                unselectedTextColor = TextSecondary
                            )
                        )
                    }
                }
            }
        },
        containerColor = MainBackground
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MainBackground)
                .padding(innerPadding)
        ) {
            // SmartMapScreen in Demo mode renders its own multi-stage progressive warning panel
            val showGlobalBanner = !(currentRoute == NavRoute.SmartMap.route && proximityState.isDemoMode)
            if (showGlobalBanner) {
                ProximityAlertBanner(
                    proximityState = proximityState,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                )
            }

            NavHost(
                navController = navController,
                startDestination = NavRoute.Home.route,
                modifier = Modifier.weight(1f)
            ) {
                composable(NavRoute.Home.route) {
                    val vm: HomeViewModel = viewModel(factory = factory)
                    HomeScreen(
                        viewModel = vm,
                        onOpenScanner = { navigateTo(NavRoute.Scanner.route) },
                        onOpenSmartMap = { navigateTo(NavRoute.SmartMap.route) },
                        onOpenReports = { navigateTo(NavRoute.Reports.route) },
                        onOpenRewards = { navigateTo(NavRoute.Rewards.route) }
                    )
                }
                composable(NavRoute.Scanner.route) {
                    val vm: ScannerViewModel = viewModel(factory = factory)
                    ScannerScreen(viewModel = vm)
                }
                composable(NavRoute.SmartMap.route) {
                    val vm: SmartMapViewModel = viewModel(factory = factory)
                    SmartMapScreen(viewModel = vm)
                }
                composable(NavRoute.Reports.route) {
                    val vm: ReportsViewModel = viewModel(factory = factory)
                    ReportsScreen(
                        viewModel = vm,
                        onOpenScanner = { navigateTo(NavRoute.Scanner.route) },
                        onOpenPwdPortal = { navigateTo(NavRoute.PwdPortal.route) },
                        onOpenRewards = { navigateTo(NavRoute.Rewards.route) }
                    )
                }
                composable(NavRoute.PwdPortal.route) {
                    val vm: PwdPortalViewModel = viewModel(factory = factory)
                    PwdPortalScreen(viewModel = vm)
                }
                composable(NavRoute.Rewards.route) {
                    val vm: RewardsViewModel = viewModel(factory = factory)
                    RewardsScreen(
                        viewModel = vm,
                        onBackToDashboard = { navigateTo(NavRoute.Home.route) },
                        onViewMyReports = { navigateTo(NavRoute.Reports.route) }
                    )
                }
                composable(NavRoute.Settings.route) {
                    val vm: SettingsViewModel = viewModel(factory = factory)
                    SettingsScreen(viewModel = vm)
                }
            }
        }
    }
}
