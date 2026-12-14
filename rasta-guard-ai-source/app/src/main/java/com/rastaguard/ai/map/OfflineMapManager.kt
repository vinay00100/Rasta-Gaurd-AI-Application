package com.rastaguard.ai.map

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.mapsforge.core.model.BoundingBox
import org.mapsforge.map.reader.MapFile
import java.io.File
import java.io.FileOutputStream

enum class OfflineMapStatus {
    LOADING,
    READY,
    MISSING,
    ERROR
}

data class OfflineMapInfoState(
    val status: OfflineMapStatus = OfflineMapStatus.LOADING,
    val mapFile: File? = null,
    val version: String = OfflineMapManager.MAP_VERSION,
    val coverage: String = OfflineMapManager.MAP_COVERAGE,
    val attribution: String = OfflineMapManager.OSM_ATTRIBUTION,
    val fileSizeBytes: Long = 0L,
    val boundingBox: BoundingBox? = null,
    val isCustomMap: Boolean = false,
    val errorMessage: String? = null
)

class OfflineMapManager(
    private val context: Context,
    private val scope: CoroutineScope
) {
    companion object {
        const val MAP_ASSET_PATH = "maps/nh52_corridor.map"
        const val MAP_FILE_NAME = "nh52_corridor.map"
        const val MAP_META_FILE = "nh52_corridor.meta"
        const val MAP_VERSION = "OSM-NH52-2026.12-v1"
        const val MAP_COVERAGE = "NH52 Corridor: Ramganj Mandi → Morak → Dara → Ravtha → Kota"
        const val OSM_ATTRIBUTION = "© OpenStreetMap contributors"
    }

    private val mapsDir = File(context.filesDir, "maps")
    private val targetFile = File(mapsDir, MAP_FILE_NAME)
    private val metaFile = File(mapsDir, MAP_META_FILE)

    private val _state = MutableStateFlow(OfflineMapInfoState())
    val state: StateFlow<OfflineMapInfoState> = _state.asStateFlow()

    init {
        ensureMapReady()
    }

    fun ensureMapReady(forceReinstallBundled: Boolean = false) {
        scope.launch(Dispatchers.IO) {
            _state.value = _state.value.copy(
                status = OfflineMapStatus.LOADING,
                errorMessage = null
            )
            try {
                mapsDir.mkdirs()
                val metaLines = if (metaFile.exists()) metaFile.readLines() else emptyList()
                val storedVersion = metaLines.getOrNull(0).orEmpty()
                val isCustom = metaLines.getOrNull(1) == "custom" && !forceReinstallBundled

                val needsBundledCopy = forceReinstallBundled ||
                    (!targetFile.exists() || targetFile.length() == 0L) ||
                    (!isCustom && storedVersion != MAP_VERSION)

                if (needsBundledCopy) {
                    val assetExists = hasBundledAsset()
                    if (!assetExists) {
                        if (!targetFile.exists() || targetFile.length() == 0L) {
                            _state.value = OfflineMapInfoState(
                                status = OfflineMapStatus.MISSING,
                                errorMessage = "Offline NH52 map file not found in app storage or bundled assets."
                            )
                            return@launch
                        }
                    } else {
                        copyAssetStreamToStorage()
                        metaFile.writeText("$MAP_VERSION\nbundled")
                    }
                }

                validateAndPublish(isCustom = isCustom)
            } catch (t: Throwable) {
                _state.value = OfflineMapInfoState(
                    status = OfflineMapStatus.ERROR,
                    errorMessage = "Unable to initialize offline map: ${t.message ?: "Unknown error"}"
                )
            }
        }
    }

    fun importReplacementMap(uri: Uri, onResult: (Result<Long>) -> Unit) {
        scope.launch(Dispatchers.IO) {
            try {
                mapsDir.mkdirs()
                val tempFile = File(mapsDir, "import_temp.map")
                context.contentResolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(tempFile).use { output ->
                        val buf = ByteArray(32 * 1024)
                        var read: Int
                        while (input.read(buf).also { read = it } != -1) {
                            output.write(buf, 0, read)
                        }
                    }
                } ?: throw IllegalStateException("Could not read selected map file")

                // Validate header before replacing active offline map
                val verifiedBounds = readVerifiedBounds(tempFile)
                if (targetFile.exists()) targetFile.delete()
                if (!tempFile.renameTo(targetFile)) {
                    tempFile.copyTo(targetFile, overwrite = true)
                    tempFile.delete()
                }
                metaFile.writeText("CUSTOM-${System.currentTimeMillis()}\ncustom")
                _state.value = OfflineMapInfoState(
                    status = OfflineMapStatus.READY,
                    mapFile = targetFile,
                    version = "Custom User Map",
                    coverage = MAP_COVERAGE,
                    fileSizeBytes = targetFile.length(),
                    boundingBox = verifiedBounds,
                    isCustomMap = true
                )
                onResult(Result.success(targetFile.length()))
            } catch (t: Throwable) {
                runCatching { File(mapsDir, "import_temp.map").delete() }
                onResult(Result.failure(t))
            }
        }
    }

    private fun validateAndPublish(isCustom: Boolean) {
        if (!targetFile.exists() || targetFile.length() == 0L) {
            _state.value = OfflineMapInfoState(
                status = OfflineMapStatus.MISSING,
                errorMessage = "Offline map file missing at ${targetFile.absolutePath}"
            )
            return
        }
        val bounds = readVerifiedBounds(targetFile)
        _state.value = OfflineMapInfoState(
            status = OfflineMapStatus.READY,
            mapFile = targetFile,
            version = if (isCustom) "Custom User Map" else MAP_VERSION,
            coverage = MAP_COVERAGE,
            fileSizeBytes = targetFile.length(),
            boundingBox = bounds,
            isCustomMap = isCustom
        )
    }

    private fun readVerifiedBounds(file: File): BoundingBox {
        val mapFile = MapFile(file)
        return try {
            mapFile.mapFileInfo.boundingBox
        } finally {
            mapFile.close()
        }
    }

    private fun hasBundledAsset(): Boolean {
        return runCatching {
            context.assets.open(MAP_ASSET_PATH).use { true }
        }.getOrDefault(false)
    }

    private fun copyAssetStreamToStorage() {
        val temp = File(mapsDir, "$MAP_FILE_NAME.tmp")
        context.assets.open(MAP_ASSET_PATH).use { input ->
            FileOutputStream(temp).use { output ->
                val buffer = ByteArray(32 * 1024)
                var bytesRead: Int
                while (input.read(buffer).also { bytesRead = it } != -1) {
                    output.write(buffer, 0, bytesRead)
                }
            }
        }
        if (targetFile.exists()) targetFile.delete()
        if (!temp.renameTo(targetFile)) {
            temp.copyTo(targetFile, overwrite = true)
            temp.delete()
        }
    }
}
