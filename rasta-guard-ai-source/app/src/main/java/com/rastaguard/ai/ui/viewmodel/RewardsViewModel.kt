package com.rastaguard.ai.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rastaguard.ai.AppContainer
import com.rastaguard.ai.data.local.PointsTransactionEntity
import com.rastaguard.ai.data.local.RedemptionTxnResult
import com.rastaguard.ai.data.local.VoucherRedemptionEntity
import com.rastaguard.ai.rewards.RedemptionValidation
import com.rastaguard.ai.rewards.RewardsValidator
import com.rastaguard.ai.rewards.VoucherDenomination
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

enum class RewardsFlowStep {
    HUB,
    MINIMUM_BALANCE_REQUIRED,
    SELECT_VOUCHER,
    ENTER_EMAIL,
    CONFIRM_SUBMISSION,
    REDEMPTION_STATUS
}

data class RewardsUiState(
    val availablePoints: Int = 0,
    val totalEarnedPoints: Int = 0,
    val totalRedeemedPoints: Int = 0,
    val redemptions: List<VoucherRedemptionEntity> = emptyList(),
    val recentTransactions: List<PointsTransactionEntity> = emptyList(),
    val currentStep: RewardsFlowStep = RewardsFlowStep.HUB,
    val selectedDenomination: VoucherDenomination? = null,
    val emailInput: String = "",
    val confirmEmailInput: String = "",
    val validationError: String? = null,
    val isSubmitting: Boolean = false,
    val submittedRedemption: VoucherRedemptionEntity? = null,
    val isLiveFulfillmentConfigured: Boolean = false
)

class RewardsViewModel(private val container: AppContainer) : ViewModel() {

    private val _flowStep = MutableStateFlow(RewardsFlowStep.HUB)
    private val _selectedDenom = MutableStateFlow<VoucherDenomination?>(null)
    private val _email = MutableStateFlow("")
    private val _confirmEmail = MutableStateFlow("")
    private val _error = MutableStateFlow<String?>(null)
    private val _isSubmitting = MutableStateFlow(false)
    private val _submittedRecord = MutableStateFlow<VoucherRedemptionEntity?>(null)

    private var activeIdempotencyKey: String = UUID.randomUUID().toString()

