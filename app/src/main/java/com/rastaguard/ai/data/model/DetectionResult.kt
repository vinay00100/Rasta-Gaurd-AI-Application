package com.rastaguard.ai.data.model

import com.rastaguard.ai.data.local.HazardSeverity

data class DetectionBox(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
    val confidence: Float,
    val classId: Int,
    val label: String,
    val severity: HazardSeverity
)

data class InferenceFrameResult(
    val detections: List<DetectionBox> = emptyList(),
    val inferenceTimeMs: Long = 0L,
    val modelInputWidth: Int = 320,
    val modelInputHeight: Int = 320,
    val sourceWidth: Int = 0,
    val sourceHeight: Int = 0
)
