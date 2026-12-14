package com.rastaguard.ai.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.rastaguard.ai.data.local.DetectionSource
import com.rastaguard.ai.data.local.HazardVerificationState
import com.rastaguard.ai.sensors.UnifiedHazardWarning
import com.rastaguard.ai.ui.theme.BrightGreenAccent
import com.rastaguard.ai.ui.theme.CardSurface
import com.rastaguard.ai.ui.theme.DangerBgDark
import com.rastaguard.ai.ui.theme.DangerRed
import com.rastaguard.ai.ui.theme.ElevatedSurface
import com.rastaguard.ai.ui.theme.MainBackground
import com.rastaguard.ai.ui.theme.PrimaryGreen
import com.rastaguard.ai.ui.theme.SuccessBgDark
import com.rastaguard.ai.ui.theme.TextPrimary
import com.rastaguard.ai.ui.theme.TextSecondary
import com.rastaguard.ai.ui.theme.WarningBgDark
import com.rastaguard.ai.ui.theme.WarningYellow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun PotholeWarningComponent(
    warning: UnifiedHazardWarning?,
    onConfirmSensorHazard: ((UnifiedHazardWarning) -> Unit)? = null,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val timeFmt = remember { SimpleDateFormat("HH:mm:ss", Locale.getDefault()) }

    AnimatedVisibility(
        visible = warning != null,
        enter = fadeIn() + slideInVertically { -it / 2 },
        exit = fadeOut() + slideOutVertically { -it / 2 },
        modifier = modifier
    ) {
        if (warning != null) {
            val isSensorOnly = warning.source == DetectionSource.VIBRATION_SENSOR &&
                warning.verificationState == HazardVerificationState.SENSOR_POSSIBLE
            val accent = when {
                warning.isConfirmedSaved -> PrimaryGreen
                isSensorOnly -> WarningYellow
                else -> DangerRed
            }
            val bgColor = when {
                warning.isConfirmedSaved -> CardSurface
                isSensorOnly -> WarningBgDark
                else -> DangerBgDark
            }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = bgColor.copy(alpha = 0.96f),
                border = BorderStroke(1.2.dp, accent),
                shadowElevation = 6.dp
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = if (warning.isConfirmedSaved) Icons.Default.CheckCircle else Icons.Default.Warning,
                                contentDescription = "Pothole Warning",
                                tint = accent,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = warning.title,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = accent
                            )
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.size(26.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Dismiss Warning",
                                tint = TextSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val sourceLabel = when (warning.source) {
                            DetectionSource.AI_CAMERA -> "Source: AI Camera"
                            DetectionSource.VIBRATION_SENSOR -> "Source: Vibration Sensor"
                            DetectionSource.BOTH -> "Source: AI + Sensor (Both)"
                        }
                        StatusPill(
                            text = sourceLabel,
                            textColor = BrightGreenAccent,
                            backgroundColor = ElevatedSurface
                        )
                        if (isSensorOnly) {
                            StatusPill(
                                text = "Possible Pothole",
                                textColor = WarningYellow,
                                backgroundColor = WarningBgDark
                            )
                        } else if (warning.isConfirmedSaved) {
                            StatusPill(
                                text = "Confirmed & Saved",
                                textColor = BrightGreenAccent,
                                backgroundColor = SuccessBgDark
                            )
                        }
                    }

                    val metricParts = buildList {
                        warning.confidence?.let { add("AI Conf: ${(it * 100).toInt()}%") }
                        warning.impactIntensity?.let {
                            val peak = warning.peakAccelMps2?.let { a -> " • %.1f m/s²".format(a) } ?: ""
                            add("Impact: ${(it * 100).toInt()}%$peak")
                        }
                        add(timeFmt.format(Date(warning.timestampMillis)))
                    }
                    Text(
                        text = metricParts.joinToString("  •  "),
                        style = MaterialTheme.typography.labelSmall,
                        color = TextPrimary
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val gpsText = if (warning.latitude != null && warning.longitude != null) {
                            "GPS: %.5f, %.5f".format(warning.latitude, warning.longitude)
                        } else {
                            "GPS: Unavailable"
                        }
                        Text(
                            text = gpsText,
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                            color = TextSecondary
                        )

                        if (isSensorOnly && onConfirmSensorHazard != null) {
                            Button(
                                onClick = { onConfirmSensorHazard(warning) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = PrimaryGreen,
                                    contentColor = MainBackground
                                ),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Confirm Pothole", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}
