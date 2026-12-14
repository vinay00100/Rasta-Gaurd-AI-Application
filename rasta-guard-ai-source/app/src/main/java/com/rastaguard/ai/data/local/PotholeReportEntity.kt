package com.rastaguard.ai.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class ReportStatus {
    PENDING,
    REPAIRED
}

enum class HazardSeverity {
    LOW,
    MEDIUM,
    HIGH
}

enum class DetectionSource {
    AI_CAMERA,
    VIBRATION_SENSOR,
    BOTH
}

enum class HazardVerificationState {
    AI_CONFIRMED,
    SENSOR_POSSIBLE,
    USER_CONFIRMED,
    SIMULATED_DEMO
}

@Entity(tableName = "pothole_reports")
data class PotholeReportEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val latitude: Double?,
    val longitude: Double?,
    val confidence: Float,
    val label: String,
    val severity: String,
    val imagePath: String?,
    val sourceMode: String, // "LIVE_CAMERA", "GALLERY", or "SENSOR_CONFIRMED"
    val roadName: String,
    val status: String = ReportStatus.PENDING.name,
    val timestampMillis: Long = System.currentTimeMillis(),
    val notes: String = "",
    val detectionSource: String = DetectionSource.AI_CAMERA.name,
    val verificationState: String = HazardVerificationState.AI_CONFIRMED.name,
    val impactIntensity: Float = 0f
)
