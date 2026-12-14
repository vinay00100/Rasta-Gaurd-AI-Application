package com.rastaguard.ai.ai

import com.rastaguard.ai.data.local.HazardSeverity
import com.rastaguard.ai.data.model.DetectionBox
import kotlin.math.max
import kotlin.math.min

data class LetterboxTransform(
    val inputWidth: Int,
    val inputHeight: Int,
    val sourceWidth: Int,
    val sourceHeight: Int,
    val scale: Float,
    val padX: Float,
    val padY: Float
) {
    companion object {
        fun create(
            sourceWidth: Int,
            sourceHeight: Int,
            inputWidth: Int,
            inputHeight: Int
        ): LetterboxTransform {
            val safeW = max(1, sourceWidth)
            val safeH = max(1, sourceHeight)
            val scale = min(inputWidth.toFloat() / safeW, inputHeight.toFloat() / safeH)
            val resizedW = safeW * scale
            val resizedH = safeH * scale
            val padX = (inputWidth - resizedW) / 2f
            val padY = (inputHeight - resizedH) / 2f
            return LetterboxTransform(
                inputWidth = inputWidth,
                inputHeight = inputHeight,
                sourceWidth = safeW,
                sourceHeight = safeH,
                scale = scale,
                padX = padX,
                padY = padY
            )
        }
    }
}

/**
 * Pure Kotlin YOLO11/YOLOv8 TFLite output decoder + coordinate un-letterboxing + IoU NMS.
 * Supports Ultralytics Detect head outputs shaped [1, 4 + numClasses, numAnchors] (channel-first)
 * or [1, numAnchors, 4 + numClasses] (anchor-first), with normalized [0..1] or pixel coordinates.
 */
object YoloPostProcessor {

    val DEFAULT_LABELS = listOf("Pothole", "Sewage-Manhole")

    fun decode(
        flatOutput: FloatArray,
        dim1: Int,
        dim2: Int,
        transform: LetterboxTransform,
        confidenceThreshold: Float,
        iouThreshold: Float = 0.45f,
        maxDetections: Int = 20,
        labels: List<String> = DEFAULT_LABELS
    ): List<DetectionBox> {
        if (dim1 <= 0 || dim2 <= 0 || flatOutput.size < dim1 * dim2) return emptyList()

        val expectedChannels = 4 + labels.size
        val channelFirst = when {
            dim1 == expectedChannels && dim2 != expectedChannels -> true
            dim2 == expectedChannels && dim1 != expectedChannels -> false
            else -> dim1 < dim2 && dim1 >= 5
        }
        val channels = if (channelFirst) dim1 else dim2
        val anchors = if (channelFirst) dim2 else dim1
        val numClasses = channels - 4
        if (numClasses <= 0) return emptyList()

        fun at(anchorIdx: Int, channelIdx: Int): Float {
            return if (channelFirst) {
                flatOutput[channelIdx * anchors + anchorIdx]
            } else {
                flatOutput[anchorIdx * channels + channelIdx]
            }
        }

        // Detect whether box coordinates are normalized [0..1] or input-pixel [0..inputW/H]
        var maxCoordObserved = 0f
        val sampleCount = min(anchors, 64)
        for (i in 0 until sampleCount) {
            maxCoordObserved = max(maxCoordObserved, max(at(i, 2), at(i, 3)))
        }
        val coordsAreNormalized = maxCoordObserved <= 1.5f

        val candidates = ArrayList<DetectionBox>()
        for (a in 0 until anchors) {
            var bestClass = -1
            var bestScore = 0f
            for (c in 0 until numClasses) {
                val score = at(a, 4 + c)
                if (score > bestScore) {
                    bestScore = score
                    bestClass = c
                }
            }
            if (bestClass < 0 || bestScore < confidenceThreshold) continue

            val cxRaw = at(a, 0)
            val cyRaw = at(a, 1)
            val wRaw = at(a, 2)
            val hRaw = at(a, 3)

            val cxInput = if (coordsAreNormalized) cxRaw * transform.inputWidth else cxRaw
            val cyInput = if (coordsAreNormalized) cyRaw * transform.inputHeight else cyRaw
            val wInput = if (coordsAreNormalized) wRaw * transform.inputWidth else wRaw
            val hInput = if (coordsAreNormalized) hRaw * transform.inputHeight else hRaw

            val x1Input = cxInput - wInput / 2f
            val y1Input = cyInput - hInput / 2f
            val x2Input = cxInput + wInput / 2f
            val y2Input = cyInput + hInput / 2f

            // Map from letterboxed model input space back to normalized [0..1] source image space
            val x1Src = ((x1Input - transform.padX) / transform.scale) / transform.sourceWidth
            val y1Src = ((y1Input - transform.padY) / transform.scale) / transform.sourceHeight
            val x2Src = ((x2Input - transform.padX) / transform.scale) / transform.sourceWidth
            val y2Src = ((y2Input - transform.padY) / transform.scale) / transform.sourceHeight

            val left = x1Src.coerceIn(0f, 1f)
            val top = y1Src.coerceIn(0f, 1f)
            val right = x2Src.coerceIn(0f, 1f)
            val bottom = y2Src.coerceIn(0f, 1f)

            if (right - left <= 0.005f || bottom - top <= 0.005f) continue

            val area = (right - left) * (bottom - top)
            val severity = classifySeverity(bestScore, area)
            val label = labels.getOrElse(bestClass) { "Hazard #$bestClass" }

            candidates.add(
                DetectionBox(
                    left = left,
                    top = top,
                    right = right,
                    bottom = bottom,
                    confidence = bestScore.coerceIn(0f, 1f),
                    classId = bestClass,
                    label = label,
                    severity = severity
                )
            )
        }

        return nonMaxSuppression(candidates, iouThreshold, maxDetections)
    }

    fun classifySeverity(confidence: Float, normalizedArea: Float): HazardSeverity {
        return when {
            normalizedArea >= 0.06f || (confidence >= 0.72f && normalizedArea >= 0.025f) -> HazardSeverity.HIGH
            normalizedArea >= 0.015f || confidence >= 0.55f -> HazardSeverity.MEDIUM
            else -> HazardSeverity.LOW
        }
    }

    fun nonMaxSuppression(
        boxes: List<DetectionBox>,
        iouThreshold: Float,
        maxDetections: Int
    ): List<DetectionBox> {
        if (boxes.isEmpty()) return emptyList()
        val sorted = boxes.sortedByDescending { it.confidence }
        val selected = ArrayList<DetectionBox>(min(sorted.size, maxDetections))

        for (candidate in sorted) {
            var suppressed = false
            for (kept in selected) {
                if (kept.classId == candidate.classId && iou(kept, candidate) > iouThreshold) {
                    suppressed = true
                    break
                }
            }
            if (!suppressed) {
                selected.add(candidate)
                if (selected.size >= maxDetections) break
            }
        }
        return selected
    }

    fun iou(a: DetectionBox, b: DetectionBox): Float {
        val interLeft = max(a.left, b.left)
        val interTop = max(a.top, b.top)
        val interRight = min(a.right, b.right)
        val interBottom = min(a.bottom, b.bottom)
        val interW = max(0f, interRight - interLeft)
        val interH = max(0f, interBottom - interTop)
        val interArea = interW * interH
        if (interArea <= 0f) return 0f
        val areaA = (a.right - a.left) * (a.bottom - a.top)
        val areaB = (b.right - b.left) * (b.bottom - b.top)
        val unionArea = areaA + areaB - interArea
        return if (unionArea <= 0f) 0f else interArea / unionArea
    }
}
