package com.rastaguard.ai.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Redeem
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rastaguard.ai.data.local.PointsTransactionType
import com.rastaguard.ai.data.local.RedemptionStatus
import com.rastaguard.ai.data.local.VoucherRedemptionEntity
import com.rastaguard.ai.rewards.RewardsValidator
import com.rastaguard.ai.rewards.VoucherDenomination
import com.rastaguard.ai.ui.components.CivicCard
import com.rastaguard.ai.ui.components.MetricColumn
import com.rastaguard.ai.ui.components.SectionHeader
import com.rastaguard.ai.ui.components.StatusPill
import com.rastaguard.ai.ui.theme.BorderGreen
import com.rastaguard.ai.ui.theme.BrightGreenAccent
import com.rastaguard.ai.ui.theme.CardSurface
import com.rastaguard.ai.ui.theme.DangerBgDark
import com.rastaguard.ai.ui.theme.DangerRed
import com.rastaguard.ai.ui.theme.ElevatedSurface
import com.rastaguard.ai.ui.theme.GreenLightTint
import com.rastaguard.ai.ui.theme.MainBackground
import com.rastaguard.ai.ui.theme.PrimaryGreen
import com.rastaguard.ai.ui.theme.SecondaryBackground
import com.rastaguard.ai.ui.theme.SuccessBgDark
import com.rastaguard.ai.ui.theme.TextPrimary
import com.rastaguard.ai.ui.theme.TextSecondary
import com.rastaguard.ai.ui.theme.VehicleBlue
import com.rastaguard.ai.ui.theme.WarningBgDark
import com.rastaguard.ai.ui.theme.WarningYellow
import com.rastaguard.ai.ui.viewmodel.RewardsFlowStep
import com.rastaguard.ai.ui.viewmodel.RewardsUiState
import com.rastaguard.ai.ui.viewmodel.RewardsViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RewardsScreen(
    viewModel: RewardsViewModel,
    onBackToDashboard: () -> Unit,
    onViewMyReports: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var inspectedRedemption by remember { mutableStateOf<VoucherRedemptionEntity?>(null) }
    val dateFmt = remember { SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault()) }

    when (state.currentStep) {
        RewardsFlowStep.HUB -> RewardsHubContent(
            state = state,
            dateFmt = dateFmt,
            onRedeemClicked = { viewModel.startRedemptionClicked() },
            onInspectRedemption = { inspectedRedemption = it }
        )

        RewardsFlowStep.MINIMUM_BALANCE_REQUIRED -> MinimumBalanceRequiredScreen(
            availablePoints = state.availablePoints,
            onBackToDashboard = onBackToDashboard,
            onViewMyReports = onViewMyReports,
            onBackToRewards = { viewModel.returnToHub() }
        )

        RewardsFlowStep.SELECT_VOUCHER -> SelectVoucherStep(
            state = state,
            onSelect = { viewModel.selectDenomination(it) },
            onContinue = { viewModel.proceedToEmailStep() },
            onBack = { viewModel.returnToHub() }
        )

        RewardsFlowStep.ENTER_EMAIL -> EnterEmailStep(
            state = state,
            onEmailChange = { viewModel.updateEmail(it) },
            onConfirmEmailChange = { viewModel.updateConfirmEmail(it) },
            onSubmit = { viewModel.proceedToConfirmation() },
            onBack = { viewModel.backStep() }
        )

        RewardsFlowStep.CONFIRM_SUBMISSION -> ConfirmationStep(
            state = state,
            onConfirmSubmit = { viewModel.confirmAndSubmitRedemption() },
            onBack = { viewModel.backStep() }
        )

        RewardsFlowStep.REDEMPTION_STATUS -> RedemptionStatusStep(
            redemption = state.submittedRedemption,
            dateFmt = dateFmt,
            onViewHistory = { viewModel.returnToHub() },
            onBackToDashboard = onBackToDashboard
        )
    }

    inspectedRedemption?.let { item ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { inspectedRedemption = null },
            sheetState = sheetState,
            containerColor = CardSurface
        ) {
            RedemptionDetailSheetContent(
                redemption = item,
                formattedDate = dateFmt.format(Date(item.createdAtMillis))
            )
        }
    }
}

