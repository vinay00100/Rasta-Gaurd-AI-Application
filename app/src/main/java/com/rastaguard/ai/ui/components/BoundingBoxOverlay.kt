package com.rastaguard.ai.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rastaguard.ai.data.model.DetectionBox
import com.rastaguard.ai.ui.theme.BoundingBoxYellow
import com.rastaguard.ai.ui.theme.MainBackground
import kotlin.math.max
import kotlin.math.min

/**
 * Renders yellow AI bounding boxes (#FACC15) and confidence labels aligned precisely to either:
 * - centerCrop = true (CameraX PreviewView FILL_CENTER)
 * - centerCrop = false (Gallery Image ContentScale.Fit)
 */
@Composable
fun BoundingBoxOverlay(
    detections: List<DetectionBox>,
    sourceWidth: Int,
    sourceHeight: Int,
    centerCrop: Boolean,
    modifier: Modifier = Modifier
) {
    val textMeasurer = rememberTextMeasurer()

    Canvas(modifier = modifier) {
        if (detections.isEmpty() || sourceWidth <= 0 || sourceHeight <= 0) return@Canvas

        val canvasW = size.width
        val canvasH = size.height
        val srcW = sourceWidth.toFloat()
        val srcH = sourceHeight.toFloat()

        val scale = if (centerCrop) {
            max(canvasW / srcW, canvasH / srcH)
        } else {
            min(canvasW / srcW, canvasH / srcH)
        }

        val renderedW = srcW * scale
        val renderedH = srcH * scale
        val offsetX = (canvasW - renderedW) / 2f
        val offsetY = (canvasH - renderedH) / 2f

        val strokePx = 3.dp.toPx()
        val cornerPx = 8.dp.toPx()

        for (box in detections) {
            val left = offsetX + box.left * renderedW
            val top = offsetY + box.top * renderedH
            val right = offsetX + box.right * renderedW
            val bottom = offsetY + box.bottom * renderedH
            val rectW = (right - left).coerceAtLeast(4f)
            val rectH = (bottom - top).coerceAtLeast(4f)

            drawRoundRect(
                color = BoundingBoxYellow.copy(alpha = 0.14f),
                topLeft = Offset(left, top),
                size = Size(rectW, rectH),
                cornerRadius = CornerRadius(cornerPx, cornerPx)
            )
            drawRoundRect(
                color = BoundingBoxYellow,
                topLeft = Offset(left, top),
                size = Size(rectW, rectH),
                cornerRadius = CornerRadius(cornerPx, cornerPx),
                style = Stroke(width = strokePx)
            )

            val labelText = "${box.label} ${(box.confidence * 100).toInt()}%"
            val layout = textMeasurer.measure(
                text = labelText,
                style = TextStyle(
                    color = MainBackground,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            )
            val padH = 6.dp.toPx()
            val padV = 3.dp.toPx()
            val badgeW = layout.size.width + padH * 2
            val badgeH = layout.size.height + padV * 2
            val badgeX = left.coerceIn(0f, (canvasW - badgeW).coerceAtLeast(0f))
            val badgeY = if (top - badgeH >= 0f) top - badgeH else top

            drawRoundRect(
                color = BoundingBoxYellow,
                topLeft = Offset(badgeX, badgeY),
                size = Size(badgeW, badgeH),
                cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
            )
            drawText(
                textLayoutResult = layout,
                topLeft = Offset(badgeX + padH, badgeY + padV)
            )
        }
    }
}
