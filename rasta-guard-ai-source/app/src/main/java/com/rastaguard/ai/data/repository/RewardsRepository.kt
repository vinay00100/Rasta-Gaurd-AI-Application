package com.rastaguard.ai.data.repository

import com.rastaguard.ai.data.local.PointsTransactionEntity
import com.rastaguard.ai.data.local.RedemptionTxnResult
import com.rastaguard.ai.data.local.RewardsDao
import com.rastaguard.ai.data.local.VoucherRedemptionEntity
import com.rastaguard.ai.rewards.LocalPendingFulfillmentGateway
import com.rastaguard.ai.rewards.RedemptionValidation
import com.rastaguard.ai.rewards.RewardsValidator
import com.rastaguard.ai.rewards.VoucherDenomination
import com.rastaguard.ai.rewards.VoucherFulfillmentGateway
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class RewardsRepository(
    private val rewardsDao: RewardsDao,
    val fulfillmentGateway: VoucherFulfillmentGateway = LocalPendingFulfillmentGateway()
) {
    private val redemptionMutex = Mutex()

    val availablePoints: Flow<Int> = rewardsDao.observeAvailablePoints()
    val totalEarnedPoints: Flow<Int> = rewardsDao.observeTotalEarnedPoints()
    val totalRedeemedPoints: Flow<Int> = combine(
        rewardsDao.observeTotalRedeemedGross(),
        rewardsDao.observeTotalRefundedPoints()
    ) { gross, refunded ->
        (gross - refunded).coerceAtLeast(0)
    }

    val redemptionHistory: Flow<List<VoucherRedemptionEntity>> = rewardsDao.observeAllRedemptions()
    val pointsTransactions: Flow<List<PointsTransactionEntity>> = rewardsDao.observeRecentTransactions()

    suspend fun creditCitizenReportPoint(reportId: Long, roadName: String): Boolean =
        withContext(Dispatchers.IO) {
            rewardsDao.creditCitizenReportPointAtomic(reportId, roadName)
        }

    suspend fun submitVoucherRedemption(
        idempotencyKey: String,
        denomination: VoucherDenomination,
        email: String,
        confirmEmail: String
    ): RedemptionTxnResult = redemptionMutex.withLock {
        withContext(Dispatchers.IO) {
            val liveDbPoints = rewardsDao.getAvailablePointsNow()
            val validation = RewardsValidator.validateRedemption(
                availablePoints = liveDbPoints,
                denomination = denomination,
                email = email,
                confirmEmail = confirmEmail
            )
            if (validation is RedemptionValidation.Invalid) {
                return@withContext RedemptionTxnResult.Rejected(validation.reason)
            }

            rewardsDao.submitRedemptionAtomic(
                idempotencyKey = idempotencyKey,
                denominationInr = denomination.amountInr,
                pointsRequired = denomination.pointsRequired,
                recipientEmail = email.trim()
            )
        }
    }

    suspend fun rejectRedemptionAndRefund(redemptionId: Long, reason: String): Boolean =
        redemptionMutex.withLock {
            withContext(Dispatchers.IO) {
                rewardsDao.rejectRedemptionAndRefundAtomic(redemptionId, reason)
            }
        }
}