@Composable
private fun RewardsHubContent(
    state: RewardsUiState,
    dateFmt: SimpleDateFormat,
    onRedeemClicked: () -> Unit,
    onInspectRedemption: (VoucherRedemptionEntity) -> Unit
) {
    val progressFraction = (state.availablePoints.toFloat() / VoucherDenomination.MIN_REDEEM_POINTS)
        .coerceIn(0f, 1f)
    val remainingToUnlock = RewardsValidator.calculateRemainingToUnlock(state.availablePoints)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MainBackground),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Citizen Safety Points Hero Balance Card
        item {
            CivicCard(borderColor = PrimaryGreen.copy(alpha = 0.65f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(GreenLightTint),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Shield,
                                contentDescription = null,
                                tint = PrimaryGreen,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "Citizen Safety Points",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary
                            )
                            Text(
                                text = "1 point earned per verified citizen hazard report",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "${state.availablePoints} pts",
                        style = MaterialTheme.typography.headlineLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = BrightGreenAccent
                    )
                    Text(
                        text = "Current Available Balance",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary
                    )
                }

                LinearProgressIndicator(
                    progress = { progressFraction },
                    color = PrimaryGreen,
                    trackColor = ElevatedSurface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp))
                )
                Text(
                    text = if (remainingToUnlock == 0) {
                        "Redemption unlocked! Choose ₹100 / ₹200 / ₹300 Amazon Voucher below."
                    } else {
                        "${state.availablePoints} / 1000 pts • Need $remainingToUnlock more points to unlock ₹100 Amazon Voucher"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (remainingToUnlock == 0) BrightGreenAccent else TextSecondary
                )

                HorizontalDivider(thickness = 1.dp, color = BorderGreen)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MetricColumn(
                        label = "Available",
                        value = state.availablePoints.toString(),
                        accentColor = BrightGreenAccent,
                        modifier = Modifier.weight(1f)
                    )
                    VerticalDivider(
                        modifier = Modifier.height(34.dp).padding(horizontal = 8.dp),
                        thickness = 1.dp,
                        color = BorderGreen
                    )
                    MetricColumn(
                        label = "Total Earned",
                        value = state.totalEarnedPoints.toString(),
                        accentColor = TextPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    VerticalDivider(
                        modifier = Modifier.height(34.dp).padding(horizontal = 8.dp),
                        thickness = 1.dp,
                        color = BorderGreen
                    )
                    MetricColumn(
                        label = "Redeemed",
                        value = state.totalRedeemedPoints.toString(),
                        accentColor = WarningYellow,
                        modifier = Modifier.weight(1f)
                    )
                }

                Button(
                    onClick = onRedeemClicked,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PrimaryGreen,
                        contentColor = MainBackground
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Icon(Icons.Default.Redeem, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Redeem Points", fontWeight = FontWeight.Bold)
                }
            }
        }

        // 2. Clear Conversion Card (1000 Points = ₹100 Amazon Gift Voucher)
        item {
            CivicCard {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.CardGiftcard,
                        contentDescription = null,
                        tint = PrimaryGreen,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "Amazon Gift Voucher Conversion",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                }
                Text(
                    text = "1000 Citizen Safety Points = ₹100 Amazon Gift Voucher (Minimum 1000 pts, multiples of 1000 only).",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    VoucherDenomination.entries.forEach { tier ->
                        val affordable = state.availablePoints >= tier.pointsRequired
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = SecondaryBackground,
                            border = BorderStroke(
                                1.dp,
                                if (affordable) PrimaryGreen.copy(alpha = 0.6f) else BorderGreen
                            )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${tier.pointsRequired} Points → ₹${tier.amountInr}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (affordable) TextPrimary else TextSecondary
                                )
                                StatusPill(
                                    text = if (affordable) "AVAILABLE" else "LOCKED",
                                    textColor = if (affordable) BrightGreenAccent else TextSecondary,
                                    backgroundColor = if (affordable) SuccessBgDark else ElevatedSurface
                                )
                            }
                        }
                    }
                }
            }
        }

        // 3. Redemption History
        item {
            SectionHeader(
                title = "Redemption History",
                subtitle = "Tap any request to inspect status and fulfillment details"
            )
        }

        if (state.redemptions.isEmpty()) {
            item {
                CivicCard {
                    Text(
                        text = "No voucher redemption requests yet. Earn 1000 Citizen Safety Points from verified citizen reports to submit your first Amazon Gift Voucher request.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }
        } else {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = CardSurface,
                    border = BorderStroke(1.dp, BorderGreen)
                ) {
                    Column {
                        state.redemptions.forEachIndexed { idx, req ->
                            val (statusFg, statusBg) = statusColorsFor(req.status)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onInspectRedemption(req) }
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f).padding(end = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = "${req.redemptionCode} • ₹${req.denominationInr} Voucher",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "-${req.pointsDeducted} pts • ${req.recipientEmail}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = dateFmt.format(Date(req.createdAtMillis)),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextSecondary
                                    )
                                }
                                StatusPill(text = req.status, textColor = statusFg, backgroundColor = statusBg)
                            }
                            if (idx < state.redemptions.lastIndex) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(horizontal = 14.dp),
                                    thickness = 1.dp,
                                    color = BorderGreen
                                )
                            }
                        }
                    }
                }
            }
        }

        // 4. Auditable Points Transaction Ledger
        item {
            SectionHeader(
                title = "Points Activity Ledger",
                subtitle = "Auditable local history (real reports, redemptions & refunds)"
            )
        }

        if (state.recentTransactions.isEmpty()) {
            item {
                CivicCard {
                    Text(
                        text = "No points transactions recorded yet. Demo hazards and unconfirmed alerts never generate points.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }
        } else {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = CardSurface,
                    border = BorderStroke(1.dp, BorderGreen)
                ) {
                    Column {
                        state.recentTransactions.take(12).forEachIndexed { idx, tx ->
                            val isCredit = tx.pointsDelta >= 0
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                                    Text(
                                        text = tx.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${tx.type} • ${dateFmt.format(Date(tx.timestampMillis))}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextSecondary
                                    )
                                }
                                Text(
                                    text = if (isCredit) "+${tx.pointsDelta} pts" else "${tx.pointsDelta} pts",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = when (tx.type) {
                                        PointsTransactionType.REDEEM.name -> WarningYellow
                                        PointsTransactionType.REFUND.name -> BrightGreenAccent
                                        else -> PrimaryGreen
                                    }
                                )
                            }
                            if (idx < minOf(state.recentTransactions.size, 12) - 1) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(horizontal = 14.dp),
                                    thickness = 1.dp,
                                    color = BorderGreen
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MinimumBalanceRequiredScreen(
    availablePoints: Int,
    onBackToDashboard: () -> Unit,
    onViewMyReports: () -> Unit,
    onBackToRewards: () -> Unit
) {
    val remaining = RewardsValidator.calculateRemainingToUnlock(availablePoints)
    val progress = (availablePoints.toFloat() / VoucherDenomination.MIN_REDEEM_POINTS).coerceIn(0f, 1f)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MainBackground)
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        CivicCard(borderColor = PrimaryGreen.copy(alpha = 0.55f)) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(WarningBgDark),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = null,
                        tint = WarningYellow,
                        modifier = Modifier.size(30.dp)
                    )
                }

                Text(
                    text = "Minimum Balance Required",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )

                Text(
                    text = "You need at least 1000 Citizen Safety Points to redeem an Amazon Gift Voucher.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )

                HorizontalDivider(thickness = 1.dp, color = BorderGreen)

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = SecondaryBackground,
                    border = BorderStroke(1.dp, BorderGreen),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SummaryPair("Current balance", "$availablePoints points", BrightGreenAccent)
                        SummaryPair("Minimum required", "1000 points", TextPrimary)
                        SummaryPair("Remaining required", "$remaining more points", WarningYellow)
                    }
                }

                LinearProgressIndicator(
                    progress = { progress },
                    color = PrimaryGreen,
                    trackColor = ElevatedSurface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(RoundedCornerShape(5.dp))
                )

                Text(
                    text = "You need $remaining more points to unlock redemption.",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = WarningYellow
                )

                Button(
                    onClick = onBackToDashboard,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PrimaryGreen,
                        contentColor = MainBackground
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Text("Back to Dashboard", fontWeight = FontWeight.Bold)
                }

                OutlinedButton(
                    onClick = onViewMyReports,
                    border = BorderStroke(1.dp, BorderGreen),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Text("View My Reports", color = BrightGreenAccent, fontWeight = FontWeight.SemiBold)
                }

                OutlinedButton(
                    onClick = onBackToRewards,
                    border = BorderStroke(1.dp, BorderGreen),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Back to Rewards", color = TextSecondary)
                }
            }
        }
    }
}

