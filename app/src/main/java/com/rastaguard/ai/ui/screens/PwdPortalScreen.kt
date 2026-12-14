package com.rastaguard.ai.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rastaguard.ai.data.local.ReportStatus
import com.rastaguard.ai.ui.components.CivicCard
import com.rastaguard.ai.ui.components.StatusPill
import com.rastaguard.ai.ui.theme.BorderGreen
import com.rastaguard.ai.ui.theme.BrightGreenAccent
import com.rastaguard.ai.ui.theme.DangerBgDark
import com.rastaguard.ai.ui.theme.DangerRed
import com.rastaguard.ai.ui.theme.GreenLightTint
import com.rastaguard.ai.ui.theme.MainBackground
import com.rastaguard.ai.ui.theme.PrimaryGreen
import com.rastaguard.ai.ui.theme.SecondaryBackground
import com.rastaguard.ai.ui.theme.SuccessBgDark
import com.rastaguard.ai.ui.theme.TextPrimary
import com.rastaguard.ai.ui.theme.TextSecondary
import com.rastaguard.ai.ui.viewmodel.PwdPortalViewModel

@Composable
fun PwdPortalScreen(
    viewModel: PwdPortalViewModel
) {
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var urlDraft by remember(state.configuredUrl) { mutableStateOf(state.configuredUrl) }
    var selectedIdx by remember { mutableIntStateOf(0) }

    LaunchedEffect(state.configuredUrl) {
        urlDraft = state.configuredUrl
    }

    val reportsForProof = remember(state.pendingReports, state.latestReport) {
        if (state.pendingReports.isNotEmpty()) state.pendingReports
        else listOfNotNull(state.latestReport)
    }
    val activeReport = reportsForProof.getOrNull(selectedIdx.coerceIn(0, (reportsForProof.size - 1).coerceAtLeast(0)))

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MainBackground)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Primary Official Service Access
        CivicCard {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(GreenLightTint),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.AccountBalance,
                        contentDescription = null,
                        tint = PrimaryGreen,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Official PWD & Grievance Portal",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                    Text(
                        text = "Public Works / CPGRAMS External Submission",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }

            Text(
                text = "Opens the configured official government grievance portal directly in your browser. Attach your copied GPS coordinates and hazard image on the portal form.",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )

            Button(
                onClick = { launchExternalPortal(context, urlDraft) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = PrimaryGreen,
                    contentColor = MainBackground
                ),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Icon(Icons.Default.OpenInBrowser, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Open Official PWD Portal", fontWeight = FontWeight.Bold)
            }
        }

        // GPS Proof & Report Evidence
        CivicCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "GPS & Report Evidence",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = TextPrimary
                )
                if (reportsForProof.size > 1) {
                    OutlinedButton(
                        onClick = { selectedIdx = (selectedIdx + 1) % reportsForProof.size },
                        border = BorderStroke(1.dp, BorderGreen),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text("Next (${selectedIdx + 1}/${reportsForProof.size})", color = BrightGreenAccent)
                    }
                }
            }

            if (activeReport == null) {
                Text(
                    text = "No verified reports available yet. Simulated demo markers and unconfirmed sensor alerts are excluded from PWD submissions.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            } else {
                val summary = viewModel.formatProofSummary(activeReport)
                val isRepaired = activeReport.status == ReportStatus.REPAIRED.name
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${activeReport.label} • ${(activeReport.confidence * 100).toInt()}%",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = TextPrimary
                    )
                    StatusPill(
                        text = activeReport.status,
                        textColor = if (isRepaired) BrightGreenAccent else DangerRed,
                        backgroundColor = if (isRepaired) SuccessBgDark else DangerBgDark
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(SecondaryBackground)
                        .padding(12.dp)
                ) {
                    Text(
                        text = summary,
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                        color = TextPrimary
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            clipboard.setPrimaryClip(ClipData.newPlainText("Pothole Proof", summary))
                            Toast.makeText(context, "GPS proof copied to clipboard", Toast.LENGTH_SHORT).show()
                        },
                        border = BorderStroke(1.dp, BorderGreen),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, tint = BrightGreenAccent, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Copy Details", color = BrightGreenAccent, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = {
                            val share = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, summary)
                            }
                            context.startActivity(Intent.createChooser(share, "Share Pothole Proof"))
                        },
                        border = BorderStroke(1.dp, BorderGreen),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, tint = BrightGreenAccent, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Share Proof", color = BrightGreenAccent, maxLines = 1)
                    }
                }
            }
        }

        // Portal URL Configuration
        CivicCard {
            Text(
                text = "Portal Address Configuration",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = TextPrimary
            )
            OutlinedTextField(
                value = urlDraft,
                onValueChange = { urlDraft = it },
                label = { Text("Official Portal URL") },
                singleLine = true,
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        viewModel.updatePortalUrl(urlDraft)
                        Toast.makeText(context, "Portal URL saved", Toast.LENGTH_SHORT).show()
                    },
                    border = BorderStroke(1.dp, BorderGreen),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.Save, contentDescription = null, tint = BrightGreenAccent, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Save URL", color = BrightGreenAccent, maxLines = 1)
                }
                OutlinedButton(
                    onClick = { viewModel.resetPortalUrl() },
                    border = BorderStroke(1.dp, BorderGreen),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.Restore, contentDescription = null, tint = BrightGreenAccent, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Reset Default", color = BrightGreenAccent, maxLines = 1)
                }
            }
        }

        // Complaint Submission Steps
        CivicCard {
            Text(
                text = "Submission Steps",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = TextPrimary
            )
            SubmissionStep("1", "Copy GPS & Hazard Details above before opening the external portal.")
            HorizontalDivider(thickness = 1.dp, color = BorderGreen)
            SubmissionStep("2", "Tap Open Official PWD Portal to launch the government form.")
            HorizontalDivider(thickness = 1.dp, color = BorderGreen)
            SubmissionStep("3", "Paste GPS coordinates and stretch location into the grievance description.")
        }
    }
}

@Composable
private fun SubmissionStep(stepNumber: String, description: String) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = stepNumber,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = BrightGreenAccent
        )
        Text(
            text = description,
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary
        )
    }
}

private fun launchExternalPortal(context: Context, rawUrl: String) {
    val trimmed = rawUrl.trim()
    val validUri = runCatching {
        val normalized = if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
            trimmed
        } else {
            "https://$trimmed"
        }
        Uri.parse(normalized)
    }.getOrNull()

    if (validUri == null || validUri.host.isNullOrBlank()) {
        Toast.makeText(context, "Enter a valid http/https portal URL", Toast.LENGTH_SHORT).show()
        return
    }

    runCatching {
        CustomTabsIntent.Builder().build().launchUrl(context, validUri)
    }.onFailure {
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, validUri))
        }.onFailure {
            Toast.makeText(context, "No browser found to open URL", Toast.LENGTH_SHORT).show()
        }
    }
}
