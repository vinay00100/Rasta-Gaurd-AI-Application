package com.rastaguard.ai.ui.viewmodel

import android.content.ContentResolver
import android.content.res.AssetManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.camera.core.ImageProxy
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rastaguard.ai.AppContainer
import com.rastaguard.ai.data.local.AppSettings
import com.rastaguard.ai.data.local.DetectionSource
import com.rastaguard.ai.data.local.HazardVerificationState
import com.rastaguard.ai.data.model.DetectionBox
import com.rastaguard.ai.data.model.GeoPoint
import com.rastaguard.ai.data.model.InferenceFrameResult
import com.rastaguard.ai.sensors.SensorMonitorTelemetry
import com.rastaguard.ai.sensors.UnifiedHazardWarning
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean

enum class ScannerMode {
    LIVE_CAMERA,
    GALLERY
}

data class SampleAssetItem(
    val displayName: String,
    val assetFileName: String
)

data class ScannerUiState(
    val mode: ScannerMode = ScannerMode.LIVE_CAMERA,
    val isTorchEnabled: Boolean = false,
    val isLiveScanningActive: Boolean = true,
    val liveResult: InferenceFrameResult = InferenceFrameResult(),
    val galleryBitmap: Bitmap? = null,
    val galleryResult: InferenceFrameResult = InferenceFrameResult(),
    val isAnalyzingGallery: Boolean = false,
    val saveBannerMessage: String? = null,
    val errorMessage: String? = null,
    val currentGps: GeoPoint? = null,
    val sensorTelemetry: SensorMonitorTelemetry = SensorMonitorTelemetry()
)

class ScannerViewModel(private val container: AppContainer) : ViewModel() {

    val sampleAssets = listOf(
        SampleAssetItem("Asphalt Pothole", "sample_pothole_asphalt.jpg"),
        SampleAssetItem("Road Pothole", "sample_pothole_road.jpg"),
        SampleAssetItem("Gravel Patch", "sample_pothole_bengaluru.jpg"),
        SampleAssetItem("Clean Highway", "sample_clean_highway.jpg")
    )

    private val _uiState = MutableStateFlow(ScannerUiState())
    val uiState: StateFlow<ScannerUiState> = _uiState.asStateFlow()

