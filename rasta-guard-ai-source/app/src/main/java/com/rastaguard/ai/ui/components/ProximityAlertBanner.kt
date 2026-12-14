package com.rastaguard.ai.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.rastaguard.ai.data.model.HazardProximityState
import com.rastaguard.ai.ui.theme.DangerBg
import com.rastaguard.ai.ui.theme.DangerRed
import com.rastaguard.ai.ui.theme.TextPrimary
import com.rastaguard.ai.ui.theme.WarningBg
import com.rastaguard.ai.ui.theme.WarningOrange
import kotlin.math.roundToInt

@Composable
fun ProximityAlertBanner(
    proximityState: HazardProximityState,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = proximityState.isWithinAlertRadius && proximityState.nearestHazard != null,
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically(),
        modifier = modifier
    ) {
        val dist = proximityState.distanceMeters?.roundToInt() ?: 0
        val isSim = proximityState.isDemoMode
        val isCritical = dist <= 50
        val bg = if (isCritical) DangerBg else WarningBg
        val accent = if (isCritical) DangerRed else WarningOrange

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(10.dp),
            color = bg,
            border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
            shadowElevation = 3.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Warning,
                    contentDescription = "Hazard Warning",
                    tint = accent,
                    modifier = Modifier.size(24.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isSim) {
                            "NH52 DEMO • Pothole $dist m ahead — Slow down"
                        } else {
                            "Pothole $dist m ahead — Slow down"
                        },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = accent
                    )
                    Text(
                        text = proximityState.nearestHazard?.label ?: "Road hazard within alert radius",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextPrimary,
                        maxLines = 1
                    )
                }
            }
        }
    }
}
