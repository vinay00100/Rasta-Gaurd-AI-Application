package com.rastaguard.ai.rewards

import com.rastaguard.ai.data.local.PointsTransactionType
import com.rastaguard.ai.data.local.RedemptionStatus

enum class VoucherDenomination(
    val pointsRequired: Int,
    val amountInr: Int,
    val title: String
) {
    RS_100(1000, 100, "Amazon Gift Voucher ₹100"),
    RS_200(2000, 200, "Amazon Gift Voucher ₹200"),
    RS_300(3000, 300, "Amazon Gift Voucher ₹300");

    companion object {
        const val MIN_REDEEM_POINTS = 1000
        const val POINTS_PER_100_INR = 1000
    }
}

sealed interface RedemptionValidation {
    data object Valid : RedemptionValidation
    data class Invalid(val reason: String, val requiresMinBalancePage: Boolean = false) : RedemptionValidation
}

/**
 * Pure Kotlin validation & conversion rules for Citizen Safety Points -> Amazon Gift Vouchers.
 */
object RewardsValidator {

    private val EMAIL_REGEX = Regex(
        "^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}\$"
    )

    fun isValidEmail(email: String): Boolean {
        val trimmed = email.trim()
        return trimmed.isNotEmpty() && trimmed.length <= 254 && EMAIL_REGEX.matches(trimmed)
    }

    fun calculateRemainingToUnlock(availablePoints: Int): Int {
        return (VoucherDenomination.MIN_REDEEM_POINTS - availablePoints).coerceAtLeast(0)
    }

    fun validateRedemption(
        availablePoints: Int,
        denomination: VoucherDenomination,
        email: String,
        confirmEmail: String
    ): RedemptionValidation {
        if (availablePoints < VoucherDenomination.MIN_REDEEM_POINTS) {
            return RedemptionValidation.Invalid(
                reason = "You need at least 1000 Citizen Safety Points to redeem an Amazon Gift Voucher.",
                requiresMinBalancePage = true
            )
        }
        if (denomination.pointsRequired < VoucherDenomination.MIN_REDEEM_POINTS ||
            denomination.pointsRequired % VoucherDenomination.POINTS_PER_100_INR != 0
        ) {
            return RedemptionValidation.Invalid("Redemptions must be in multiples of 1000 points.")
        }
        if (availablePoints < denomination.pointsRequired) {
            return RedemptionValidation.Invalid(
                "Insufficient balance: ${denomination.pointsRequired} points required ($availablePoints available)."
            )
        }
        val cleanEmail = email.trim()
        val cleanConfirm = confirmEmail.trim()
        if (!isValidEmail(cleanEmail)) {
            return RedemptionValidation.Invalid("Please enter a valid email address.")
        }
        if (!cleanEmail.equals(cleanConfirm, ignoreCase = true)) {
            return RedemptionValidation.Invalid("Email addresses do not match.")
        }
        return RedemptionValidation.Valid
    }
}

/**
 * Abstraction allowing an authorized Amazon Incentives / Gift Cards backend fulfillment
 * provider to plug into the app later without fabricating voucher codes locally.
 */
interface VoucherFulfillmentGateway {
    val isLiveIntegrationConfigured: Boolean
    fun initialRequestStatus(): RedemptionStatus
    fun initialStatusMessage(): String
}

class LocalPendingFulfillmentGateway : VoucherFulfillmentGateway {
    override val isLiveIntegrationConfigured: Boolean = false
    override fun initialRequestStatus(): RedemptionStatus = RedemptionStatus.PENDING
    override fun initialStatusMessage(): String =
        "Pending fulfillment: Awaiting authorized Amazon Gift Card integration or administrator processing."
}

/**
 * Pure Kotlin in-memory points & redemption ledger simulator used to unit-test all atomic
 * points rules (no demo/unconfirmed AI/sensor credits, duplicate guard, rejection refunds).
 */
class PureRewardsLedger {
    data class Tx(
        val type: PointsTransactionType,
        val delta: Int,
        val referenceKey: String
    )

    data class Record(
        val id: Long,
        val idempotencyKey: String,
        val denomination: VoucherDenomination,
        val pointsDeducted: Int,
        val email: String,
        var status: RedemptionStatus
    )

    private val seenRefs = mutableSetOf<String>()
    private val seenIdempotencyKeys = mutableSetOf<String>()
    private val transactions = mutableListOf<Tx>()
    private val redemptions = mutableListOf<Record>()
    private var nextId = 1L

    fun availablePoints(): Int = transactions.sumOf { it.delta }
    fun totalEarned(): Int = transactions.filter { it.type == PointsTransactionType.EARN }.sumOf { it.delta }
    fun totalRedeemedNet(): Int =
        transactions.filter { it.type == PointsTransactionType.REDEEM }.sumOf { -it.delta } -
            transactions.filter { it.type == PointsTransactionType.REFUND }.sumOf { it.delta }

    fun creditEligibleCitizenReport(reportId: Long, isDemo: Boolean = false, isConfirmedCitizenReport: Boolean = true): Boolean {
        if (isDemo || !isConfirmedCitizenReport) return false
        val ref = "EARN_RPT_$reportId"
        if (!seenRefs.add(ref)) return false
        transactions.add(Tx(PointsTransactionType.EARN, 1, ref))
        return true
    }

    fun submitRedemption(
        idempotencyKey: String,
        denomination: VoucherDenomination,
        email: String,
        confirmEmail: String
    ): Result<Record> {
        if (!seenIdempotencyKeys.add(idempotencyKey)) {
            return Result.failure(IllegalStateException("Duplicate redemption prevented"))
        }
        val available = availablePoints()
        val validation = RewardsValidator.validateRedemption(available, denomination, email, confirmEmail)
        if (validation is RedemptionValidation.Invalid) {
            seenIdempotencyKeys.remove(idempotencyKey)
            return Result.failure(IllegalArgumentException(validation.reason))
        }
        val id = nextId++
        val rec = Record(
            id = id,
            idempotencyKey = idempotencyKey,
            denomination = denomination,
            pointsDeducted = denomination.pointsRequired,
            email = email.trim(),
            status = RedemptionStatus.PENDING
        )
        redemptions.add(rec)
        transactions.add(Tx(PointsTransactionType.REDEEM, -denomination.pointsRequired, "REDEEM_$id"))
        return Result.success(rec)
    }

    fun rejectRedemption(redemptionId: Long): Boolean {
        val rec = redemptions.firstOrNull { it.id == redemptionId } ?: return false
        if (rec.status == RedemptionStatus.REJECTED || rec.status == RedemptionStatus.FULFILLED) return false
        rec.status = RedemptionStatus.REJECTED
        val refundRef = "REFUND_$redemptionId"
        if (seenRefs.add(refundRef)) {
            transactions.add(Tx(PointsTransactionType.REFUND, rec.pointsDeducted, refundRef))
        }
        return true
    }

    fun redemptionsSnapshot(): List<Record> = redemptions.toList()
}
