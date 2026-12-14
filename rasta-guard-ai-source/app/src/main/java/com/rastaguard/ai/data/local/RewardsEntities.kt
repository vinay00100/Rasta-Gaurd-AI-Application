package com.rastaguard.ai.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

enum class PointsTransactionType {
    EARN,
    REDEEM,
    REFUND
}

enum class RedemptionStatus {
    PENDING,
    PROCESSING,
    FULFILLED,
    REJECTED
}

/**
 * Auditable immutable ledger of Citizen Safety Points changes.
 * Unique [referenceKey] guarantees a report can never be credited twice and a redemption
 * can never be deducted or refunded twice.
 */
@Entity(
    tableName = "points_transactions",
    indices = [Index(value = ["referenceKey"], unique = true)]
)
data class PointsTransactionEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val type: String, // PointsTransactionType
    val pointsDelta: Int,
    val referenceKey: String,
    val description: String,
    val timestampMillis: Long = System.currentTimeMillis()
)

/**
 * Persistent Amazon Gift Voucher redemption request awaiting authorized fulfillment integration
 * or manual administrator processing. Unique [idempotencyKey] blocks duplicate/concurrent submits.
 */
@Entity(
    tableName = "voucher_redemptions",
    indices = [Index(value = ["idempotencyKey"], unique = true)]
)
data class VoucherRedemptionEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val redemptionCode: String,
    val idempotencyKey: String,
    val denominationInr: Int,
    val pointsDeducted: Int,
    val recipientEmail: String,
    val status: String = RedemptionStatus.PENDING.name,
    val statusNote: String = "Awaiting authorized Amazon Gift Card fulfillment or administrator processing.",
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)
