package com.rastaguard.ai.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

sealed interface RedemptionTxnResult {
    data class Success(val redemption: VoucherRedemptionEntity) : RedemptionTxnResult
    data class Rejected(val message: String) : RedemptionTxnResult
}

@Dao
interface RewardsDao {

    @Query("SELECT COALESCE(SUM(pointsDelta), 0) FROM points_transactions")
    fun observeAvailablePoints(): Flow<Int>

    @Query("SELECT COALESCE(SUM(pointsDelta), 0) FROM points_transactions WHERE type = 'EARN'")
    fun observeTotalEarnedPoints(): Flow<Int>

    @Query("SELECT COALESCE(SUM(-pointsDelta), 0) FROM points_transactions WHERE type = 'REDEEM'")
    fun observeTotalRedeemedGross(): Flow<Int>

    @Query("SELECT COALESCE(SUM(pointsDelta), 0) FROM points_transactions WHERE type = 'REFUND'")
    fun observeTotalRefundedPoints(): Flow<Int>

    @Query("SELECT COALESCE(SUM(pointsDelta), 0) FROM points_transactions")
    suspend fun getAvailablePointsNow(): Int

    @Query("SELECT * FROM voucher_redemptions ORDER BY createdAtMillis DESC")
    fun observeAllRedemptions(): Flow<List<VoucherRedemptionEntity>>

    @Query("SELECT * FROM voucher_redemptions WHERE id = :id LIMIT 1")
    suspend fun getRedemptionById(id: Long): VoucherRedemptionEntity?

    @Query("SELECT * FROM voucher_redemptions WHERE idempotencyKey = :key LIMIT 1")
    suspend fun getRedemptionByIdempotencyKey(key: String): VoucherRedemptionEntity?

    @Query("SELECT * FROM points_transactions ORDER BY timestampMillis DESC LIMIT 100")
    fun observeRecentTransactions(): Flow<List<PointsTransactionEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertTransactionIgnore(tx: PointsTransactionEntity): Long

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertRedemption(entity: VoucherRedemptionEntity): Long

    @Query("UPDATE voucher_redemptions SET redemptionCode = :code WHERE id = :id")
    suspend fun updateRedemptionCode(id: Long, code: String)

    @Query("UPDATE voucher_redemptions SET status = :status, statusNote = :note, updatedAtMillis = :updatedAt WHERE id = :id")
    suspend fun updateRedemptionStatus(id: Long, status: String, note: String, updatedAt: Long)

    @Transaction
    suspend fun creditCitizenReportPointAtomic(
        reportId: Long,
        roadName: String,
        timestampMillis: Long = System.currentTimeMillis()
    ): Boolean {
        val insertedId = insertTransactionIgnore(
            PointsTransactionEntity(
                type = PointsTransactionType.EARN.name,
                pointsDelta = 1,
                referenceKey = "EARN_RPT_$reportId",
                description = "Verified citizen hazard report #$reportId ($roadName)",
                timestampMillis = timestampMillis
            )
        )
        return insertedId != -1L
    }

    @Transaction
    suspend fun submitRedemptionAtomic(
        idempotencyKey: String,
        denominationInr: Int,
        pointsRequired: Int,
        recipientEmail: String,
        nowMillis: Long = System.currentTimeMillis()
    ): RedemptionTxnResult {
        val existing = getRedemptionByIdempotencyKey(idempotencyKey)
        if (existing != null) {
            return RedemptionTxnResult.Rejected("Duplicate redemption request ignored.")
        }

        if (pointsRequired < 1000 || pointsRequired % 1000 != 0 || denominationInr != pointsRequired / 10) {
            return RedemptionTxnResult.Rejected("Redemption is only allowed in multiples of 1000 points (1000 pts = ₹100).")
        }

        // Authoritative DB-side points check (never trusts UI balance)
        val liveAvailable = getAvailablePointsNow()
        if (liveAvailable < 1000) {
            return RedemptionTxnResult.Rejected("Minimum 1000 Citizen Safety Points required.")
        }
        if (liveAvailable < pointsRequired) {
            return RedemptionTxnResult.Rejected("Insufficient Citizen Safety Points ($liveAvailable available, $pointsRequired required).")
        }

        val initialEntity = VoucherRedemptionEntity(
            redemptionCode = "RG-RDM-PENDING",
            idempotencyKey = idempotencyKey,
            denominationInr = denominationInr,
            pointsDeducted = pointsRequired,
            recipientEmail = recipientEmail,
            status = RedemptionStatus.PENDING.name,
            statusNote = "Awaiting authorized Amazon Gift Card fulfillment or administrator processing.",
            createdAtMillis = nowMillis,
            updatedAtMillis = nowMillis
        )
        val rowId = insertRedemption(initialEntity)
        val finalCode = "RG-RDM-${10000 + rowId}"
        updateRedemptionCode(rowId, finalCode)

        val txId = insertTransactionIgnore(
            PointsTransactionEntity(
                type = PointsTransactionType.REDEEM.name,
                pointsDelta = -pointsRequired,
                referenceKey = "REDEEM_$rowId",
                description = "Amazon Gift Voucher ₹$denominationInr request ($finalCode)",
                timestampMillis = nowMillis
            )
        )
        if (txId == -1L) {
            throw IllegalStateException("Failed to record atomic points deduction")
        }

        return RedemptionTxnResult.Success(
            initialEntity.copy(id = rowId, redemptionCode = finalCode)
        )
    }

    @Transaction
    suspend fun rejectRedemptionAndRefundAtomic(
        redemptionId: Long,
        reason: String,
        nowMillis: Long = System.currentTimeMillis()
    ): Boolean {
        val existing = getRedemptionById(redemptionId) ?: return false
        if (existing.status == RedemptionStatus.REJECTED.name ||
            existing.status == RedemptionStatus.FULFILLED.name
        ) {
            return false
        }
        updateRedemptionStatus(
            id = redemptionId,
            status = RedemptionStatus.REJECTED.name,
            note = reason.ifBlank { "Request rejected; points refunded to your balance." },
            updatedAt = nowMillis
        )
        insertTransactionIgnore(
            PointsTransactionEntity(
                type = PointsTransactionType.REFUND.name,
                pointsDelta = existing.pointsDeducted,
                referenceKey = "REFUND_$redemptionId",
                description = "Refund for rejected voucher request ${existing.redemptionCode}",
                timestampMillis = nowMillis
            )
        )
        return true
    }
}
