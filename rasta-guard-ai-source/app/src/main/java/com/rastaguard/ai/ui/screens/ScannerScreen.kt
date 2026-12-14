package com.rastaguard.ai.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.util.Size
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rastaguard.ai.data.model.DetectionBox
import com.rastaguard.ai.sensors.SensorMonitorTelemetry
import com.rastaguard.ai.sensors.UnifiedHazardWarning
import com.rastaguard.ai.ui.components.BoundingBoxOverlay
import com.rastaguard.ai.ui.components.PotholeWarningComponent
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
import com.rastaguard.ai.ui.theme.ScannerViewportBg
import com.rastaguard.ai.ui.theme.SecondaryBackground
import com.rastaguard.ai.ui.theme.SuccessBgDark
import com.rastaguard.ai.ui.theme.TextPrimary
import com.rastaguard.ai.ui.theme.TextSecondary
import com.rastaguard.ai.ui.theme.WarningYellow
import com.rastaguard.ai.ui.viewmodel.SampleAssetItem
import com.rastaguard.ai.ui.viewmodel.ScannerMode
import com.rastaguard.ai.ui.viewmodel.ScannerUiState
import com.rastaguard.ai.ui.viewmodel.ScannerViewModel
import java.util.concurrent.Executors

@Composable
fun ScannerScreen(
    viewModel: ScannerViewModel
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val activeWarning by viewModel.activeWarning.collectAsStateWithLifecycle()

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var selectedSampleName by remember { mutableStateOf<String?>(null) }
    var roadNameInput by remember { mutableStateOf("") }

    DisposableEffect(lifecycleOwner, context) {
        viewModel.setScannerScreenVisible(true)
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    hasCameraPermission = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.CAMERA
                    ) == PackageManager.PERMISSION_GRANTED
                    viewModel.setScannerScreenVisible(true)
                }
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> {
                    viewModel.setScannerScreenVisible(false)
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            viewModel.setScannerScreenVisible(false)
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
    }

    val galleryPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            selectedSampleName = null
            viewModel.analyzeGalleryUri(context.contentResolver, uri)
        }
    }

    val activeDetections = if (uiState.mode == ScannerMode.LIVE_CAMERA) {
        uiState.liveResult.detections
    } else {
        uiState.galleryResult.detections
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MainBackground)
    ) {
        // Mode Switcher
        SingleChoiceSegmentedButtonRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 8.dp)
        ) {
            SegmentedButton(
                selected = uiState.mode == ScannerMode.LIVE_CAMERA,
                onClick = { viewModel.setMode(ScannerMode.LIVE_CAMERA) },
                shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                colors = SegmentedButtonDefaults.colors(
                    activeContainerColor = GreenLightTint,
                    activeContentColor = BrightGreenAccent,
                    inactiveContainerColor = CardSurface,
                    inactiveContentColor = TextSecondary,
                    activeBorderColor = PrimaryGreen,
                    inactiveBorderColor = BorderGreen
                ),
                icon = { Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp)) }
            ) {
                Text("Live Camera", maxLines = 1)
            }
            SegmentedButton(
                selected = uiState.mode == ScannerMode.GALLERY,
                onClick = { viewModel.setMode(ScannerMode.GALLERY) },
                shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                colors = SegmentedButtonDefaults.colors(
                    activeContainerColor = GreenLightTint,
                    activeContentColor = BrightGreenAccent,
                    inactiveContainerColor = CardSurface,
                    inactiveContentColor = TextSecondary,
                    activeBorderColor = PrimaryGreen,
                    inactiveBorderColor = BorderGreen
                ),
                icon = { Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp)) }
            ) {
                Text("Gallery / Samples", maxLines = 1)
            }
        }

        // Primary Focus Viewport
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 14.dp)
                .clip(RoundedCornerShape(14.dp))
                .border(1.dp, BorderGreen, RoundedCornerShape(14.dp))
                .background(if (uiState.mode == ScannerMode.LIVE_CAMERA) ScannerViewportBg else SecondaryBackground)
        ) {
            if (uiState.mode == ScannerMode.LIVE_CAMERA) {
                LiveCameraViewport(
                    hasCameraPermission = hasCameraPermission,
                    onRequestPermission = { cameraPermissionLauncher.launch(Manifest.permission.CAMERA) },
                    isTorchEnabled = uiState.isTorchEnabled,
                    onToggleTorch = { viewModel.toggleTorch() },
                    isLiveScanningActive = uiState.isLiveScanningActive,
                    onToggleScanning = { viewModel.toggleLiveScanning() },
                    nightMode = settings.nightModeEnabled,
                    confidenceThreshold = settings.confidenceThreshold,
                    detections = uiState.liveResult.detections,
                    sourceWidth = uiState.liveResult.sourceWidth,
                    sourceHeight = uiState.liveResult.sourceHeight,
                    inferenceTimeMs = uiState.liveResult.inferenceTimeMs,
                    sensorTelemetry = uiState.sensorTelemetry,
                    sensorFeatureEnabled = settings.sensorDetectionEnabled,
                    activeWarning = activeWarning,
                    onConfirmSensorWarning = { w -> viewModel.confirmSensorWarning(w, roadNameInput) },
                    onDismissWarning = { viewModel.dismissWarning() },
                    onAnalyzeFrame = { proxy -> viewModel.analyzeCameraFrame(proxy) },
                    lifecycleOwner = lifecycleOwner
                )
            } else {
                GalleryViewport(
                    uiState = uiState,
                    confidenceThreshold = settings.confidenceThreshold,
                    onPickFromGallery = { galleryPickerLauncher.launch("image/*") }
                )
            }
        }

        // Sample Images & Gallery Strip
        if (uiState.mode == ScannerMode.GALLERY) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { galleryPickerLauncher.launch("image/*") },
                    border = BorderStroke(1.dp, BorderGreen),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Default.PhotoLibrary, contentDescription = null, tint = BrightGreenAccent, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Pick Photo", color = BrightGreenAccent, maxLines = 1)
                }
                LazyRow(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(viewModel.sampleAssets) { item: SampleAssetItem ->
                        FilterChip(
                            selected = selectedSampleName == item.assetFileName,
                            onClick = {
                                selectedSampleName = item.assetFileName
                                viewModel.analyzeSampleAsset(context.assets, item.assetFileName)
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = GreenLightTint,
                                selectedLabelColor = BrightGreenAccent,
                                containerColor = CardSurface,
                                labelColor = TextSecondary
                            ),
                            label = { Text(item.displayName, maxLines = 1) }
                        )
                    }
                }
            }
        } else {
            Spacer(Modifier.height(8.dp))
        }

        // Dark Automotive Control & Save Report Tray
        Surface(
            color = SecondaryBackground,
            shadowElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HorizontalDivider(thickness = 1.dp, color = BorderGreen)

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
                            imageVector = Icons.Default.GpsFixed,
                            contentDescription = null,
                            tint = if (uiState.currentGps != null) PrimaryGreen else TextSecondary,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = uiState.currentGps?.let {
                                "GPS: %.5f, %.5f".format(it.latitude, it.longitude)
                            } ?: "GPS: Waiting for location lock",
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace),
                            color = if (uiState.currentGps != null) BrightGreenAccent else TextSecondary
                        )
                    }
                    activeDetections.maxByOrNull { it.confidence }?.let { top ->
                        Text(
                            text = "${top.label} ${(top.confidence * 100).toInt()}%",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = WarningYellow
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = roadNameInput,
                        onValueChange = { roadNameInput = it },
                        placeholder = { Text("Road / Stretch (optional)", color = TextSecondary, maxLines = 1) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = PrimaryGreen,
                            unfocusedBorderColor = BorderGreen,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                            focusedContainerColor = CardSurface,
                            unfocusedContainerColor = CardSurface
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = { viewModel.saveCurrentDetectionReport(roadNameInput) },
                        enabled = activeDetections.isNotEmpty(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = PrimaryGreen,
                            contentColor = MainBackground,
                            disabledContainerColor = ElevatedSurface,
                            disabledContentColor = TextSecondary
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.height(52.dp)
                    ) {
                        Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (activeDetections.isNotEmpty()) {
                                "Save (${activeDetections.size})"
                            } else {
                                "Save"
                            },
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                }

                uiState.saveBannerMessage?.let { msg ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(SuccessBgDark)
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = BrightGreenAccent
                        )
                    }
                }
                uiState.errorMessage?.let { err ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(DangerBgDark)
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = err,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = DangerRed
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveCameraViewport(
    hasCameraPermission: Boolean,
    onRequestPermission: () -> Unit,
    isTorchEnabled: Boolean,
    onToggleTorch: () -> Unit,
    isLiveScanningActive: Boolean,
    onToggleScanning: () -> Unit,
    nightMode: Boolean,
    confidenceThreshold: Float,
    detections: List<DetectionBox>,
    sourceWidth: Int,
    sourceHeight: Int,
    inferenceTimeMs: Long,
    sensorTelemetry: SensorMonitorTelemetry,
    sensorFeatureEnabled: Boolean,
    activeWarning: UnifiedHazardWarning?,
    onConfirmSensorWarning: (UnifiedHazardWarning) -> Unit,
    onDismissWarning: () -> Unit,
    onAnalyzeFrame: (androidx.camera.core.ImageProxy) -> Unit,
    lifecycleOwner: androidx.lifecycle.LifecycleOwner
) {
    val context = LocalContext.current

    if (!hasCameraPermission) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(CardSurface)
                .padding(28.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(GreenLightTint),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.CameraAlt,
                    contentDescription = null,
                    tint = PrimaryGreen,
                    modifier = Modifier.size(30.dp)
                )
            }
            Spacer(Modifier.height(16.dp))
            Text(
                text = "Camera Access Required",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = TextPrimary
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Allow camera access for real-time YOLO11n + sensor pothole detection, or switch to Gallery / Samples above.",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(20.dp))
            Button(
                onClick = onRequestPermission,
                colors = ButtonDefaults.buttonColors(
                    containerColor = PrimaryGreen,
                    contentColor = MainBackground
                ),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text("Grant Camera Permission", fontWeight = FontWeight.Bold)
            }
        }
        return
    }

    val previewView = remember {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
    }
    val cameraExecutor = remember { Executors.newSingleThreadExecutor() }
    var boundCamera by remember { mutableStateOf<Camera?>(null) }
    var hasFlashUnit by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onDispose { cameraExecutor.shutdown() }
    }

    LaunchedEffect(isTorchEnabled, boundCamera, hasFlashUnit) {
        if (hasFlashUnit) {
            boundCamera?.cameraControl?.enableTorch(isTorchEnabled)
        }
    }

    DisposableEffect(lifecycleOwner) {
        val providerFuture = ProcessCameraProvider.getInstance(context)
        var provider: ProcessCameraProvider? = null
        val listener = Runnable {
            runCatching {
                provider = providerFuture.get()
                val preview = Preview.Builder().build().also {
                    it.surfaceProvider = previewView.surfaceProvider
                }
                @Suppress("DEPRECATION")
                val analysis = ImageAnalysis.Builder()
                    .setTargetResolution(Size(640, 480))
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()
                    .also { imageAnalysis ->
                        imageAnalysis.setAnalyzer(cameraExecutor) { proxy ->
                            onAnalyzeFrame(proxy)
                        }
                    }

                provider?.unbindAll()
                val cam = provider?.bindToLifecycle(
                    lifecycleOwner,
                    CameraSelector.DEFAULT_BACK_CAMERA,
                    preview,
                    analysis
                )
                boundCamera = cam
                hasFlashUnit = cam?.cameraInfo?.hasFlashUnit() == true
            }
        }
        providerFuture.addListener(listener, ContextCompat.getMainExecutor(context))
        onDispose {
            boundCamera = null
            provider?.unbindAll()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AndroidView(
            factory = { previewView },
            modifier = Modifier.fillMaxSize()
        )

        BoundingBoxOverlay(
            detections = detections,
            sourceWidth = sourceWidth,
            sourceHeight = sourceHeight,
            centerCrop = true,
            modifier = Modifier.fillMaxSize()
        )

        // Top Dark-Green Telemetry Pill + Integrated Sensor Indicator
        Column(
            modifier = Modifier
                .align(Alignment.TopStart)
                .fillMaxWidth()
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = CardSurface.copy(alpha = 0.90f),
                border = BorderStroke(1.dp, BorderGreen),
                shadowElevation = 2.dp
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isLiveScanningActive) {
                            "YOLO11n • ${inferenceTimeMs}ms • ${detections.size} hit(s) ≥${(confidenceThreshold * 100).toInt()}%"
                        } else {
                            "SCANNER PAUSED"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = when {
                            !isLiveScanningActive -> TextSecondary
                            detections.isNotEmpty() -> DangerRed
                            else -> BrightGreenAccent
                        }
                    )
                    if (nightMode) {
                        Text(
                            text = "GAIN+",
                            style = MaterialTheme.typography.labelSmall,
                            color = WarningYellow,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            if (sensorFeatureEnabled) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = CardSurface.copy(alpha = 0.88f),
                    border = BorderStroke(
                        1.dp,
                        if (sensorTelemetry.isMonitoring) PrimaryGreen.copy(alpha = 0.65f) else BorderGreen
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Sensors,
                            contentDescription = null,
                            tint = if (sensorTelemetry.isMonitoring) PrimaryGreen else TextSecondary,
                            modifier = Modifier.size(14.dp)
                        )
                        val sensorLabel = when {
                            !sensorTelemetry.hasAccelerometer -> "Accelerometer Unavailable"
                            !sensorTelemetry.isMonitoring -> "Vibration Sensor Paused"
                            sensorTelemetry.isPhoneHandlingSuppressed -> "Sensor: Active (Motion Filter)"
                            else -> "Sensor: Active • %.1f m/s²".format(sensorTelemetry.currentDynamicAccelMps2)
                        }
                        Text(
                            text = sensorLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (sensorTelemetry.isMonitoring) BrightGreenAccent else TextSecondary
                        )
                    }
                }
            }
        }

        // Unified Pothole Warning Overlay (Shared by AI Camera + Accelerometer Sensor + Both)
        PotholeWarningComponent(
            warning = activeWarning,
            onConfirmSensorHazard = onConfirmSensorWarning,
            onDismiss = onDismissWarning,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(start = 10.dp, end = 10.dp, bottom = 64.dp)
        )

        // Dark Camera Control Pills
        Row(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (hasFlashUnit) {
                IconButton(
                    onClick = onToggleTorch,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .border(1.dp, BorderGreen, CircleShape)
                        .background(CardSurface.copy(alpha = 0.92f))
                ) {
                    Icon(
                        imageVector = if (isTorchEnabled) Icons.Default.FlashOn else Icons.Default.FlashOff,
                        contentDescription = "Flashlight",
                        tint = if (isTorchEnabled) WarningYellow else TextPrimary
                    )
                }
            }
            IconButton(
                onClick = onToggleScanning,
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .border(1.dp, PrimaryGreen.copy(alpha = 0.7f), CircleShape)
                    .background(CardSurface.copy(alpha = 0.92f))
            ) {
                Icon(
                    imageVector = if (isLiveScanningActive) Icons.Default.Pause else Icons.Default.PlayArrow,
                    contentDescription = if (isLiveScanningActive) "Pause Scan" else "Resume Scan",
                    tint = BrightGreenAccent
                )
            }
        }
    }
}

