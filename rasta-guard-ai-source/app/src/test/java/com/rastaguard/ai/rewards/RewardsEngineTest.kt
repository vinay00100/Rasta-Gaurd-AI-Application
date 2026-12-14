package com.rastaguard.ai.rewards

import com.rastaguard.ai.data.local.RedemptionStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RewardsEngineTest {

    private fun seedPoints(ledger: PureRewardsLedger, count: Int) {
        for (i in 1..count) {
            assertTrue(ledger.creditEligibleCitizenReport(i.toLong()))
        }
    }

    @Test
    fun `scenario 1 and 2 - user with 500 or 999 points is blocked at minimum balance gate`() {
        val v500 = RewardsValidator.validateRedemption(
            availablePoints = 500,
            denomination = VoucherDenomination.RS_100,
            email = "citizen@example.com",
            confirmEmail = "citizen@example.com"
        )
        assertTrue(v500 is RedemptionValidation.Invalid && v500.requiresMinBalancePage)
        assertEquals(500, RewardsValidator.calculateRemainingToUnlock(500))

        val v999 = RewardsValidator.validateRedemption(
            availablePoints = 999,
            denomination = VoucherDenomination.RS_100,
            email = "citizen@example.com",
            confirmEmail = "citizen@example.com"
        )
        assertTrue(v999 is RedemptionValidation.Invalid && v999.requiresMinBalancePage)
        assertEquals(1, RewardsValidator.calculateRemainingToUnlock(999))
    }

    @Test
    fun `scenario 3 and 7 - user with exactly 1000 points can redeem Rs 100 and balance deducts atomically`() {
        val ledger = PureRewardsLedger()
        seedPoints(ledger, 1000)
        assertEquals(1000, ledger.availablePoints())

        val result = ledger.submitRedemption(
            idempotencyKey = "key-1000",
            denomination = VoucherDenomination.RS_100,
            email = "citizen@example.com",
            confirmEmail = "citizen@example.com"
        )
        assertTrue(result.isSuccess)
        val record = result.getOrThrow()
        assertEquals(100, record.denomination.amountInr)
        assertEquals(1000, record.pointsDeducted)
        assertEquals(RedemptionStatus.PENDING, record.status)
        assertEquals(0, ledger.availablePoints())
        assertEquals(1000, ledger.totalEarned())
        assertEquals(1000, ledger.totalRedeemedNet())
    }

    @Test
    fun `scenario 4 - user with 2000 points can request Rs 200 and cannot over-redeem Rs 300`() {
        val ledger = PureRewardsLedger()
        seedPoints(ledger, 2000)

        val tooHigh = ledger.submitRedemption(
            idempotencyKey = "key-300",
            denomination = VoucherDenomination.RS_300,
            email = "citizen@example.com",
            confirmEmail = "citizen@example.com"
        )
        assertTrue(tooHigh.isFailure)
        assertEquals(2000, ledger.availablePoints())

        val ok200 = ledger.submitRedemption(
            idempotencyKey = "key-200",
            denomination = VoucherDenomination.RS_200,
            email = "citizen@example.com",
            confirmEmail = "citizen@example.com"
        )
        assertTrue(ok200.isSuccess)
        assertEquals(0, ledger.availablePoints())
        assertEquals(1, ledger.redemptionsSnapshot().size)
    }

    @Test
    fun `scenario 5 and 6 - invalid or mismatched email is rejected`() {
        val badEmail = RewardsValidator.validateRedemption(
            availablePoints = 1500,
            denomination = VoucherDenomination.RS_100,
            email = "not-an-email",
            confirmEmail = "not-an-email"
        )
        assertTrue(badEmail is RedemptionValidation.Invalid && !badEmail.requiresMinBalancePage)

        val mismatch = RewardsValidator.validateRedemption(
            availablePoints = 1500,
            denomination = VoucherDenomination.RS_100,
            email = "citizen@example.com",
            confirmEmail = "other@example.com"
        )
        assertTrue(mismatch is RedemptionValidation.Invalid)
        assertTrue((mismatch as RedemptionValidation.Invalid).reason.contains("match", ignoreCase = true))
    }

    @Test
    fun `scenario 8 - duplicate submission with same idempotency key is prevented`() {
        val ledger = PureRewardsLedger()
        seedPoints(ledger, 2500)

        val first = ledger.submitRedemption(
            idempotencyKey = "dup-token-1",
            denomination = VoucherDenomination.RS_100,
            email = "citizen@example.com",
            confirmEmail = "citizen@example.com"
        )
        val duplicate = ledger.submitRedemption(
            idempotencyKey = "dup-token-1",
            denomination = VoucherDenomination.RS_100,
            email = "citizen@example.com",
            confirmEmail = "citizen@example.com"
        )
        assertTrue(first.isSuccess)
        assertTrue(duplicate.isFailure)
        assertEquals(1500, ledger.availablePoints())
        assertEquals(1, ledger.redemptionsSnapshot().size)
    }

    @Test
    fun `scenario 9 - rejected redemption refunds points cleanly once`() {
        val ledger = PureRewardsLedger()
        seedPoints(ledger, 1200)

        val req = ledger.submitRedemption(
            idempotencyKey = "req-refund",
            denomination = VoucherDenomination.RS_100,
            email = "citizen@example.com",
            confirmEmail = "citizen@example.com"
        ).getOrThrow()
        assertEquals(200, ledger.availablePoints())

        assertTrue(ledger.rejectRedemption(req.id))
        // Repeated rejection call must not double-refund
        assertFalse(ledger.rejectRedemption(req.id))
        assertEquals(RedemptionStatus.REJECTED, ledger.redemptionsSnapshot().first().status)
        assertEquals(1200, ledger.availablePoints())
        assertEquals(0, ledger.totalRedeemedNet())
    }

    @Test
    fun `scenario 11 - demo hazards, unconfirmed alerts, and duplicate report ids never earn points`() {
        val ledger = PureRewardsLedger()
        assertFalse(ledger.creditEligibleCitizenReport(reportId = 1L, isDemo = true))
        assertFalse(ledger.creditEligibleCitizenReport(reportId = 2L, isConfirmedCitizenReport = false))
        assertEquals(0, ledger.availablePoints())

        // Legitimate verified report credits once and blocks duplicate credit for same report ID
        assertTrue(ledger.creditEligibleCitizenReport(reportId = 10L))
        assertFalse(ledger.creditEligibleCitizenReport(reportId = 10L))
        assertEquals(1, ledger.availablePoints())
    }
}