    val settings: StateFlow<AppSettings> = container.settingsStore.settingsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = AppSettings()
    )

    val activeWarning: StateFlow<UnifiedHazardWarning?> = container.unifiedHazardManager.activeWarning

    private val isProcessingFrame = AtomicBoolean(false)

    @Volatile
    private var isScreenVisible = false

    @Volatile
    private var lastAnalyzedFrameBitmap: Bitmap? = null
    private var lastFrameTimestampMs = 0L

    init {
        viewModelScope.launch {
            container.hazardMonitor.liveLocation.collect { point ->
                _uiState.value = _uiState.value.copy(currentGps = point)
            }
        }
        viewModelScope.launch {
            settings.collect { cfg ->
                container.vibrationDetectionManager.updateThreshold(cfg.sensorImpactThresholdMps2)
                refreshSensorMonitoringState()
            }
        }
        viewModelScope.launch {
            container.vibrationDetectionManager.telemetry.collect { telemetry ->
                _uiState.value = _uiState.value.copy(sensorTelemetry = telemetry)
            }
        }
        viewModelScope.launch {
            container.vibrationDetectionManager.impactEvents.collect { impact ->
                val state = _uiState.value
                if (isScreenVisible &&
                    state.mode == ScannerMode.LIVE_CAMERA &&
                    state.isLiveScanningActive &&
                    settings.value.sensorDetectionEnabled
                ) {
                    container.unifiedHazardManager.onSensorImpact(
                        impact = impact,
                        location = state.currentGps
                    )
                }
            }
        }
    }

    fun setScannerScreenVisible(visible: Boolean) {
        isScreenVisible = visible
        refreshSensorMonitoringState()
    }

    fun setMode(mode: ScannerMode) {
        _uiState.value = _uiState.value.copy(mode = mode, errorMessage = null, saveBannerMessage = null)
        refreshSensorMonitoringState()
    }

    fun toggleLiveScanning() {
        val next = !_uiState.value.isLiveScanningActive
        _uiState.value = _uiState.value.copy(isLiveScanningActive = next)
        refreshSensorMonitoringState()
    }

    private fun refreshSensorMonitoringState() {
        val cur = _uiState.value
        val shouldMonitor = isScreenVisible &&
            cur.mode == ScannerMode.LIVE_CAMERA &&
            cur.isLiveScanningActive &&
            settings.value.sensorDetectionEnabled
        if (shouldMonitor) {
            container.vibrationDetectionManager.updateThreshold(settings.value.sensorImpactThresholdMps2)
            container.vibrationDetectionManager.startMonitoring()
        } else {
            container.vibrationDetectionManager.stopMonitoring()
        }
    }

    fun toggleTorch() {
        _uiState.value = _uiState.value.copy(isTorchEnabled = !_uiState.value.isTorchEnabled)
    }

    fun clearBanner() {
        _uiState.value = _uiState.value.copy(saveBannerMessage = null, errorMessage = null)
    }

    fun dismissWarning() {
        container.unifiedHazardManager.dismissWarning()
    }

    fun confirmSensorWarning(warning: UnifiedHazardWarning, roadName: String) {
        viewModelScope.launch {
            val bitmapCopy = lastAnalyzedFrameBitmap?.let { bmp ->
                if (!bmp.isRecycled) bmp.copy(Bitmap.Config.ARGB_8888, false) else null
            }
            val gps = container.hazardMonitor.getCurrentGpsForReport()
            val reportId = container.repository.confirmSensorEventAsReport(
                eventLogId = warning.eventLogId,
                bitmap = bitmapCopy,
                label = "Pothole",
                impactIntensity = warning.impactIntensity ?: 0.7f,
                confidence = warning.confidence ?: (warning.impactIntensity ?: 0.7f),
                latitude = gps?.latitude ?: warning.latitude,
                longitude = gps?.longitude ?: warning.longitude,
                roadName = roadName,
                detectionSource = warning.source
            )
            container.unifiedHazardManager.markActiveWarningConfirmed(reportId)
            _uiState.value = _uiState.value.copy(
                saveBannerMessage = "Confirmed & Saved Report #$reportId (${warning.source.name})"
            )
        }
    }

    fun analyzeCameraFrame(imageProxy: ImageProxy) {
        val cur = _uiState.value
        if (cur.mode != ScannerMode.LIVE_CAMERA || !cur.isLiveScanningActive) {
            imageProxy.close()
            return
        }
        val now = System.currentTimeMillis()
        // Gentle frame pacing (~6-7 FPS max) keeps ordinary Android phones cool & responsive
        if (now - lastFrameTimestampMs < 140L || !isProcessingFrame.compareAndSet(false, true)) {
            imageProxy.close()
            return
        }
        lastFrameTimestampMs = now

        viewModelScope.launch(Dispatchers.Default) {
            try {
                val bitmap = container.detector.imageProxyToUprightBitmap(imageProxy)
                val cfg = settings.value
                val result = container.detector.detectBitmap(
                    bitmap = bitmap,
                    confidenceThreshold = cfg.confidenceThreshold,
                    nightEnhance = cfg.nightModeEnabled,
                    cpuThreads = cfg.cpuThreads,
                    useNnapi = cfg.useNnapi
                )
                val prev = lastAnalyzedFrameBitmap
                lastAnalyzedFrameBitmap = bitmap
                if (prev != null && prev !== bitmap && !prev.isRecycled) {
                    prev.recycle()
                }
                _uiState.value = _uiState.value.copy(
                    liveResult = result,
                    errorMessage = null
                )
                if (result.detections.isNotEmpty() && _uiState.value.isLiveScanningActive) {
                    container.unifiedHazardManager.onAiDetections(
                        detections = result.detections,
                        location = _uiState.value.currentGps
                    )
                }
            } catch (t: Throwable) {
                _uiState.value = _uiState.value.copy(
                    errorMessage = "Inference error: ${t.message ?: "Unknown"}"
                )
            } finally {
                imageProxy.close()
                isProcessingFrame.set(false)
            }
        }
    }

    fun analyzeGalleryUri(contentResolver: ContentResolver, uri: Uri) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(
                mode = ScannerMode.GALLERY,
                isAnalyzingGallery = true,
                errorMessage = null,
                saveBannerMessage = null
            )
            refreshSensorMonitoringState()
            try {
                val bitmap = withContext(Dispatchers.IO) {
                    val decoded = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        val src = ImageDecoder.createSource(contentResolver, uri)
                        ImageDecoder.decodeBitmap(src) { decoder, _, _ ->
                            decoder.isMutableRequired = false
                            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                        }
                    } else {
                        @Suppress("DEPRECATION")
                        MediaStore.Images.Media.getBitmap(contentResolver, uri)
                    }
                    downscaleForMobile(decoded, maxDim = 1280)
                }
                runInferenceOnGalleryBitmap(bitmap)
            } catch (t: Throwable) {
                _uiState.value = _uiState.value.copy(
                    isAnalyzingGallery = false,
                    errorMessage = "Could not load image: ${t.message ?: "Unknown"}"
                )
            }
        }
    }

    fun analyzeSampleAsset(assetManager: AssetManager, fileName: String) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(
                mode = ScannerMode.GALLERY,
                isAnalyzingGallery = true,
                errorMessage = null,
                saveBannerMessage = null
            )
            refreshSensorMonitoringState()
            try {
                val bitmap = withContext(Dispatchers.IO) {
                    assetManager.open("sample_images/$fileName").use { stream ->
                        BitmapFactory.decodeStream(stream)
                    }
                }
                runInferenceOnGalleryBitmap(bitmap)
            } catch (t: Throwable) {
                _uiState.value = _uiState.value.copy(
                    isAnalyzingGallery = false,
                    errorMessage = "Could not load sample: ${t.message ?: "Unknown"}"
                )
            }
        }
    }

    private suspend fun runInferenceOnGalleryBitmap(bitmap: Bitmap) {
        val cfg = settings.value
        val result = withContext(Dispatchers.Default) {
            container.detector.detectBitmap(
                bitmap = bitmap,
                confidenceThreshold = cfg.confidenceThreshold,
                nightEnhance = cfg.nightModeEnabled,
                cpuThreads = cfg.cpuThreads,
                useNnapi = cfg.useNnapi
            )
        }
        _uiState.value = _uiState.value.copy(
            galleryBitmap = bitmap,
            galleryResult = result,
            isAnalyzingGallery = false
        )
    }

    fun saveCurrentDetectionReport(roadName: String) {
        viewModelScope.launch {
            val state = _uiState.value
            val isLive = state.mode == ScannerMode.LIVE_CAMERA
            val detections: List<DetectionBox> = if (isLive) {
                state.liveResult.detections
            } else {
                state.galleryResult.detections
            }

            val topDetection = detections.maxByOrNull { it.confidence }
            if (topDetection == null) {
                _uiState.value = state.copy(
                    errorMessage = "No pothole detected above threshold. Nothing saved."
                )
                return@launch
            }

            val bitmapToSave = if (isLive) {
                lastAnalyzedFrameBitmap?.let { bmp ->
                    if (!bmp.isRecycled) bmp.copy(Bitmap.Config.ARGB_8888, false) else null
                }
            } else {
                state.galleryBitmap
            }

            val activeDual = activeWarning.value?.takeIf {
                isLive && it.source == DetectionSource.BOTH &&
                    (System.currentTimeMillis() - it.timestampMillis) <= 5_000L
            }

            val gps = container.hazardMonitor.getCurrentGpsForReport()
            val id = container.repository.saveDetectionReport(
                bitmap = bitmapToSave,
                topDetection = topDetection,
                latitude = gps?.latitude,
                longitude = gps?.longitude,
                sourceMode = if (isLive) "LIVE_CAMERA" else "GALLERY",
                roadName = roadName,
                detectionSource = activeDual?.source ?: DetectionSource.AI_CAMERA,
                verificationState = HazardVerificationState.AI_CONFIRMED,
                impactIntensity = activeDual?.impactIntensity ?: 0f
            )
            _uiState.value = _uiState.value.copy(
                saveBannerMessage = "Saved Report #$id (${topDetection.label} ${(topDetection.confidence * 100).toInt()}%)"
            )
        }
    }

    override fun onCleared() {
        container.vibrationDetectionManager.stopMonitoring()
        super.onCleared()
    }

    private fun downscaleForMobile(bitmap: Bitmap, maxDim: Int): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        if (w <= maxDim && h <= maxDim) return bitmap
        val scale = minOf(maxDim.toFloat() / w, maxDim.toFloat() / h)
        val nw = (w * scale).toInt().coerceAtLeast(1)
        val nh = (h * scale).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, nw, nh, true)
    }
}
