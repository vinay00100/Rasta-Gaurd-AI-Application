package com.rastaguard.ai.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rastaguard.ai.data.model.DemoRouteData
import com.rastaguard.ai.ui.components.CivicCard
import com.rastaguard.ai.ui.components.MetricColumn
import com.rastaguard.ai.ui.components.SectionHeader
import com.rastaguard.ai.ui.components.StatusPill
import com.rastaguard.ai.ui.theme.BorderGreen
import com.rastaguard.ai.ui.theme.BrightGreenAccent
import com.rastaguard.ai.ui.theme.CardSurface
import com.rastaguard.ai.ui.theme.DangerBgDark
import com.rastaguard.ai.ui.theme.DangerRed
import com.rastaguard.ai.ui.theme.GreenLightTint
import com.rastaguard.ai.ui.theme.MainBackground
import com.rastaguard.ai.ui.theme.PrimaryGreen
import com.rastaguard.ai.ui.theme.SuccessBgDark
import com.rastaguard.ai.ui.theme.TextPrimary
import com.rastaguard.ai.ui.theme.TextSecondary
import com.rastaguard.ai.ui.theme.WarningBgDark
import com.rastaguard.ai.ui.theme.WarningYellow
import com.rastaguard.ai.ui.viewmodel.HomeViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    onOpenScanner: () -> Unit,
    onOpenSmartMap: () -> Unit,
    onOpenReports: () -> Unit,
    onOpenRewards: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.onLocationPermissionResult()
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MainBackground),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Monitoring Status & Primary Actions
        item {
            CivicCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val (statusLabel, statusFg, statusBg) = when {
                        state.proximityState.isDemoMode -> Triple(
                            "NH52 Demo Active",
                            WarningYellow,
                            WarningBgDark
                        )
                        state.hasLocationPermission && state.liveLocation != null -> Triple(
                            "Monitoring Active",
                            BrightGreenAccent,
                            SuccessBgDark
                        )
                        state.hasLocationPermission -> Triple(
                            "Acquiring GPS Fix",
                            BrightGreenAccent,
                            GreenLightTint
                        )
                        else -> Triple(
                            "GPS Permission Needed",
                            WarningYellow,
                            WarningBgDark
                        )
                    }

                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(statusBg)
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(statusFg)
                        )
                        Text(
                            text = statusLabel,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = statusFg
                        )
                    }

                    StatusPill(
                        text = "${state.settings.alertRadiusMeters.roundToInt()}m Alert",
                        textColor = BrightGreenAccent,
                        backgroundColor = GreenLightTint
                    )
                }

                Text(
                    text = "Road Infrastructure Monitor",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
                Text(
                    text = "On-device YOLO11n camera AI + automatic accelerometer impact sensing with offline ${state.settings.alertRadiusMeters.roundToInt()}m GPS alerts.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )

                state.liveLocation?.let { loc ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.GpsFixed,
                            contentDescription = null,
                            tint = PrimaryGreen,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "%.5f, %.5f".format(loc.latitude, loc.longitude),
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace),
                            color = TextSecondary
                        )
                    }
                } ?: if (!state.hasLocationPermission) {
                    TextButton(
                        onClick = {
                            locationPermissionLauncher.launch(
                                arrayOf(
                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                    Manifest.permission.ACCESS_COARSE_LOCATION
                                )
                            )
                        },
                        contentPadding = PaddingValues(0.dp)
                    ) {
                        Text("Enable Location Access", color = BrightGreenAccent, fontWeight = FontWeight.SemiBold)
                    }
                } else Unit

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onOpenScanner,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = PrimaryGreen,
                            contentColor = MainBackground
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1.15f)
                            .height(48.dp)
                    ) {
                        Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Start AI Scan", fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onOpenSmartMap,
                        border = BorderStroke(1.dp, BorderGreen),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(0.95f)
                            .height(48.dp)
                    ) {
                        Icon(
                            Icons.Default.Map,
                            contentDescription = null,
                            tint = BrightGreenAccent,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Smart Map", color = BrightGreenAccent, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }

        // 2. Real Citizen Statistics + Separate Demo Note
        item {
            CivicCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Real Citizen Telemetry",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary
                    )
                    if (state.settings.showDemoCorridorHazards) {
                        Text(
                            text = "Demo Map Pins: ${DemoRouteData.preloadedCorridorHazards.size} (Isolated)",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MetricColumn(
                        label = "Total Detected",
                        value = state.totalDetected.toString(),
                        accentColor = BrightGreenAccent,
                        modifier = Modifier.weight(1f)
                    )
                    VerticalDivider(
                        modifier = Modifier.height(38.dp).padding(horizontal = 8.dp),
                        thickness = 1.dp,
                        color = BorderGreen
                    )
                    MetricColumn(
                        label = "Pending",
                        value = state.pendingCount.toString(),
                        accentColor = DangerRed,
                        modifier = Modifier.weight(1f)
                    )
                    VerticalDivider(
                        modifier = Modifier.height(38.dp).padding(horizontal = 8.dp),
                        thickness = 1.dp,
                        color = BorderGreen
                    )
                    MetricColumn(
                        label = "Repaired",
                        value = state.repairedCount.toString(),
                        accentColor = PrimaryGreen,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // 3. Nearby Hazard Status & Citizen Safety Points
        item {
            CivicCard {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenSmartMap() },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(if (state.proximityState.isWithinAlertRadius) DangerBgDark else GreenLightTint),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.WarningAmber,
                            contentDescription = null,
                            tint = if (state.proximityState.isWithinAlertRadius) DangerRed else BrightGreenAccent,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Nearby Hazard Status",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = TextPrimary
                        )
                        Text(
                            text = state.proximityState.statusText,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (state.proximityState.isWithinAlertRadius) DangerRed else TextSecondary,
                            maxLines = 2
                        )
                    }
                    Icon(
                        imageVector = Icons.Default.ChevronRight,
                        contentDescription = null,
                        tint = TextSecondary
                    )
                }

                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 4.dp),
                    thickness = 1.dp,
                    color = BorderGreen
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenRewards() },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(SuccessBgDark),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Shield,
                            contentDescription = null,
                            tint = PrimaryGreen,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Citizen Safety Points",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = TextPrimary
                        )
                        Text(
                            text = "1000 pts = ₹100 Amazon Voucher • Tap to Redeem",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "${state.availableSafetyPoints} pts",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = BrightGreenAccent
                        )
                        StatusPill(
                            text = "Rewards →",
                            textColor = BrightGreenAccent,
                            backgroundColor = GreenLightTint
                        )
                    }
                }
            }
        }

        // 4. Recent Reports List
        item {
            SectionHeader(
                title = "Recent Verified Reports",
                trailing = if (state.recentReports.isNotEmpty()) {
                    {
                        TextButton(onClick = onOpenReports) {
                            Text("View all", color = BrightGreenAccent, fontWeight = FontWeight.SemiBold)
                        }
                    }
                } else null
            )
        }

        if (state.recentReports.isEmpty()) {
            item {
                CivicCard {
                    Text(
                        text = "No verified citizen reports saved yet. Use Start AI Scan to detect potholes or view the 18 preloaded demo markers on Smart Map.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }
        } else {
            item {
                val fmt = SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault())
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = CardSurface,
                    border = BorderStroke(1.dp, BorderGreen),
                    shadowElevation = 2.dp
                ) {
                    Column {
                        state.recentReports.forEachIndexed { idx, report ->
                            val isRepaired = report.status == "REPAIRED"
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onOpenReports() }
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f).padding(end = 12.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = "${report.label} • ${(report.confidence * 100).toInt()}%",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${report.roadName} • ${fmt.format(Date(report.timestampMillis))}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                StatusPill(
                                    text = report.status,
                                    textColor = if (isRepaired) BrightGreenAccent else DangerRed,
                                    backgroundColor = if (isRepaired) SuccessBgDark else DangerBgDark
                                )
                            }
                            if (idx < state.recentReports.lastIndex) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(horizontal = 16.dp),
                                    thickness = 1.dp,
                                    color = BorderGreen
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
