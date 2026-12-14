package com.rastaguard.ai.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.rastaguard.ai.data.local.PotholeReportEntity
import com.rastaguard.ai.data.local.ReportStatus
import com.rastaguard.ai.data.model.DemoHazard
import com.rastaguard.ai.data.model.DemoHazardStatus
import com.rastaguard.ai.data.model.DemoRouteData
import com.rastaguard.ai.data.model.PreloadedDemoPothole
import com.rastaguard.ai.location.DemoWarningStage
import com.rastaguard.ai.location.GeoUtils
import com.rastaguard.ai.map.MapOverlayFactory
import com.rastaguard.ai.map.OfflineMapManager
import com.rastaguard.ai.map.OfflineMapStatus
import com.rastaguard.ai.map.TappablePinMarker
import com.rastaguard.ai.ui.components.StatusPill
import com.rastaguard.ai.ui.theme.BorderGreen
import com.rastaguard.ai.ui.theme.BoundingBoxYellow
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
import com.rastaguard.ai.ui.theme.VehicleBlue
import com.rastaguard.ai.ui.theme.WarningBgDark
import com.rastaguard.ai.ui.theme.WarningYellow
import com.rastaguard.ai.ui.viewmodel.SmartMapViewModel
import org.mapsforge.core.model.LatLong
import org.mapsforge.map.android.graphics.AndroidGraphicFactory
import org.mapsforge.map.android.util.AndroidUtil
import org.mapsforge.map.android.view.MapView
import org.mapsforge.map.layer.Layer
import org.mapsforge.map.layer.overlay.Circle
import org.mapsforge.map.layer.overlay.FixedPixelCircle
import org.mapsforge.map.layer.overlay.Polyline
import org.mapsforge.map.layer.renderer.TileRendererLayer
import org.mapsforge.map.reader.MapFile
import org.mapsforge.map.rendertheme.internal.MapsforgeThemes
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

private sealed interface SmartMapSelection {
    data class RealReport(val report: PotholeReportEntity) : SmartMapSelection
    data class DemoPothole(val hazard: DemoHazard) : SmartMapSelection
    data class CorridorDemoPothole(val hazard: PreloadedDemoPothole) : SmartMapSelection
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SmartMapScreen(
    viewModel: SmartMapViewModel
) {
    val context = LocalContext.current
    val density = LocalDensity.current.density
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val demo = state.demoNavState
    val mapInfo = state.offlineMapInfo

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.refreshLocationPermission()
    }

    // Center initially on Dara/Morak mid-corridor (zoom 11) if no GPS fix yet so all 18 corridor pins are ready,
    // or live GPS if locked, or NH52 demo vehicle if Demo Mode active
    val corridorCenter = remember { Pair(24.88, 75.95) }
    val activeCenter = if (demo.isActive) {
        demo.currentPosition
    } else {
        state.liveLocation ?: DemoRouteData.nh52RoadWaypoints.first()
    }

    var selectedMarker by remember { mutableStateOf<SmartMapSelection?>(null) }

    val mapView = remember {
        MapView(context).apply {
            isClickable = true
            mapScaleBar.isVisible = true
            setBuiltInZoomControls(false)
            model.displayModel.backgroundColor = 0xFF101914.toInt()
            model.mapViewPosition.zoomLevelMin = 10
            model.mapViewPosition.zoomLevelMax = 20
            model.mapViewPosition.setCenter(
                if (state.liveLocation != null) LatLong(activeCenter.latitude, activeCenter.longitude)
                else LatLong(corridorCenter.first, corridorCenter.second)
            )
            model.mapViewPosition.zoomLevel = if (state.liveLocation != null) 14 else 11
        }
    }

    val dynamicLayers = remember { mutableListOf<Layer>() }
    var activeTileLayer by remember { mutableStateOf<TileRendererLayer?>(null) }