@Composable
private fun SelectVoucherStep(
    state: RewardsUiState,
    onSelect: (VoucherDenomination) -> Unit,
    onContinue: () -> Unit,
    onBack: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MainBackground)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        StepHeaderRow(stepText = "STEP 1 OF 3 • SELECT VOUCHER", onBack = onBack)

        CivicCard {
            Text(
                text = "Available Balance: ${state.availablePoints} points",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = BrightGreenAccent
            )
            Text(
                text = "Choose an Amazon Gift Voucher denomination (1000 points = ₹100).",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )

            VoucherDenomination.entries.forEach { tier ->
                val canAfford = state.availablePoints >= tier.pointsRequired
                val isSelected = state.selectedDenomination == tier
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (isSelected) GreenLightTint else SecondaryBackground,
                    border = BorderStroke(
                        width = if (isSelected) 1.5.dp else 1.dp,
                        color = when {
                            isSelected -> PrimaryGreen
                            canAfford -> BorderGreen
                            else -> BorderGreen.copy(alpha = 0.45f)
                        }
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = canAfford) { onSelect(tier) }
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Amazon Voucher ₹${tier.amountInr}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (canAfford) TextPrimary else TextSecondary
                            )
                            Text(
                                text = if (canAfford) {
                                    "${tier.pointsRequired} points"
                                } else {
                                    "${tier.pointsRequired} points (Need ${tier.pointsRequired - state.availablePoints} more)"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (canAfford) BrightGreenAccent else TextSecondary
                            )
                        }
                        if (isSelected) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = PrimaryGreen)
                        } else if (!canAfford) {
                            Icon(Icons.Default.Lock, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }

            state.validationError?.let { ErrorBox(it) }

            Button(
                onClick = onContinue,
                enabled = state.selectedDenomination != null &&
                    state.availablePoints >= (state.selectedDenomination?.pointsRequired ?: Int.MAX_VALUE),
                colors = ButtonDefaults.buttonColors(
                    containerColor = PrimaryGreen,
                    contentColor = MainBackground,
                    disabledContainerColor = ElevatedSurface,
                    disabledContentColor = TextSecondary
                ),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Text("Continue to Email Details", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun EnterEmailStep(
    state: RewardsUiState,
    onEmailChange: (String) -> Unit,
    onConfirmEmailChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onBack: () -> Unit
) {
    val selected = state.selectedDenomination ?: return
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MainBackground)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        StepHeaderRow(stepText = "STEP 2 OF 3 • ENTER EMAIL", onBack = onBack)

        CivicCard {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = SecondaryBackground,
                border = BorderStroke(1.dp, BorderGreen),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    SummaryPair("Voucher Amount", "₹${selected.amountInr} Amazon Gift Voucher", BrightGreenAccent)
                    SummaryPair("Points Required", "${selected.pointsRequired} points", TextPrimary)
                }
            }

            OutlinedTextField(
                value = state.emailInput,
                onValueChange = onEmailChange,
                label = { Text("Recipient Email Address") },
                placeholder = { Text("name@example.com") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = PrimaryGreen,
                    unfocusedBorderColor = BorderGreen,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary,
                    focusedContainerColor = SecondaryBackground,
                    unfocusedContainerColor = SecondaryBackground
                ),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = state.confirmEmailInput,
                onValueChange = onConfirmEmailChange,
                label = { Text("Confirm Email Address") },
                placeholder = { Text("Re-enter email address") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = PrimaryGreen,
                    unfocusedBorderColor = BorderGreen,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary,
                    focusedContainerColor = SecondaryBackground,
                    unfocusedContainerColor = SecondaryBackground
                ),
                modifier = Modifier.fillMaxWidth()
            )

            state.validationError?.let { ErrorBox(it) }

            Button(
                onClick = onSubmit,
                colors = ButtonDefaults.buttonColors(
                    containerColor = PrimaryGreen,
                    contentColor = MainBackground
                ),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Text("Submit Redemption", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun ConfirmationStep(
    state: RewardsUiState,
    onConfirmSubmit: () -> Unit,
    onBack: () -> Unit
) {
    val selected = state.selectedDenomination ?: return
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MainBackground)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        StepHeaderRow(stepText = "STEP 3 OF 3 • CONFIRMATION", onBack = onBack)

        CivicCard(borderColor = PrimaryGreen.copy(alpha = 0.65f)) {
            Text(
                text = "Confirm Voucher Redemption",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = TextPrimary
            )
            Text(
                text = "Please review every detail carefully before deducting your Citizen Safety Points.",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = SecondaryBackground,
                border = BorderStroke(1.dp, BorderGreen),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SummaryPair("Selected Voucher", selected.title, TextPrimary)
                    SummaryPair("Voucher Value", "₹${selected.amountInr}", BrightGreenAccent)
                    SummaryPair("Points to Deduct", "${selected.pointsRequired} points", WarningYellow)
                    SummaryPair("Recipient Email", state.emailInput.trim(), TextPrimary)
                    SummaryPair("Remaining Balance After", "${state.availablePoints - selected.pointsRequired} points", BrightGreenAccent)
                }
            }

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = WarningBgDark,
                border = BorderStroke(1.dp, WarningYellow.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Fulfillment Notice: Submitting creates a Pending request saved locally. No instant Amazon voucher code is generated without an authorized fulfillment backend or manual admin processing.",
                    style = MaterialTheme.typography.bodySmall,
                    color = WarningYellow,
                    modifier = Modifier.padding(12.dp)
                )
            }

            state.validationError?.let { ErrorBox(it) }

            Button(
                onClick = onConfirmSubmit,
                enabled = !state.isSubmitting,
                colors = ButtonDefaults.buttonColors(
                    containerColor = PrimaryGreen,
                    contentColor = MainBackground
                ),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                if (state.isSubmitting) {
                    CircularProgressIndicator(
                        color = MainBackground,
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp
                    )
                } else {
                    Text("Confirm & Submit Request", fontWeight = FontWeight.Bold)
                }
            }

            OutlinedButton(
                onClick = onBack,
                enabled = !state.isSubmitting,
                border = BorderStroke(1.dp, BorderGreen),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Edit Email Details", color = TextSecondary)
            }
        }
    }
}