    val uiState: StateFlow<RewardsUiState> = combine(
        container.rewardsRepository.availablePoints,
        container.rewardsRepository.totalEarnedPoints,
        container.rewardsRepository.totalRedeemedPoints,
        container.rewardsRepository.redemptionHistory,
        container.rewardsRepository.pointsTransactions,
        _flowStep,
        _selectedDenom,
        _email,
        _confirmEmail,
        _error,
        _isSubmitting,
        _submittedRecord
    ) { arr ->
        @Suppress("UNCHECKED_CAST")
        val redemptionsList = arr[3] as List<VoucherRedemptionEntity>
        @Suppress("UNCHECKED_CAST")
        val txList = arr[4] as List<PointsTransactionEntity>
        RewardsUiState(
            availablePoints = arr[0] as Int,
            totalEarnedPoints = arr[1] as Int,
            totalRedeemedPoints = arr[2] as Int,
            redemptions = redemptionsList,
            recentTransactions = txList,
            currentStep = arr[5] as RewardsFlowStep,
            selectedDenomination = arr[6] as VoucherDenomination?,
            emailInput = arr[7] as String,
            confirmEmailInput = arr[8] as String,
            validationError = arr[9] as String?,
            isSubmitting = arr[10] as Boolean,
            submittedRedemption = arr[11] as VoucherRedemptionEntity?,
            isLiveFulfillmentConfigured = container.rewardsRepository.fulfillmentGateway.isLiveIntegrationConfigured
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = RewardsUiState()
    )

    fun startRedemptionClicked() {
        _error.value = null
        val available = uiState.value.availablePoints
        if (available < VoucherDenomination.MIN_REDEEM_POINTS) {
            _flowStep.value = RewardsFlowStep.MINIMUM_BALANCE_REQUIRED
        } else {
            val highestAffordable = VoucherDenomination.entries
                .lastOrNull { available >= it.pointsRequired }
            _selectedDenom.value = highestAffordable
            activeIdempotencyKey = UUID.randomUUID().toString()
            _flowStep.value = RewardsFlowStep.SELECT_VOUCHER
        }
    }

    fun selectDenomination(denomination: VoucherDenomination) {
        if (uiState.value.availablePoints >= denomination.pointsRequired) {
            _selectedDenom.value = denomination
            _error.value = null
        }
    }

    fun proceedToEmailStep() {
        val selected = _selectedDenom.value
        val available = uiState.value.availablePoints
        if (available < VoucherDenomination.MIN_REDEEM_POINTS) {
            _flowStep.value = RewardsFlowStep.MINIMUM_BALANCE_REQUIRED
            return
        }
        if (selected == null || available < selected.pointsRequired) {
            _error.value = "Please select an affordable voucher option."
            return
        }
        _error.value = null
        _flowStep.value = RewardsFlowStep.ENTER_EMAIL
    }

    fun updateEmail(value: String) {
        _email.value = value
        _error.value = null
    }

    fun updateConfirmEmail(value: String) {
        _confirmEmail.value = value
        _error.value = null
    }

    fun proceedToConfirmation() {
        val cur = uiState.value
        val selected = cur.selectedDenomination ?: return
        when (
            val check = RewardsValidator.validateRedemption(
                availablePoints = cur.availablePoints,
                denomination = selected,
                email = cur.emailInput,
                confirmEmail = cur.confirmEmailInput
            )
        ) {
            is RedemptionValidation.Valid -> {
                _error.value = null
                _flowStep.value = RewardsFlowStep.CONFIRM_SUBMISSION
            }
            is RedemptionValidation.Invalid -> {
                if (check.requiresMinBalancePage) {
                    _flowStep.value = RewardsFlowStep.MINIMUM_BALANCE_REQUIRED
                } else {
                    _error.value = check.reason
                }
            }
        }
    }

    fun confirmAndSubmitRedemption() {
        val cur = uiState.value
        val selected = cur.selectedDenomination ?: return
        if (_isSubmitting.value) return

        viewModelScope.launch {
            _isSubmitting.value = true
            _error.value = null
            when (
                val result = container.rewardsRepository.submitVoucherRedemption(
                    idempotencyKey = activeIdempotencyKey,
                    denomination = selected,
                    email = cur.emailInput,
                    confirmEmail = cur.confirmEmailInput
                )
            ) {
                is RedemptionTxnResult.Success -> {
                    _submittedRecord.value = result.redemption
                    _email.value = ""
                    _confirmEmail.value = ""
                    activeIdempotencyKey = UUID.randomUUID().toString()
                    _flowStep.value = RewardsFlowStep.REDEMPTION_STATUS
                }
                is RedemptionTxnResult.Rejected -> {
                    _error.value = result.message
                    if (uiState.value.availablePoints < VoucherDenomination.MIN_REDEEM_POINTS) {
                        _flowStep.value = RewardsFlowStep.MINIMUM_BALANCE_REQUIRED
                    }
                }
            }
            _isSubmitting.value = false
        }
    }

    fun backStep() {
        _error.value = null
        _flowStep.value = when (_flowStep.value) {
            RewardsFlowStep.CONFIRM_SUBMISSION -> RewardsFlowStep.ENTER_EMAIL
            RewardsFlowStep.ENTER_EMAIL -> RewardsFlowStep.SELECT_VOUCHER
            else -> RewardsFlowStep.HUB
        }
    }

    fun returnToHub() {
        _error.value = null
        _submittedRecord.value = null
        _flowStep.value = RewardsFlowStep.HUB
    }
}