@Composable
private fun GalleryViewport(
    uiState: ScannerUiState,
    confidenceThreshold: Float,
    onPickFromGallery: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(SecondaryBackground),
        contentAlignment = Alignment.Center
    ) {
        val bmp = uiState.galleryBitmap
        if (bmp != null) {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = "Analyzed Road Image",
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
            )
            BoundingBoxOverlay(
                detections = uiState.galleryResult.detections,
                sourceWidth = bmp.width,
                sourceHeight = bmp.height,
                centerCrop = false,
                modifier = Modifier.fillMaxSize()
            )
            Surface(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(10.dp),
                shape = RoundedCornerShape(8.dp),
                color = CardSurface.copy(alpha = 0.92f),
                border = BorderStroke(1.dp, BorderGreen),
                shadowElevation = 2.dp
            ) {
                Text(
                    text = "YOLO11n • ${uiState.galleryResult.inferenceTimeMs}ms • ${uiState.galleryResult.detections.size} hit(s) ≥${(confidenceThreshold * 100).toInt()}%",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (uiState.galleryResult.detections.isNotEmpty()) DangerRed else BrightGreenAccent,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        } else {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(GreenLightTint),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.PhotoLibrary,
                        contentDescription = null,
                        tint = PrimaryGreen,
                        modifier = Modifier.size(28.dp)
                    )
                }
                Text(
                    text = "Select a Road Photo",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = TextPrimary
                )
                Text(
                    text = "Pick an image from your device or choose a bundled road sample below to run YOLO11n inference.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    textAlign = TextAlign.Center
                )
                Button(
                    onClick = onPickFromGallery,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PrimaryGreen,
                        contentColor = MainBackground
                    ),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("Pick Photo", fontWeight = FontWeight.Bold)
                }
            }
        }

        if (uiState.isAnalyzingGallery) {
            CircularProgressIndicator(color = BoundingBoxYellow)
        }
    }
}
