package com.rastaguard.ai.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        PotholeReportEntity::class,
        HazardEventLogEntity::class,
        PointsTransactionEntity::class,
        VoucherRedemptionEntity::class
    ],
    version = 3,
    exportSchema = false
)
abstract class RastaGuardDatabase : RoomDatabase() {
    abstract fun potholeReportDao(): PotholeReportDao
    abstract fun hazardEventLogDao(): HazardEventLogDao
    abstract fun rewardsDao(): RewardsDao

    companion object {
        @Volatile
        private var INSTANCE: RastaGuardDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE pothole_reports ADD COLUMN detectionSource TEXT NOT NULL DEFAULT 'AI_CAMERA'"
                )
                db.execSQL(
                    "ALTER TABLE pothole_reports ADD COLUMN verificationState TEXT NOT NULL DEFAULT 'AI_CONFIRMED'"
                )
                db.execSQL(
                    "ALTER TABLE pothole_reports ADD COLUMN impactIntensity REAL NOT NULL DEFAULT 0.0"
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS hazard_event_logs (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        timestampMillis INTEGER NOT NULL,
                        detectionSource TEXT NOT NULL,
                        verificationState TEXT NOT NULL,
                        label TEXT NOT NULL,
                        confidence REAL NOT NULL,
                        impactIntensity REAL NOT NULL,
                        latitude REAL,
                        longitude REAL,
                        promotedReportId INTEGER
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS points_transactions (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        type TEXT NOT NULL,
                        pointsDelta INTEGER NOT NULL,
                        referenceKey TEXT NOT NULL,
                        description TEXT NOT NULL,
                        timestampMillis INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS index_points_transactions_referenceKey ON points_transactions(referenceKey)"
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS voucher_redemptions (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        redemptionCode TEXT NOT NULL,
                        idempotencyKey TEXT NOT NULL,
                        denominationInr INTEGER NOT NULL,
                        pointsDeducted INTEGER NOT NULL,
                        recipientEmail TEXT NOT NULL,
                        status TEXT NOT NULL,
                        statusNote TEXT NOT NULL,
                        createdAtMillis INTEGER NOT NULL,
                        updatedAtMillis INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS index_voucher_redemptions_idempotencyKey ON voucher_redemptions(idempotencyKey)"
                )
                // Backfill 1 Citizen Safety Point for each pre-existing verified citizen report
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO points_transactions (type, pointsDelta, referenceKey, description, timestampMillis)
                    SELECT 'EARN', 1, 'EARN_RPT_' || id, 'Verified citizen hazard report #' || id || ' (' || roadName || ')', timestampMillis
                    FROM pothole_reports
                    """.trimIndent()
                )
            }
        }

        fun getInstance(context: Context): RastaGuardDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    RastaGuardDatabase::class.java,
                    "rasta_guard_offline.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