    // Semantic pin bitmaps rendered once per density
    val redPin = remember(density) { MapOverlayFactory.createPinBitmap(density, 0xFFEF4444.toInt()) }
    val greenPin = remember(density) { MapOverlayFactory.createPinBitmap(density, 0xFF22C55E.toInt()) }
    val yellowPin = remember(density) { MapOverlayFactory.createPinBitmap(density, 0xFFFACC15.toInt(), "!") }
    val demoPendingPin = remember(density) { MapOverlayFactory.createDemoCorridorPinBitmap(density, 0xFFEF4444.toInt()) }
    val demoRepairedPin = remember(density) { MapOverlayFactory.createDemoCorridorPinBitmap(density, 0xFF22C55E.toInt()) }

    DisposableEffect(mapView, mapInfo.status, mapInfo.mapFile) {
        val file = mapInfo.mapFile
        if (mapInfo.status == OfflineMapStatus.READY && file != null && file.exists()) {
            val tileCache = AndroidUtil.createTileCache(
                context,
                "nh52_offline_cache",
                mapView.model.displayModel.tileSize,
                1f,
                mapView.model.frameBufferModel.overdrawFactor
            )
            var dataStore: MapFile? = null
            var tileLayer: TileRendererLayer? = null
            runCatching {
                dataStore = MapFile(file)
                tileLayer = TileRendererLayer(
                    tileCache,
                    dataStore,
                    mapView.model.mapViewPosition,
                    false,
                    true,
                    true,
                    AndroidGraphicFactory.INSTANCE
                ).apply {
                    setXmlRenderTheme(MapsforgeThemes.OSMARENDER)
                }
                mapView.layerManager.layers.add(0, tileLayer)
                activeTileLayer = tileLayer
            }
            onDispose {
                tileLayer?.let { mapView.layerManager.layers.remove(it) }
                activeTileLayer = null
                runCatching { dataStore?.close() }
                runCatching { tileCache.destroy() }
            }
        } else {
            onDispose { }
        }
    }

    DisposableEffect(mapView) {
        onDispose {
            dynamicLayers.forEach { mapView.layerManager.layers.remove(it) }
            dynamicLayers.clear()
            runCatching {
                redPin.decrementRefCount()
                greenPin.decrementRefCount()
                yellowPin.decrementRefCount()
                demoPendingPin.decrementRefCount()
                demoRepairedPin.decrementRefCount()
            }
            mapView.destroyAll()
        }
    }

    LaunchedEffect(demo.isActive) {
        if (demo.isActive) {
            mapView.model.mapViewPosition.setZoomLevel(16.toByte())
            mapView.model.mapViewPosition.setCenter(
                LatLong(demo.currentPosition.latitude, demo.currentPosition.longitude)
            )
        } else {
            val livePos = state.liveLocation
            if (livePos != null) {
                mapView.model.mapViewPosition.setZoomLevel(14.toByte())
                mapView.model.mapViewPosition.animateTo(LatLong(livePos.latitude, livePos.longitude))
            } else {
                mapView.model.mapViewPosition.setZoomLevel(11.toByte())
                mapView.model.mapViewPosition.animateTo(LatLong(corridorCenter.first, corridorCenter.second))
            }
        }
    }

    LaunchedEffect(
        activeCenter.latitude,
        activeCenter.longitude,
        demo.isActive,
        demo.isRunning,
        state.settings.autoFollowGps
    ) {
        if (demo.isActive || (state.liveLocation != null && state.settings.autoFollowGps)) {
            mapView.model.mapViewPosition.animateTo(
                LatLong(activeCenter.latitude, activeCenter.longitude)
            )
        }
    }

