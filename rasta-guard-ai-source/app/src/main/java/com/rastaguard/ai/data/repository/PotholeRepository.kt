package com.rastaguard.ai.data.repository

import android.content.Context
import android.graphics.Bitmap
import com.rastaguard.ai.data.local.DetectionSource
import com.rastaguard.ai.data.local.HazardEventLogDao
import com.rastaguard.ai.data.local.HazardEventLogEntity
import com.rastaguard.ai.data.local.HazardSeverity
import com.rastaguard.ai.data.local.HazardVerificationState
import com.rastaguard.ai.data.local.PotholeReportDao
import com.rastaguard.ai.data.local.PotholeReportEntity
import com.rastaguard.ai.data.local.ReportStatus
import com.rastaguard.ai.data.local.RewardsDao
import com.rastaguard.ai.data.model.DetectionBox
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

class PotholeRepository(
    private val context: Context,
    private val dao: PotholeReportDao,
    private val eventLogDao: HazardEventLogDao,
    private val rewardsDao: RewardsDao
) {
    private val _newlyDetectedIds = MutableStateFlow<Set<Long>>(emptySet())
    val newlyDetectedIds: StateFlow<Set<Long>> = _newlyDetectedIds.asStateFlow()

    val allReports: Flow<List<PotholeReportEntity>> = dao.observeAll()
    val pendingGeotaggedReports: Flow<List<PotholeReportEntity>> = dao.observePendingGeotagged()
    val totalCount: Flow<Int> = dao.observeTotalCount()
    val pendingCount: Flow<Int> = dao.observePendingCount()
    val repairedCount: Flow<Int> = dao.observeRepairedCount()
    val recentDetectionEvents: Flow<List<HazardEventLogEntity>> = eventLogDao.observeRecentEvents()

    suspend fun saveDetectionReport(
        bitmap: Bitmap?,
        topDetection: DetectionBox,
        latitude: Double?,
        longitude: Double?,
        sourceMode: String,
        roadName: String,
        notes: String = "",
        detectionSource: DetectionSource = DetectionSource.AI_CAMERA,
        verificationState: HazardVerificationState = HazardVerificationState.AI_CONFIRMED,
        impactIntensity: Float = 0f
    ): Long = withContext(Dispatchers.IO) {
        val savedPath = bitmap?.let { saveBitmapToCaptures(it) }
        val entity = PotholeReportEntity(
            latitude = latitude,
            longitude = longitude,
            confidence = topDetection.confidence,
            label = topDetection.label,
            severity = topDetection.severity.name,
            imagePath = savedPath,
            sourceMode = sourceMode,
            roadName = roadName.ifBlank {
                if (latitude != null && longitude != null) {
                    "GPS %.4f, %.4f".format(latitude, longitude)
                } else {
                    "Location Unavailable"
                }
            },
            status = ReportStatus.PENDING.name,
            timestampMillis = System.currentTimeMillis(),
            notes = notes,
            detectionSource = detectionSource.name,
            verificationState = verificationState.name,
            impactIntensity = impactIntensity
        )
        val insertedId = dao.insert(entity)
        if (verificationState == HazardVerificationState.AI_CONFIRMED ||
            verificationState == HazardVerificationState.USER_CONFIRMED
        ) {
            rewardsDao.creditCitizenReportPointAtomic(insertedId, entity.roadName)
        }
        _newlyDetectedIds.value = _newlyDetectedIds.value + insertedId
        insertedId
    }

    suspend fun logDetectionEvent(
        timestampMillis: Long,
        detectionSource: DetectionSource,
        verificationState: HazardVerificationState,
        label: String,
        confidence: Float,
        impactIntensity: Float,
        latitude: Double?,
        longitude: Double?
    ): Long = withContext(Dispatchers.IO) {
        eventLogDao.insert(
            HazardEventLogEntity(
                timestampMillis = timestampMillis,
                detectionSource = detectionSource.name,
                verificationState = verificationState.name,
                label = label,
                confidence = confidence,
                impactIntensity = impactIntensity,
                latitude = latitude,
                longitude = longitude
            )
        )
    }

    suspend fun confirmSensorEventAsReport(
        eventLogId: Long?,
        bitmap: Bitmap?,
        label: String,
        impactIntensity: Float,
        confidence: Float,
        latitude: Double?,
        longitude: Double?,
        roadName: String,
        detectionSource: DetectionSource
    ): Long = withContext(Dispatchers.IO) {
        val severity = when {
            impactIntensity >= 0.72f -> HazardSeverity.HIGH
            impactIntensity >= 0.42f -> HazardSeverity.MEDIUM
            else -> HazardSeverity.LOW
        }
        val box = DetectionBox(
            left = 0f,
            top = 0f,
            right = 0f,
            bottom = 0f,
            confidence = maxOf(confidence, impactIntensity).coerceIn(0f, 1f),
            classId = 0,
            label = label,
            severity = severity
        )
        val reportId = saveDetectionReport(
            bitmap = bitmap,
            topDetection = box,
            latitude = latitude,
            longitude = longitude,
            sourceMode = "SENSOR_CONFIRMED",
            roadName = roadName,
            notes = "User-confirmed after ${detectionSource.name} detection (impact ${(impactIntensity * 100).toInt()}%)",
            detectionSource = detectionSource,
            verificationState = HazardVerificationState.USER_CONFIRMED,
            impactIntensity = impactIntensity
        )
        if (eventLogId != null && eventLogId > 0L) {
            eventLogDao.markPromoted(
                id = eventLogId,
                verificationState = HazardVerificationState.USER_CONFIRMED.name,
                reportId = reportId
            )
        }
        reportId
    }

    suspend fun toggleReportStatus(report: PotholeReportEntity) {
        val next = if (report.status == ReportStatus.PENDING.name) {
            ReportStatus.REPAIRED.name
        } else {
            ReportStatus.PENDING.name
        }
        _newlyDetectedIds.value = _newlyDetectedIds.value - report.id
        dao.updateStatus(report.id, next)
    }

    suspend fun deleteReport(report: PotholeReportEntity) = withContext(Dispatchers.IO) {
        report.imagePath?.let { path ->
            runCatching { File(path).delete() }
        }
        _newlyDetectedIds.value = _newlyDetectedIds.value - report.id
        dao.deleteById(report.id)
    }

    private fun saveBitmapToCaptures(bitmap: Bitmap): String {
        val capturesDir = File(context.filesDir, "captures").apply { mkdirs() }
        val file = File(capturesDir, "pothole_${System.currentTimeMillis()}.jpg")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, 88, out)
        }
        return file.absolutePath
    }
}
