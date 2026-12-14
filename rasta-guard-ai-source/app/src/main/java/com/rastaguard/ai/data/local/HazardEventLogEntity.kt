package com.rastaguard.ai.data.local

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/**
 * Local audit log for detection events across AI Camera, Vibration Sensor, and Dual Fusion.
 * Keeps unconfirmed SENSOR_POSSIBLE impacts cleanly separate from verified citizen pothole_reports.
 */
@Entity(tableName = "hazard_event_logs")
data class HazardEventLogEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val timestampMillis: Long,
    val detectionSource: String,
    val verificationState: String,
    val label: String,
    val confidence: Float,
    val impactIntensity: Float,
    val latitude: Double?,
    val longitude: Double?,
    val promotedReportId: Long? = null
)

@Dao
interface HazardEventLogDao {

    @Query("SELECT * FROM hazard_event_logs ORDER BY timestampMillis DESC LIMIT 50")
    fun observeRecentEvents(): Flow<List<HazardEventLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(event: HazardEventLogEntity): Long

    @Query("UPDATE hazard_event_logs SET verificationState = :verificationState, promotedReportId = :reportId WHERE id = :id")
    suspend fun markPromoted(id: Long, verificationState: String, reportId: Long)
}