@Composable
private fun RedemptionStatusStep(
    redemption: VoucherRedemptionEntity?,
    dateFmt: SimpleDateFormat,
    onViewHistory: () -> Unit,
    onBackToDashboard: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MainBackground)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        CivicCard(borderColor = PrimaryGreen) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(60.dp)
                        .clip(CircleShape)
                        .background(SuccessBgDark),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = PrimaryGreen,
                        modifier = Modifier.size(32.dp)
                    )
                }
                Text(
                    text = "Your voucher redemption request has been submitted successfully.",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = BrightGreenAccent
                )
            }

            if (redemption != null) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = SecondaryBackground,
                    border = BorderStroke(1.dp, BorderGreen),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SummaryPair("Redemption ID", redemption.redemptionCode, BrightGreenAccent)
                        SummaryPair("Requested Voucher", "₹${redemption.denominationInr} Amazon Gift Voucher", TextPrimary)
                        SummaryPair("Points Used", "${redemption.pointsDeducted} points", WarningYellow)
                        SummaryPair("Email Address", redemption.recipientEmail, TextPrimary)
                        SummaryPair("Status", redemption.status, WarningYellow)
                        SummaryPair("Submitted", dateFmt.format(Date(redemption.createdAtMillis)), TextSecondary)
                    }
                }

                Text(
                    text = redemption.statusNote,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }

            Button(
                onClick = onViewHistory,
                colors = ButtonDefaults.buttonColors(
                    containerColor = PrimaryGreen,
                    contentColor = MainBackground
                ),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Icon(Icons.Default.History, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("View Redemption History", fontWeight = FontWeight.Bold)
            }

            OutlinedButton(
                onClick = onBackToDashboard,
                border = BorderStroke(1.dp, BorderGreen),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Text("Back to Dashboard", color = BrightGreenAccent)
            }
        }
    }
}