    // Synchronize Mapsforge vector overlays cleanly while keeping all sources distinct
    LaunchedEffect(
        activeTileLayer,
        state.allReports,
        state.newlyDetectedIds,
        state.liveLocation,
        state.demoCorridorHazards,
        state.settings.showDemoCorridorHazards,
        demo.isActive,
        demo.currentPosition,
        state.settings.alertRadiusMeters
    ) {
        val layerList = mapView.layerManager.layers
        dynamicLayers.forEach { layerList.remove(it) }
        dynamicLayers.clear()

        if (demo.isActive) {
            val simLatLong = LatLong(demo.currentPosition.latitude, demo.currentPosition.longitude)

            // 1. Predefined NH52 Demo Road Route Polyline (exact mapped OSM nodes)
            val routeLine = Polyline(
                MapOverlayFactory.strokePaint(0xFF22C55E.toInt(), 5.5f * density),
                AndroidGraphicFactory.INSTANCE
            ).apply {
                DemoRouteData.nh52RoadWaypoints.forEach { wp ->
                    addPoint(LatLong(wp.latitude, wp.longitude))
                }
            }
            layerList.add(routeLine)
            dynamicLayers.add(routeLine)

            // 2. 75m pre-alert radius ring around simulated vehicle
            val approachRing = Circle(
                simLatLong,
                75f,
                MapOverlayFactory.fillPaint(0x1438BDF8),
                MapOverlayFactory.strokePaint(0x8838BDF8.toInt(), 2f * density)
            )
            layerList.add(approachRing)
            dynamicLayers.add(approachRing)

            // 3. Simulated Vehicle Marker (BLUE)
            val vehicleDot = FixedPixelCircle(
                simLatLong,
                8f,
                MapOverlayFactory.fillPaint(0xFF38BDF8.toInt()),
                MapOverlayFactory.strokePaint(0xFF080D0A.toInt(), 2.5f * density)
            )
            layerList.add(vehicleDot)
            dynamicLayers.add(vehicleDot)

            // 4. Fixed Predefined Demo Pothole (RED)
            val hazard = demo.hazard
            val demoPin = TappablePinMarker(
                latLong = LatLong(hazard.latitude, hazard.longitude),
                pinBitmap = redPin,
                verticalOffsetPx = -(redPin.height / 2)
            ) {
                selectedMarker = SmartMapSelection.DemoPothole(hazard)
            }
            layerList.add(demoPin)
            dynamicLayers.add(demoPin)
        } else {
            // LIVE / CORRIDOR PRESENTATION MODE
            // A) Preloaded Isolated 18 NH52 Demo Corridor Potholes (distinct diamond "D" markers)
            if (state.settings.showDemoCorridorHazards) {
                state.demoCorridorHazards.forEach { demoHazard ->
                    val pinBmp = if (demoHazard.status == DemoHazardStatus.REPAIRED) {
                        demoRepairedPin
                    } else {
                        demoPendingPin
                    }
                    val marker = TappablePinMarker(
                        latLong = LatLong(demoHazard.latitude, demoHazard.longitude),
                        pinBitmap = pinBmp,
                        verticalOffsetPx = 0
                    ) {
                        selectedMarker = SmartMapSelection.CorridorDemoPothole(demoHazard)
                    }
                    layerList.add(marker)
                    dynamicLayers.add(marker)
                }
            }

            // B) Live GPS User Location + Radius Ring
            state.liveLocation?.let { live ->
                val userLatLong = LatLong(live.latitude, live.longitude)
                val alertRing = Circle(
                    userLatLong,
                    state.settings.alertRadiusMeters,
                    MapOverlayFactory.fillPaint(0x1622C55E),
                    MapOverlayFactory.strokePaint(0x9922C55E.toInt(), 2f * density)
                )
                layerList.add(alertRing)
                dynamicLayers.add(alertRing)

                val userDot = FixedPixelCircle(
                    userLatLong,
                    7f,
                    MapOverlayFactory.fillPaint(0xFF38BDF8.toInt()),
                    MapOverlayFactory.strokePaint(0xFF080D0A.toInt(), 2.5f * density)
                )
                layerList.add(userDot)
                dynamicLayers.add(userDot)
            }

            // C) Real Citizen Reports from Room SQLite (standard teardrop pins)
            state.allReports.forEach { report ->
                val lat = report.latitude ?: return@forEach
                val lon = report.longitude ?: return@forEach
                val pinBitmap = when {
                    report.status == ReportStatus.REPAIRED.name -> greenPin
                    state.newlyDetectedIds.contains(report.id) -> yellowPin
                    else -> redPin
                }
                val marker = TappablePinMarker(
                    latLong = LatLong(lat, lon),
                    pinBitmap = pinBitmap,
                    verticalOffsetPx = -(pinBitmap.height / 2)
                ) {
                    selectedMarker = SmartMapSelection.RealReport(report)
                }
                layerList.add(marker)
                dynamicLayers.add(marker)
            }
        }

        mapView.layerManager.redrawLayers()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MainBackground)
    ) {
        // Primary Offline Map Viewport
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            when (mapInfo.status) {
                OfflineMapStatus.READY -> {
                    AndroidView(
                        factory = { mapView },
                        modifier = Modifier.fillMaxSize()
                    )
                    // Gentle dark scrim keeps daytime vector tiles easy on eyes in Black+Green cockpit without hiding roads/pins
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color(0x1A080D0A))
                    )
                }
                OfflineMapStatus.LOADING -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MainBackground),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        CircularProgressIndicator(color = PrimaryGreen)
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = "Preparing Offline NH52 Map...",
                            style = MaterialTheme.typography.titleSmall,
                            color = TextSecondary
                        )
                    }
                }
                OfflineMapStatus.MISSING, OfflineMapStatus.ERROR -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MainBackground)
                            .padding(24.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Default.WarningAmber,
                            contentDescription = null,
                            tint = WarningYellow,
                            modifier = Modifier.size(40.dp)
                        )
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = "Offline Map Unavailable",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = mapInfo.errorMessage ?: "NH52 offline map file could not be loaded.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                        Spacer(Modifier.height(16.dp))
                        Button(
                            onClick = { viewModel.retryOfflineMapLoad() },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = PrimaryGreen,
                                contentColor = MainBackground
                            )
                        ) {
                            Text("Retry Loading Map", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // Top Floating Dark-Green HUD Controls
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = CardSurface.copy(alpha = 0.95f),
                    border = BorderStroke(1.dp, BorderGreen),
                    shadowElevation = 4.dp
                ) {
                    SingleChoiceSegmentedButtonRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(4.dp)
                    ) {
                        SegmentedButton(
                            selected = !demo.isActive,
                            onClick = { viewModel.setDemoModeEnabled(false) },
                            shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                            colors = SegmentedButtonDefaults.colors(
                                activeContainerColor = GreenLightTint,
                                activeContentColor = BrightGreenAccent,
                                inactiveContainerColor = CardSurface,
                                inactiveContentColor = TextSecondary,
                                activeBorderColor = PrimaryGreen,
                                inactiveBorderColor = BorderGreen
                            )
                        ) {
                            Text("Live Map (${state.allReports.size})", maxLines = 1)
                        }
                        SegmentedButton(
                            selected = demo.isActive,
                            onClick = { viewModel.setDemoModeEnabled(true) },
                            shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                            colors = SegmentedButtonDefaults.colors(
                                activeContainerColor = GreenLightTint,
                                activeContentColor = BrightGreenAccent,
                                inactiveContainerColor = CardSurface,
                                inactiveContentColor = TextSecondary,
                                activeBorderColor = PrimaryGreen,
                                inactiveBorderColor = BorderGreen
                            )
                        ) {
                            Text("NH52 Drive Sim", maxLines = 1)
                        }
                    }
                }

                // Quick Demo Pins Toggle & Corridor Fit Chips in Live Map view
                if (!demo.isActive) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilterChip(
                            selected = state.settings.showDemoCorridorHazards,
                            onClick = { viewModel.toggleDemoCorridorHazards() },
                            leadingIcon = {
                                Icon(Icons.Default.Layers, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CardSurface.copy(alpha = 0.95f),
                                selectedLabelColor = BrightGreenAccent,
                                selectedLeadingIconColor = BrightGreenAccent,
                                containerColor = CardSurface.copy(alpha = 0.90f),
                                labelColor = TextSecondary
                            ),
                            label = {
                                Text(
                                    "Demo Pins (${state.demoCorridorHazards.size})",
                                    maxLines = 1
                                )
                            }
                        )
                        if (state.settings.showDemoCorridorHazards) {
                            FilterChip(
                                selected = false,
                                onClick = {
                                    mapView.model.mapViewPosition.setZoomLevel(11.toByte())
                                    mapView.model.mapViewPosition.animateTo(
                                        LatLong(corridorCenter.first, corridorCenter.second)
                                    )
                                },
                                leadingIcon = {
                                    Icon(Icons.Default.Explore, contentDescription = null, modifier = Modifier.size(16.dp))
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = CardSurface.copy(alpha = 0.94f),
                                    labelColor = TextPrimary,
                                    iconColor = PrimaryGreen
                                ),
                                label = { Text("Fit NH52 Corridor", maxLines = 1) }
                            )
                        }
                    }
                }

                // Dark-Green NH52 Demo Vehicle Control Card
                if (demo.isActive) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = CardSurface.copy(alpha = 0.95f),
                        border = BorderStroke(1.dp, BorderGreen),
                        shadowElevation = 4.dp
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.DirectionsCar,
                                        contentDescription = null,
                                        tint = VehicleBlue,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    StatusPill(
                                        text = "NH52 DEMO MODE",
                                        textColor = WarningYellow,
                                        backgroundColor = WarningBgDark
                                    )
                                }
                                val vehicleStatus = when {
                                    demo.isRunning -> "Travelling • ${demo.simulatedSpeedMps.roundToInt()} m/s"
                                    demo.isCompleted -> "Route Completed"
                                    demo.hasStarted -> "Paused • ${demo.simulatedSpeedMps.roundToInt()} m/s"
                                    else -> "Ready • ${demo.simulatedSpeedMps.roundToInt()} m/s"
                                }
                                Text(
                                    text = vehicleStatus,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Vehicle: %.5f, %.5f".format(
                                        demo.currentPosition.latitude,
                                        demo.currentPosition.longitude
                                    ),
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                    color = VehicleBlue
                                )
                                Text(
                                    text = "Hazard: ${demo.distanceToHazardMeters.roundToInt()} m",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (demo.warningStage != DemoWarningStage.NONE) DangerRed else TextPrimary
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                val primaryLabel = when {
                                    demo.isRunning -> "Pause"
                                    demo.hasStarted && !demo.isCompleted -> "Resume"
                                    else -> "Start"
                                }
                                Button(
                                    onClick = {
                                        if (demo.isRunning) viewModel.pauseDemo() else viewModel.startOrResumeDemo()
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (demo.isRunning) WarningYellow else PrimaryGreen,
                                        contentColor = MainBackground
                                    ),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.weight(1.4f)
                                ) {
                                    Icon(
                                        imageVector = if (demo.isRunning) Icons.Default.Pause else Icons.Default.PlayArrow,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(primaryLabel, fontWeight = FontWeight.Bold, maxLines = 1)
                                }

                                OutlinedButton(
                                    onClick = { viewModel.resetDemo() },
                                    border = BorderStroke(1.dp, BorderGreen),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        Icons.Default.Refresh,
                                        contentDescription = null,
                                        tint = BrightGreenAccent,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text("Reset", color = BrightGreenAccent, maxLines = 1)
                                }
                            }
                        }
                    }

                    // Dynamic Progressive Warning Panel (<= 75m)
                    AnimatedVisibility(visible = demo.warningStage != DemoWarningStage.NONE) {
                        val isCritical = demo.warningStage == DemoWarningStage.CRITICAL_20M ||
                            demo.warningStage == DemoWarningStage.IMMINENT_10M
                        val panelBg = if (isCritical) DangerBgDark else WarningBgDark
                        val panelFg = if (isCritical) DangerRed else WarningYellow
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = panelBg,
                            border = BorderStroke(1.2.dp, panelFg),
                            shadowElevation = 4.dp
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Warning,
                                    contentDescription = "Progressive Warning",
                                    tint = panelFg,
                                    modifier = Modifier.size(26.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = demo.warningHeadline,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = panelFg
                                    )
                                    Text(
                                        text = demo.warningSubheadline,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Medium,
                                        color = TextPrimary
                                    )
                                }
                                StatusPill(
                                    text = demo.warningActionPrompt,
                                    textColor = MainBackground,
                                    backgroundColor = panelFg
                                )
                            }
                        }
                    }
                }
            }

            // Dark-Green Floating Zoom Controls & Primary Green Recenter Button
            Column(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 12.dp, bottom = 44.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = CardSurface,
                    border = BorderStroke(1.dp, BorderGreen),
                    shadowElevation = 4.dp
                ) {
                    IconButton(
                        onClick = {
                            val currentZoom = mapView.model.mapViewPosition.zoomLevel.toInt()
                            if (currentZoom < 20) mapView.model.mapViewPosition.zoomIn()
                        }
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Zoom in", tint = TextPrimary)
                    }
                }
                Surface(
                    shape = CircleShape,
                    color = CardSurface,
                    border = BorderStroke(1.dp, BorderGreen),
                    shadowElevation = 4.dp
                ) {
                    IconButton(
                        onClick = {
                            val currentZoom = mapView.model.mapViewPosition.zoomLevel.toInt()
                            if (currentZoom > 10) mapView.model.mapViewPosition.zoomOut()
                        }
                    ) {
                        Icon(Icons.Default.Remove, contentDescription = "Zoom out", tint = TextPrimary)
                    }
                }
                Surface(
                    shape = CircleShape,
                    color = PrimaryGreen,
                    shadowElevation = 4.dp
                ) {
                    IconButton(
                        onClick = {
                            val target = if (demo.isActive) {
                                demo.currentPosition
                            } else {
                                state.liveLocation ?: DemoRouteData.nh52RoadWaypoints.first()
                            }
                            mapView.model.mapViewPosition.animateTo(LatLong(target.latitude, target.longitude))
                            if (!demo.isActive && !state.hasLocationPermission) {
                                locationPermissionLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.ACCESS_FINE_LOCATION,
                                        Manifest.permission.ACCESS_COARSE_LOCATION
                                    )
                                )
                            }
                        }
                    ) {
                        Icon(Icons.Default.MyLocation, contentDescription = "Recenter GPS", tint = MainBackground)
                    }
                }
            }

            // OpenStreetMap ODbL Attribution Pill
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 12.dp, bottom = 8.dp),
                shape = RoundedCornerShape(6.dp),
                color = CardSurface.copy(alpha = 0.92f),
                border = BorderStroke(1.dp, BorderGreen),
                shadowElevation = 2.dp
            ) {
                Text(
                    text = OfflineMapManager.OSM_ATTRIBUTION,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }

        // Compact Dark-Green Bottom Information Sheet
        Surface(
            color = SecondaryBackground,
            shadowElevation = 4.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                HorizontalDivider(thickness = 1.dp, color = BorderGreen)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                        Text(
                            text = if (demo.isActive) {
                                "${demo.hazard.id} • ${demo.hazard.roadName}"
                            } else {
                                state.proximityState.nearestHazard?.label ?: "Offline NH52 Corridor Map"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (demo.isActive) {
                                if (demo.warningStage != DemoWarningStage.NONE) {
                                    demo.warningHeadline
                                } else {
                                    "Approaching along mapped NH52 carriageway"
                                }
                            } else if (state.settings.showDemoCorridorHazards) {
                                "${state.proximityState.statusText} • ${state.demoCorridorHazards.size} demo pins active"
                            } else {
                                state.proximityState.statusText
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (state.proximityState.isWithinAlertRadius) DangerRed else TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    state.proximityState.distanceMeters?.let { dist ->
                        Text(
                            text = "${dist.roundToInt()} m",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (dist <= 50f) DangerRed else BrightGreenAccent
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LegendDot("Pending", DangerRed)
                    LegendDot("Repaired", PrimaryGreen)
                    LegendDot("New", BoundingBoxYellow)
                    LegendDot("Vehicle", VehicleBlue)
                    LegendDot("Demo (D)", TextSecondary)
                }
            }
        }
    }

    // Dark-Green Marker Details ModalBottomSheet
    selectedMarker?.let { selection ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val dateFmt = remember { SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault()) }
        ModalBottomSheet(
            onDismissRequest = { selectedMarker = null },
            sheetState = sheetState,
            containerColor = CardSurface
        ) {
            when (selection) {
                is SmartMapSelection.RealReport -> {
                    val report = state.allReports.firstOrNull { it.id == selection.report.id } ?: selection.report
                    val isRepaired = report.status == ReportStatus.REPAIRED.name
                    val isNew = !isRepaired && state.newlyDetectedIds.contains(report.id)
                    val distMeters = if (report.latitude != null && report.longitude != null && state.liveLocation != null) {
                        GeoUtils.haversineDistanceMeters(
                            state.liveLocation!!.latitude,
                            state.liveLocation!!.longitude,
                            report.latitude,
                            report.longitude
                        ).roundToInt()
                    } else null

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${report.label} • #${report.id}",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary
                            )
                            val (pillText, fg, bg) = when {
                                isRepaired -> Triple("REPAIRED", BrightGreenAccent, SuccessBgDark)
                                isNew -> Triple("NEWLY DETECTED", WarningYellow, WarningBgDark)
                                else -> Triple("PENDING", DangerRed, DangerBgDark)
                            }
                            StatusPill(pillText, fg, bg)
                        }

                        val imgFile = report.imagePath?.let { File(it) }?.takeIf { it.exists() }
                        if (imgFile != null) {
                            AsyncImage(
                                model = imgFile,
                                contentDescription = "Hazard Image",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(180.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(SecondaryBackground)
                            )
                        }

                        MapDetailLine("Road / Stretch", report.roadName)
                        MapDetailLine(
                            "GPS Coordinates",
                            if (report.latitude != null && report.longitude != null) {
                                "%.6f, %.6f".format(report.latitude, report.longitude)
                            } else {
                                "Unavailable"
                            }
                        )
                        MapDetailLine("AI Confidence", "${(report.confidence * 100).toInt()}% (${report.severity})")
                        MapDetailLine("Captured", dateFmt.format(Date(report.timestampMillis)))
                        MapDetailLine("Source", "${report.detectionSource} (${report.verificationState})")
                        if (distMeters != null) {
                            MapDetailLine("Distance from You", "$distMeters m")
                        }

                        Button(
                            onClick = { viewModel.toggleReportStatus(report) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = PrimaryGreen,
                                contentColor = MainBackground
                            ),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (isRepaired) "Mark as Pending" else "Mark as Repaired",
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(Modifier.height(14.dp))
                    }
                }

                is SmartMapSelection.DemoPothole -> {
                    val hazard = selection.hazard
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = hazard.id,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary
                            )
                            StatusPill("DEMO DATA", WarningYellow, WarningBgDark)
                        }
                        Text(
                            text = "NH52 Drive Simulation Hazard (${hazard.type.name})",
                            style = MaterialTheme.typography.bodyMedium,
                            color = BrightGreenAccent
                        )
                        MapDetailLine("Road", hazard.roadName)
                        MapDetailLine("Status", hazard.status.name)
                        MapDetailLine("Severity", hazard.severity.name)
                        MapDetailLine("Fixed GPS", "%.6f, %.6f".format(hazard.latitude, hazard.longitude))
                        MapDetailLine("Distance Ahead", "${demo.distanceToHazardMeters.roundToInt()} m")
                        Text(
                            text = "Simulated demonstration hazard isolated from live GPS, citizen safety points, and Room database.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                        Spacer(Modifier.height(14.dp))
                    }
                }

                is SmartMapSelection.CorridorDemoPothole -> {
                    val hazard = selection.hazard
                    val isRepaired = hazard.status == DemoHazardStatus.REPAIRED
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = hazard.id,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                StatusPill(hazard.source, WarningYellow, WarningBgDark)
                                StatusPill(
                                    text = hazard.status.name,
                                    textColor = if (isRepaired) BrightGreenAccent else DangerRed,
                                    backgroundColor = if (isRepaired) SuccessBgDark else DangerBgDark
                                )
                            }
                        }

                        Text(
                            text = hazard.description,
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextPrimary
                        )
                        HorizontalDivider(thickness = 1.dp, color = BorderGreen)
                        MapDetailLine("Hazard Type", hazard.hazardType)
                        MapDetailLine("Locality / Area", hazard.locality)
                        MapDetailLine("Road", hazard.roadName)
                        MapDetailLine("Severity", hazard.severity.name)
                        MapDetailLine("Coordinates", "%.6f, %.6f".format(hazard.latitude, hazard.longitude))
                        MapDetailLine("Recorded", dateFmt.format(Date(hazard.timestampMillis)))
                        Text(
                            text = "Presentation DEMO DATA marker — excluded from Real Report counts, Citizen Safety Points, and PWD submissions.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                        Spacer(Modifier.height(14.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun LegendDot(label: String, color: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary,
            maxLines = 1
        )
    }
}

@Composable
private fun MapDetailLine(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = label, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
            color = TextPrimary
        )
    }
}
