package com.rastaguard.ai.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface PotholeReportDao {

    @Query("SELECT * FROM pothole_reports ORDER BY timestampMillis DESC")
    fun observeAll(): Flow<List<PotholeReportEntity>>

    @Query("SELECT * FROM pothole_reports WHERE status = 'PENDING' AND latitude IS NOT NULL AND longitude IS NOT NULL")
    fun observePendingGeotagged(): Flow<List<PotholeReportEntity>>

    @Query("SELECT COUNT(*) FROM pothole_reports")
    fun observeTotalCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM pothole_reports WHERE status = 'PENDING'")
    fun observePendingCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM pothole_reports WHERE status = 'REPAIRED'")
    fun observeRepairedCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(report: PotholeReportEntity): Long

    @Query("UPDATE pothole_reports SET status = :status WHERE id = :id")
    suspend fun updateStatus(id: Long, status: String)

    @Query("DELETE FROM pothole_reports WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM pothole_reports")
    suspend fun deleteAll()
}
