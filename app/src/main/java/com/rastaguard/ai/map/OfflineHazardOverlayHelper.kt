package com.rastaguard.ai.map

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import com.rastaguard.ai.data.local.PotholeReportEntity
import com.rastaguard.ai.data.model.HazardTarget
import org.mapsforge.core.graphics.GraphicFactory
import org.mapsforge.core.graphics.Style
import org.mapsforge.core.model.LatLong
import org.mapsforge.core.model.Point
import org.mapsforge.map.android.graphics.AndroidBitmap
import org.mapsforge.map.android.graphics.AndroidGraphicFactory
import org.mapsforge.map.layer.overlay.Marker
import kotlin.math.max

sealed interface MapMarkerSelection {
    data class RealReport(val report: PotholeReportEntity) : MapMarkerSelection
    data class SimulatedHazard(val target: HazardTarget) : MapMarkerSelection
}

enum class HazardMarkerKind {
    PENDING_RED,
    REPAIRED_GREEN,
    NEWLY_DETECTED_YELLOW,
    SIMULATED_AMBER
}

class TappablePinMarker(
    latLong: LatLong,
    private val pinBitmap: org.mapsforge.core.graphics.Bitmap,
    verticalOffsetPx: Int,
    private val onTapAction: () -> Unit
) : Marker(latLong, pinBitmap, 0, verticalOffsetPx) {

    override fun onTap(tapLatLong: LatLong, layerXY: Point, tapXY: Point): Boolean {
        val centerX = layerXY.x
        val centerY = layerXY.y + verticalOffset
        val dx = tapXY.x - centerX
        val dy = tapXY.y - centerY
        val hitRadius = max(pinBitmap.width.toDouble() * 0.75, 52.0)
        if (dx * dx + dy * dy <= hitRadius * hitRadius) {
            onTapAction()
            return true
        }
        return false
    }
}

object MapOverlayFactory {

    fun createPinBitmap(
        density: Float,
        fillArgb: Int,
        badgeChar: String? = null
    ): org.mapsforge.core.graphics.Bitmap {
        val sizePx = (34f * density).toInt().coerceAtLeast(64)
        val bmp = Bitmap.createBitmap(sizePx, (sizePx * 1.25f).toInt(), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        val cx = sizePx / 2f
        val radius = sizePx * 0.36f
        val cy = radius + sizePx * 0.08f
        val tipY = bmp.height - sizePx * 0.06f

        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x55000000
            style = Paint.Style.FILL
        }
        canvas.drawOval(cx - radius * 0.45f, tipY - 4f, cx + radius * 0.45f, tipY + 3f, shadowPaint)

        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = fillArgb
            style = Paint.Style.FILL
        }
        val pointerPath = Path().apply {
            moveTo(cx - radius * 0.78f, cy + radius * 0.4f)
            lineTo(cx, tipY)
            lineTo(cx + radius * 0.78f, cy + radius * 0.4f)
            close()
        }
        canvas.drawPath(pointerPath, fillPaint)
        canvas.drawCircle(cx, cy, radius, fillPaint)

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFFFFFF.toInt()
            style = Paint.Style.STROKE
            strokeWidth = max(3f, 2f * density)
        }
        canvas.drawCircle(cx, cy, radius, borderPaint)

        if (!badgeChar.isNullOrEmpty()) {
            val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFF172B3A.toInt()
                textSize = radius * 1.05f
                textAlign = Paint.Align.CENTER
                isFakeBoldText = true
            }
            val fm = textPaint.fontMetrics
            val textY = cy - (fm.ascent + fm.descent) / 2f
            canvas.drawText(badgeChar, cx, textY, textPaint)
        } else {
            val innerDot = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFFFFFFFF.toInt()
                style = Paint.Style.FILL
            }
            canvas.drawCircle(cx, cy, radius * 0.35f, innerDot)
        }

        return AndroidBitmap(bmp)
    }

    /**
     * Distinct rounded-diamond DEMO DATA marker so preloaded NH52 presentation hazards remain
     * immediately distinguishable from real citizen-reported pins on the offline map.
     */
    fun createDemoCorridorPinBitmap(
        density: Float,
        fillArgb: Int
    ): org.mapsforge.core.graphics.Bitmap {
        val sizePx = (30f * density).toInt().coerceAtLeast(56)
        val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val cx = sizePx / 2f
        val cy = sizePx / 2f
        val r = sizePx * 0.40f

        val diamond = Path().apply {
            moveTo(cx, cy - r)
            lineTo(cx + r, cy)
            lineTo(cx, cy + r)
            lineTo(cx - r, cy)
            close()
        }
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = fillArgb
            style = Paint.Style.FILL
        }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF080D0A.toInt()
            style = Paint.Style.STROKE
            strokeWidth = max(3f, 2.2f * density)
        }
        canvas.drawPath(diamond, fillPaint)
        canvas.drawPath(diamond, borderPaint)

        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFF5F7F5.toInt()
            textSize = r * 0.92f
            textAlign = Paint.Align.CENTER
            isFakeBoldText = true
        }
        val fm = textPaint.fontMetrics
        canvas.drawText("D", cx, cy - (fm.ascent + fm.descent) / 2f, textPaint)
        return AndroidBitmap(bmp)
    }

    fun strokePaint(argb: Int, strokeWidthPx: Float): org.mapsforge.core.graphics.Paint {
        val gf: GraphicFactory = AndroidGraphicFactory.INSTANCE
        return gf.createPaint().apply {
            color = argb
            strokeWidth = strokeWidthPx
            setStyle(Style.STROKE)
        }
    }

    fun fillPaint(argb: Int): org.mapsforge.core.graphics.Paint {
        val gf: GraphicFactory = AndroidGraphicFactory.INSTANCE
        return gf.createPaint().apply {
            color = argb
            setStyle(Style.FILL)
        }
    }
}
