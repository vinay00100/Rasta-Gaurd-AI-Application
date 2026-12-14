package com.rastaguard.ai.ui.screens

import android.content.Context
import android.content.Intent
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ImageNotSupported
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.rastaguard.ai.data.local.PotholeReportEntity
import com.rastaguard.ai.data.local.ReportStatus
import com.rastaguard.ai.ui.components.CivicCard
import com.rastaguard.ai.ui.components.StatusPill
import com.rastaguard.ai.ui.theme.BorderGreen
import com.rastaguard.ai.ui.theme.BrightGreenAccent
import com.rastaguard.ai.ui.theme.CardSurface
import com.rastaguard.ai.ui.theme.DangerBgDark
import com.rastaguard.ai.ui.theme.DangerRed
import com.rastaguard.ai.ui.theme.GreenLightTint
import com.rastaguard.ai.ui.theme.MainBackground
import com.rastaguard.ai.ui.theme.PrimaryGreen
import com.rastaguard.ai.ui.theme.SecondaryBackground
import com.rastaguard.ai.ui.theme.SuccessBgDark
import com.rastaguard.ai.ui.theme.TextPrimary
import com.rastaguard.ai.ui.theme.TextSecondary
import com.rastaguard.ai.ui.theme.WarningBgDark
import com.rastaguard.ai.ui.theme.WarningYellow
import com.rastaguard.ai.ui.viewmodel.ReportFilter
import com.rastaguard.ai.ui.viewmodel.ReportsViewModel
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportsScreen(
    viewModel: ReportsViewModel,
    onOpenScanner: () -> Unit,
    onOpenPwdPortal: () -> Unit,
    onOpenRewards: () -> Unit
) {
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var selectedReportId by remember { mutableStateOf<Long?>(null) }
    val selectedReport = state.reports.firstOrNull { it.id == selectedReportId }
    val rowDateFmt = remember { SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault()) }
    val detailDateFmt = remember { SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault()) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MainBackground),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Saved Hazard Reports",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
                        )
                        Text(
                            text = "${state.totalCount} total • ${state.pendingCount} pending • ${state.repairedCount} repaired",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                    OutlinedButton(
                        onClick = onOpenRewards,
                        border = BorderStroke(1.dp, BorderGreen),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Default.CardGiftcard, contentDescription = null, tint = BrightGreenAccent, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Rewards", color = BrightGreenAccent, style = MaterialTheme.typography.labelMedium)
                    }
                }

                OutlinedTextField(
                    value = state.searchQuery,
                    onValueChange = { viewModel.setSearchQuery(it) },
                    placeholder = { Text("Search road, hazard, status, GPS...", color = TextSecondary) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = TextSecondary) },
                    trailingIcon = {
                        if (state.searchQuery.isNotEmpty()) {
                            IconButton(onClick = { viewModel.setSearchQuery("") }) {
                                Icon(Icons.Default.Clear, contentDescription = "Clear search", tint = TextSecondary)
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = CardSurface,
                        unfocusedContainerColor = CardSurface,
                        focusedBorderColor = PrimaryGreen,
                        unfocusedBorderColor = BorderGreen,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = state.filter == ReportFilter.ALL,
                        onClick = { viewModel.setFilter(ReportFilter.ALL) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = GreenLightTint,
                            selectedLabelColor = BrightGreenAccent,
                            containerColor = CardSurface,
                            labelColor = TextSecondary
                        ),
                        label = { Text("All (${state.totalCount})") }
                    )
                    FilterChip(
                        selected = state.filter == ReportFilter.PENDING,
                        onClick = { viewModel.setFilter(ReportFilter.PENDING) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = GreenLightTint,
                            selectedLabelColor = BrightGreenAccent,
                            containerColor = CardSurface,
                            labelColor = TextSecondary
                        ),
                        label = { Text("Pending (${state.pendingCount})") }
                    )
                    FilterChip(
                        selected = state.filter == ReportFilter.REPAIRED,
                        onClick = { viewModel.setFilter(ReportFilter.REPAIRED) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = GreenLightTint,
                            selectedLabelColor = BrightGreenAccent,
                            containerColor = CardSurface,
                            labelColor = TextSecondary
                        ),
                        label = { Text("Repaired (${state.repairedCount})") }
                    )
                }
            }
        }

        if (state.reports.isEmpty()) {
            item {
                CivicCard {
                    Text(
                        text = if (state.totalCount == 0) {
                            "No hazard reports saved yet"
                        } else {
                            "No matching reports found"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = TextPrimary
                    )
                    Text(
                        text = "Detections saved from Live Camera or Gallery are stored offline in SQLite with GPS coordinates and images.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    if (state.totalCount == 0) {
                        Button(
                            onClick = onOpenScanner,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = PrimaryGreen,
                                contentColor = MainBackground
                            ),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Open AI Scanner", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        } else {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = CardSurface,
                    border = BorderStroke(1.dp, BorderGreen),
                    shadowElevation = 2.dp
                ) {
                    Column {
                        state.reports.forEachIndexed { idx, report ->
                            val isNew = report.status == ReportStatus.PENDING.name &&
                                state.newlyDetectedIds.contains(report.id)
                            ReportListRow(
                                report = report,
                                isNewlyDetected = isNew,
                                formattedTime = rowDateFmt.format(Date(report.timestampMillis)),
                                onClick = { selectedReportId = report.id },
                                onToggleStatus = { viewModel.toggleStatus(report) },
                                onShare = { shareReportProof(context, report) },
                                onDelete = { viewModel.deleteReport(report) }
                            )
                            if (idx < state.reports.lastIndex) {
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

    if (selectedReport != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val isNew = selectedReport.status == ReportStatus.PENDING.name &&
            state.newlyDetectedIds.contains(selectedReport.id)
        ModalBottomSheet(
            onDismissRequest = { selectedReportId = null },
            sheetState = sheetState,
            containerColor = CardSurface
        ) {
            ReportDetailSheetContent(
                report = selectedReport,
                isNewlyDetected = isNew,
                formattedTime = detailDateFmt.format(Date(selectedReport.timestampMillis)),
                onToggleStatus = { viewModel.toggleStatus(selectedReport) },
                onShare = { shareReportProof(context, selectedReport) },
                onOpenPwd = {
                    selectedReportId = null
                    onOpenPwdPortal()
                },
                onDelete = {
                    selectedReportId = null
                    viewModel.deleteReport(selectedReport)
                }
            )
        }
    }
}

@Composable
private fun ReportListRow(
    report: PotholeReportEntity,
    isNewlyDetected: Boolean,
    formattedTime: String,
    onClick: () -> Unit,
    onToggleStatus: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit
) {
    val isRepaired = report.status == ReportStatus.REPAIRED.name
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val imgFile = report.imagePath?.let { File(it) }?.takeIf { it.exists() }
            if (imgFile != null) {
                AsyncImage(
                    model = imgFile,
                    contentDescription = "Captured Hazard",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MainBackground)
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MainBackground),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.ImageNotSupported,
                        contentDescription = null,
                        tint = TextSecondary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${report.label} • ${(report.confidence * 100).toInt()}%",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val (label, fg, bg) = when {
                        isRepaired -> Triple("REPAIRED", BrightGreenAccent, SuccessBgDark)
                        isNewlyDetected -> Triple("NEW", WarningYellow, WarningBgDark)
                        else -> Triple("PENDING", DangerRed, DangerBgDark)
                    }
                    StatusPill(text = label, textColor = fg, backgroundColor = bg)
                }
                Text(
                    text = report.roadName,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val gpsLine = if (report.latitude != null && report.longitude != null) {
                    "%.5f, %.5f".format(report.latitude, report.longitude)
                } else {
                    "No GPS lock"
                }
                Text(
                    text = "$gpsLine • $formattedTime",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                    color = BrightGreenAccent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(
                onClick = onToggleStatus,
                border = BorderStroke(1.dp, BorderGreen),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = BrightGreenAccent, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (isRepaired) "Mark Pending" else "Mark Repaired", color = BrightGreenAccent, maxLines = 1)
            }
            IconButton(onClick = onShare) {
                Icon(Icons.Default.Share, contentDescription = "Share Proof", tint = BrightGreenAccent)
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.Delete, contentDescription = "Delete Report", tint = DangerRed)
            }
        }
    }
}

@Composable
private fun ReportDetailSheetContent(
    report: PotholeReportEntity,
    isNewlyDetected: Boolean,
    formattedTime: String,
    onToggleStatus: () -> Unit,
    onShare: () -> Unit,
    onOpenPwd: () -> Unit,
    onDelete: () -> Unit
) {
    val isRepaired = report.status == ReportStatus.REPAIRED.name
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "${report.label} Report #${report.id}",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
                Text(
                    text = formattedTime,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
            val (label, fg, bg) = when {
                isRepaired -> Triple("REPAIRED", BrightGreenAccent, SuccessBgDark)
                isNewlyDetected -> Triple("NEW", WarningYellow, WarningBgDark)
                else -> Triple("PENDING", DangerRed, DangerBgDark)
            }
            StatusPill(text = label, textColor = fg, backgroundColor = bg)
        }

        val imgFile = report.imagePath?.let { File(it) }?.takeIf { it.exists() }
        if (imgFile != null) {
            AsyncImage(
                model = imgFile,
                contentDescription = "Report Image",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(SecondaryBackground)
            )
        }

        DetailRow("AI Confidence", "${(report.confidence * 100).toInt()}% (${report.severity} severity)")
        DetailRow("Detection Source", "${report.detectionSource} (${report.verificationState})")
        DetailRow("Road / Stretch", report.roadName)
        DetailRow(
            "GPS Coordinates",
            if (report.latitude != null && report.longitude != null) {
                "%.6f, %.6f".format(report.latitude, report.longitude)
            } else {
                "Unavailable at capture"
            }
        )
        DetailRow("Capture Mode", report.sourceMode)
        if (report.notes.isNotBlank()) {
            DetailRow("Notes", report.notes)
        }

        HorizontalDivider(thickness = 1.dp, color = BorderGreen)

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = onToggleStatus,
                colors = ButtonDefaults.buttonColors(
                    containerColor = PrimaryGreen,
                    contentColor = MainBackground
                ),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = if (isRepaired) "Mark Pending" else "Mark Repaired",
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }
            OutlinedButton(
                onClick = onOpenPwd,
                border = BorderStroke(1.dp, BorderGreen),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Default.AccountBalance, contentDescription = null, tint = BrightGreenAccent, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("PWD Portal", color = BrightGreenAccent, maxLines = 1)
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = onShare,
                border = BorderStroke(1.dp, BorderGreen),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Default.Share, contentDescription = null, tint = BrightGreenAccent, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Share Proof", color = BrightGreenAccent)
            }
            OutlinedButton(
                onClick = onDelete,
                border = BorderStroke(1.dp, DangerRed.copy(alpha = 0.5f)),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Default.Delete, contentDescription = null, tint = DangerRed, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Delete", color = DangerRed)
            }
        }

        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = label, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
            color = TextPrimary
        )
    }
}

private fun shareReportProof(context: Context, report: PotholeReportEntity) {
    val gps = if (report.latitude != null && report.longitude != null) {
        "%.6f, %.6f".format(report.latitude, report.longitude)
    } else {
        "GPS Unavailable"
    }
    val shareText = "RASTA GUARD AI Report #${report.id}\n" +
        "${report.label} (${(report.confidence * 100).toInt()}% confidence, ${report.severity})\n" +
        "Road: ${report.roadName}\nGPS: $gps\nStatus: ${report.status}"
    val sendIntent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, shareText)
    }
    context.startActivity(Intent.createChooser(sendIntent, "Share Pothole Proof"))
}
