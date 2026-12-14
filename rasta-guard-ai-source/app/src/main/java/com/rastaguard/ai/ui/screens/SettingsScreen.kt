package com.rastaguard.ai.ui.screens

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rastaguard.ai.BuildConfig
import com.rastaguard.ai.data.model.DemoRouteData
import com.rastaguard.ai.map.OfflineMapStatus
import com.rastaguard.ai.ui.components.CivicCard
import com.rastaguard.ai.ui.components.StatusPill
import com.rastaguard.ai.ui.theme.BorderGreen
import com.rastaguard.ai.ui.theme.BrightGreenAccent
import com.rastaguard.ai.ui.theme.CardSurface
import com.rastaguard.ai.ui.theme.DangerBgDark
import com.rastaguard.ai.ui.theme.DangerRed
import com.rastaguard.ai.ui.theme.ElevatedSurface
import com.rastaguard.ai.ui.theme.GreenLightTint
import com.rastaguard.ai.ui.theme.MainBackground
import com.rastaguard.ai.ui.theme.PrimaryGreen
import com.rastaguard.ai.ui.theme.SecondaryBackground
import com.rastaguard.ai.ui.theme.SuccessBgDark
import com.rastaguard.ai.ui.theme.TextPrimary
import com.rastaguard.ai.ui.theme.TextSecondary
import com.rastaguard.ai.ui.theme.WarningBgDark
import com.rastaguard.ai.ui.theme.WarningYellow
import com.rastaguard.ai.ui.viewmodel.SettingsViewModel
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel
) {
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val mapInfo by viewModel.offlineMapInfo.collectAsStateWithLifecycle()
    var portalUrlInput by remember(settings.pwdPortalUrl) { mutableStateOf(settings.pwdPortalUrl) }

    val customMapPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importCustomMap(uri) { result ->
                android.os.Handler(android.os.Looper.getMainLooper()).post {
                    result.onSuccess { bytes ->
                        Toast.makeText(
                            context,
                            "Imported offline map (%.2f MB)".format(bytes / (1024f * 1024f)),
                            Toast.LENGTH_SHORT
                        ).show()
                    }.onFailure { err ->
                        Toast.makeText(
                            context,
                            "Invalid Mapsforge .map file: ${err.message}",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }
            }
        }
    }

    LaunchedEffect(settings.pwdPortalUrl) {
        portalUrlInput = settings.pwdPortalUrl
    }

    val sliderColors = SliderDefaults.colors(
        thumbColor = PrimaryGreen,
        activeTrackColor = PrimaryGreen,
        inactiveTrackColor = ElevatedSurface
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MainBackground)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. AI & Sensor Detection Settings
        SettingsGroupHeader("AI & Sensor Detection Settings")
        CivicCard {
            Text(
                text = "AI Confidence Threshold: ${(settings.confidenceThreshold * 100).roundToInt()}%",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = BrightGreenAccent
            )
            Slider(
                value = settings.confidenceThreshold,
                onValueChange = { viewModel.setConfidenceThreshold(it) },
                valueRange = 0.15f..0.85f,
                colors = sliderColors
            )
            Text(
                text = "Lower values detect subtle distress; higher values reduce false positives.",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )

            HorizontalDivider(thickness = 1.dp, color = BorderGreen)

            SettingSwitchRow(
                title = "Accelerometer Pothole Detection",
                subtitle = "Automatically runs during Live AI Scan to detect sudden vertical road impacts",
                checked = settings.sensorDetectionEnabled,
                onCheckedChange = { viewModel.setSensorDetectionEnabled(it) }
            )

            if (settings.sensorDetectionEnabled) {
                Text(
                    text = "Sensor Impact Threshold: %.1f m/s²".format(settings.sensorImpactThresholdMps2),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = BrightGreenAccent
                )
                Slider(
                    value = settings.sensorImpactThresholdMps2,
                    onValueChange = { viewModel.setSensorImpactThreshold(it) },
                    valueRange = 8.5f..20.0f,
                    colors = sliderColors
                )
                Text(
                    text = "Lower threshold increases impact sensitivity; higher ignores bumpy gravel roads.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }

            HorizontalDivider(thickness = 1.dp, color = BorderGreen)

            Text(
                text = "LiteRT CPU Threads (${settings.cpuThreads})",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = BrightGreenAccent
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(1, 2, 3, 4).forEach { t ->
                    FilterChip(
                        selected = settings.cpuThreads == t,
                        onClick = { viewModel.setCpuThreads(t) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = GreenLightTint,
                            selectedLabelColor = BrightGreenAccent,
                            containerColor = SecondaryBackground,
                            labelColor = TextSecondary
                        ),
                        label = { Text("$t") }
                    )
                }
            }

            HorizontalDivider(thickness = 1.dp, color = BorderGreen)

            SettingSwitchRow(
                title = "NNAPI Hardware Delegate",
                subtitle = "Use device NPU/DSP when supported; falls back safely to CPU",
                checked = settings.useNnapi,
                onCheckedChange = { viewModel.setUseNnapi(it) }
            )
        }

        // 2. Camera Settings
        SettingsGroupHeader("Camera Settings")
        CivicCard {
            SettingSwitchRow(
                title = "Camera Low-Light Gain",
                subtitle = "Apply pre-inference brightness & contrast boost on dark roads",
                checked = settings.nightModeEnabled,
                onCheckedChange = { viewModel.setNightModeEnabled(it) }
            )
        }

        // 3. Hazard Alert Settings
        SettingsGroupHeader("Hazard Alert Settings")
        CivicCard {
            Text(
                text = "Live Alert Radius: ${settings.alertRadiusMeters.roundToInt()} meters",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = BrightGreenAccent
            )
            Slider(
                value = settings.alertRadiusMeters,
                onValueChange = { viewModel.setAlertRadiusMeters(it) },
                valueRange = 20f..150f,
                colors = sliderColors
            )

            HorizontalDivider(thickness = 1.dp, color = BorderGreen)

            SettingSwitchRow(
                title = "Voice Alert (Android TTS)",
                subtitle = "Spoken caution when approaching within ${settings.alertRadiusMeters.roundToInt()}m",
                checked = settings.ttsEnabled,
                onCheckedChange = { viewModel.setTtsEnabled(it) }
            )

            HorizontalDivider(thickness = 1.dp, color = BorderGreen)

            SettingSwitchRow(
                title = "Haptic Vibration Alert",
                subtitle = "Tactile alert pattern for noisy cabins and two-wheelers",
                checked = settings.vibrationEnabled,
                onCheckedChange = { viewModel.setVibrationEnabled(it) }
            )

            HorizontalDivider(thickness = 1.dp, color = BorderGreen)

            Text(
                text = "NH52 Demo Speed: ${settings.demoSpeedMps.roundToInt()} m/s (~${(settings.demoSpeedMps * 3.6f).roundToInt()} km/h)",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = BrightGreenAccent
            )
            Slider(
                value = settings.demoSpeedMps,
                onValueChange = { viewModel.setDemoSpeedMps(it) },
                valueRange = 5f..30f,
                colors = sliderColors
            )

            Button(
                onClick = { viewModel.testVoiceAndVibration() },
                colors = ButtonDefaults.buttonColors(
                    containerColor = PrimaryGreen,
                    contentColor = MainBackground
                ),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.NotificationsActive, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Test Voice & Vibration Alert", fontWeight = FontWeight.Bold)
            }
        }

        // 4. Map Settings
        SettingsGroupHeader("Map & Presentation Settings")
        CivicCard {
            SettingSwitchRow(
                title = "Auto-Follow Active Location",
                subtitle = "Keep Smart Map centered on live GPS or NH52 simulated vehicle",
                checked = settings.autoFollowGps,
                onCheckedChange = { viewModel.setAutoFollowGps(it) }
            )
            HorizontalDivider(thickness = 1.dp, color = BorderGreen)
            SettingSwitchRow(
                title = "Show Preloaded NH52 Demo Potholes (${DemoRouteData.preloadedCorridorHazards.size})",
                subtitle = "Display isolated presentation markers along Ramganj Mandi → Kota",
                checked = settings.showDemoCorridorHazards,
                onCheckedChange = { viewModel.setShowDemoCorridorHazards(it) }
            )
        }

        // 5. Offline Map Information
        SettingsGroupHeader("Offline Map Information")
        CivicCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "NH52 Regional Vector Map",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = TextPrimary
                )
                val (fg, bg) = when (mapInfo.status) {
                    OfflineMapStatus.READY -> BrightGreenAccent to SuccessBgDark
                    OfflineMapStatus.LOADING -> WarningYellow to WarningBgDark
                    OfflineMapStatus.MISSING, OfflineMapStatus.ERROR -> DangerRed to DangerBgDark
                }
                StatusPill(text = mapInfo.status.name, textColor = fg, backgroundColor = bg)
            }

            InfoPair("Coverage", mapInfo.coverage)
            InfoPair("Map Version", mapInfo.version)
            InfoPair(
                "File Size",
                if (mapInfo.fileSizeBytes > 0L) {
                    "%.2f MB (%d KB)".format(
                        mapInfo.fileSizeBytes / (1024f * 1024f),
                        mapInfo.fileSizeBytes / 1024L
                    )
                } else {
                    "Not installed"
                }
            )
            mapInfo.boundingBox?.let { b ->
                InfoPair(
                    "Bounds",
                    "%.2f°N–%.2f°N, %.2f°E–%.2f°E".format(
                        b.minLatitude, b.maxLatitude, b.minLongitude, b.maxLongitude
                    ),
                    monospace = true
                )
            }
            mapInfo.mapFile?.let { f ->
                InfoPair("Storage", f.absolutePath, monospace = true)
            }
            InfoPair("Attribution", "${mapInfo.attribution} (ODbL)")

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { viewModel.reinstallBundledMap() },
                    border = BorderStroke(1.dp, BorderGreen),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null, tint = BrightGreenAccent)
                    Spacer(Modifier.width(6.dp))
                    Text("Verify NH52 Map", color = BrightGreenAccent, maxLines = 1)
                }
                OutlinedButton(
                    onClick = { customMapPicker.launch(arrayOf("*/*")) },
                    border = BorderStroke(1.dp, BorderGreen),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.FolderOpen, contentDescription = null, tint = BrightGreenAccent)
                    Spacer(Modifier.width(6.dp))
                    Text("Replace .map", color = BrightGreenAccent, maxLines = 1)
                }
            }
        }

        // 6. PWD Configuration
        SettingsGroupHeader("PWD Configuration")
        CivicCard {
            OutlinedTextField(
                value = portalUrlInput,
                onValueChange = { portalUrlInput = it },
                label = { Text("Official Portal URL") },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = PrimaryGreen,
                    unfocusedBorderColor = BorderGreen,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary,
                    focusedContainerColor = SecondaryBackground,
                    unfocusedContainerColor = SecondaryBackground
                ),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedButton(
                onClick = {
                    viewModel.setPwdPortalUrl(portalUrlInput)
                    Toast.makeText(context, "PWD Portal URL saved", Toast.LENGTH_SHORT).show()
                },
                border = BorderStroke(1.dp, BorderGreen),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Save Portal URL", color = BrightGreenAccent)
            }
        }

        // 7. Appearance
        SettingsGroupHeader("Appearance")
        CivicCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(
                        text = "Black & Green Automotive UI",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = TextPrimary
                    )
                    Text(
                        text = "High-contrast dark road safety instrumentation theme",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
                StatusPill(text = "DEFAULT", textColor = BrightGreenAccent, backgroundColor = GreenLightTint)
            }
        }

        // 8. About Application
        SettingsGroupHeader("About Application")
        CivicCard {
            InfoPair("Application", "RASTA GUARD AI – Suraksha Kavach")
            InfoPair("Version", "${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})")
            InfoPair("AI & Sensor Fusion", "LiteRT YOLO11n + Accelerometer/Gyro Impact Detection")
            InfoPair("Offline Map", "Mapsforge 0.25.0 Vector Renderer (No Google Maps API)")
            InfoPair("Warning Engine", "Haversine geodesic distance with 75m/50m/20m/10m thresholds")
            InfoPair("Map Attribution", "© OpenStreetMap contributors (ODbL)")
        }
    }
}

@Composable
private fun SettingsGroupHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
        color = BrightGreenAccent,
        modifier = Modifier.padding(start = 4.dp)
    )
}

@Composable
private fun InfoPair(label: String, value: String, monospace: Boolean = false) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary
        )
        Text(
            text = value,
            style = if (monospace) {
                MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace)
            } else {
                MaterialTheme.typography.bodySmall
            },
            color = TextPrimary
        )
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(text = title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, color = TextPrimary)
            Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = MainBackground,
                checkedTrackColor = PrimaryGreen,
                uncheckedThumbColor = TextSecondary,
                uncheckedTrackColor = ElevatedSurface,
                uncheckedBorderColor = BorderGreen
            )
        )
    }
}