@Composable
private fun RedemptionDetailSheetContent(
    redemption: VoucherRedemptionEntity,
    formattedDate: String
) {
    val (fg, bg) = statusColorsFor(redemption.status)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = redemption.redemptionCode,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
                Text(
                    text = formattedDate,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
            StatusPill(text = redemption.status, textColor = fg, backgroundColor = bg)
        }

        HorizontalDivider(thickness = 1.dp, color = BorderGreen)
        SummaryPair("Voucher", "Amazon Gift Voucher ₹${redemption.denominationInr}", BrightGreenAccent)
        SummaryPair("Points Deducted", "${redemption.pointsDeducted} pts", WarningYellow)
        SummaryPair("Recipient Email", redemption.recipientEmail, TextPrimary)
        SummaryPair("Status Note", redemption.statusNote, TextSecondary)
        Text(
            text = "Actual Amazon voucher codes are never fabricated locally; delivery requires authorized fulfillment backend integration or manual administrator processing.",
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary
        )
        Spacer(Modifier.height(14.dp))
    }
}

@Composable
private fun StepHeaderRow(stepText: String, onBack: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        OutlinedButton(
            onClick = onBack,
            border = BorderStroke(1.dp, BorderGreen),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
            shape = RoundedCornerShape(8.dp)
        ) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = BrightGreenAccent, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("Back", color = BrightGreenAccent, style = MaterialTheme.typography.labelMedium)
        }
        Text(
            text = stepText,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = BrightGreenAccent
        )
    }
}

@Composable
private fun SummaryPair(
    label: String,
    value: String,
    valueColor: androidx.compose.ui.graphics.Color
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary,
            modifier = Modifier.padding(end = 12.dp)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            color = valueColor,
            fontFamily = if (value.startsWith("RG-")) FontFamily.Monospace else FontFamily.Default
        )
    }
}

@Composable
private fun ErrorBox(message: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(DangerBgDark)
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            color = DangerRed
        )
    }
}

private fun statusColorsFor(status: String): Pair<androidx.compose.ui.graphics.Color, androidx.compose.ui.graphics.Color> {
    return when (status) {
        RedemptionStatus.FULFILLED.name -> BrightGreenAccent to SuccessBgDark
        RedemptionStatus.REJECTED.name -> DangerRed to DangerBgDark
        RedemptionStatus.PROCESSING.name -> VehicleBlue to ElevatedSurface
        else -> WarningYellow to WarningBgDark
    }
}
