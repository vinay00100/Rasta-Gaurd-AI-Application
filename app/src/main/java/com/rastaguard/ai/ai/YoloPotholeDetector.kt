package com.rastaguard.ai.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.os.SystemClock
import androidx.camera.core.ImageProxy
import com.rastaguard.ai.data.model.InferenceFrameResult
import org.tensorflow.lite.Interpreter
import org.tensorflow.lite.nnapi.NnApiDelegate
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.MappedByteBuffer
import java.nio.channels.FileChannel

/**
 * LiteRT / TFLite YOLO11n pothole & manhole detector optimized for ordinary Android phones.
 * Uses reusable pre-allocated input/output buffers and dynamic NCHW/NHWC tensor inspection.
 */
class YoloPotholeDetector(
    private val context: Context,
    private val modelAssetPath: String = "pothole2v.tflite"
) {
    private val lock = Any()
    private var interpreter: Interpreter? = null
    private var nnApiDelegate: NnApiDelegate? = null

    private var currentThreads = -1
    private var currentUseNnapi = false

    private var inputIsNchw = true
    private var inputWidth = 320
    private var inputHeight = 320
    private var outDim1 = 6
    private var outDim2 = 2100

    private lateinit var inputBuffer: ByteBuffer
    private lateinit var pixelBuffer: IntArray
    private lateinit var outputFloatFlat: FloatArray
    private lateinit var outputBuffer: ByteBuffer
    private lateinit var letterboxBitmap: Bitmap
    private lateinit var letterboxCanvas: Canvas

    private val drawPaint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val nightPaint = Paint(Paint.FILTER_BITMAP_FLAG).apply {
        // Gentle brightness + contrast gain for low-light road scanning
        val cm = ColorMatrix(
            floatArrayOf(
                1.35f, 0f, 0f, 0f, 18f,
                0f, 1.35f, 0f, 0f, 18f,
                0f, 0f, 1.35f, 0f, 18f,
                0f, 0f, 0f, 1f, 0f
            )
        )
        colorFilter = ColorMatrixColorFilter(cm)
    }

    fun ensureInitialized(cpuThreads: Int, useNnapi: Boolean) {
        synchronized(lock) {
            if (interpreter != null && currentThreads == cpuThreads && currentUseNnapi == useNnapi) {
                return
            }
            closeLocked()

            val modelBuffer = loadModelFile(modelAssetPath)
            val options = Interpreter.Options().apply {
                setNumThreads(cpuThreads.coerceIn(1, 4))
                setUseXNNPACK(true)
                if (useNnapi) {
                    runCatching {
                        val delegate = NnApiDelegate()
                        addDelegate(delegate)
                        nnApiDelegate = delegate
                    }
                }
            }

            val interp = try {
                Interpreter(modelBuffer, options)
            } catch (_: Throwable) {
                // Fallback gracefully to CPU/XNNPACK if NNAPI delegate fails on device
                nnApiDelegate?.close()
                nnApiDelegate = null
                Interpreter(
                    modelBuffer,
                    Interpreter.Options().apply {
                        setNumThreads(cpuThreads.coerceIn(1, 4))
                        setUseXNNPACK(true)
                    }
                )
            }

            val inShape = interp.getInputTensor(0).shape() // e.g., [1, 3, 320, 320] or [1, 320, 320, 3]
            if (inShape.size == 4 && inShape[1] == 3) {
                inputIsNchw = true
                inputHeight = inShape[2]
                inputWidth = inShape[3]
            } else if (inShape.size == 4 && inShape[3] == 3) {
                inputIsNchw = false
                inputHeight = inShape[1]
                inputWidth = inShape[2]
            }

            val outShape = interp.getOutputTensor(0).shape() // e.g., [1, 6, 2100]
            outDim1 = outShape.getOrElse(1) { 6 }
            outDim2 = outShape.getOrElse(2) { 2100 }

            val inputFloats = 3 * inputWidth * inputHeight
            inputBuffer = ByteBuffer.allocateDirect(inputFloats * 4).order(ByteOrder.nativeOrder())
            pixelBuffer = IntArray(inputWidth * inputHeight)

            val outputFloats = outDim1 * outDim2
            outputFloatFlat = FloatArray(outputFloats)
            outputBuffer = ByteBuffer.allocateDirect(outputFloats * 4).order(ByteOrder.nativeOrder())

            letterboxBitmap = Bitmap.createBitmap(inputWidth, inputHeight, Bitmap.Config.ARGB_8888)
            letterboxCanvas = Canvas(letterboxBitmap)

            interpreter = interp
            currentThreads = cpuThreads
            currentUseNnapi = useNnapi
        }
    }

    fun detectBitmap(
        bitmap: Bitmap,
        confidenceThreshold: Float,
        nightEnhance: Boolean,
        cpuThreads: Int = 2,
        useNnapi: Boolean = false
    ): InferenceFrameResult {
        synchronized(lock) {
            ensureInitialized(cpuThreads, useNnapi)
            val interp = interpreter ?: return InferenceFrameResult()

            val t0 = SystemClock.elapsedRealtime()
            val transform = LetterboxTransform.create(
                sourceWidth = bitmap.width,
                sourceHeight = bitmap.height,
                inputWidth = inputWidth,
                inputHeight = inputHeight
            )

            // Letterbox draw onto reusable 320x320 bitmap with YOLO gray (114, 114, 114)
            letterboxCanvas.drawColor(Color.rgb(114, 114, 114))
            val matrix = Matrix().apply {
                postScale(transform.scale, transform.scale)
                postTranslate(transform.padX, transform.padY)
            }
            letterboxCanvas.drawBitmap(
                bitmap,
                matrix,
                if (nightEnhance) nightPaint else drawPaint
            )

            fillInputBufferFromLetterbox()

            outputBuffer.rewind()
            interp.run(inputBuffer, outputBuffer)
            outputBuffer.rewind()
            outputBuffer.asFloatBuffer().get(outputFloatFlat)

            val detections = YoloPostProcessor.decode(
                flatOutput = outputFloatFlat,
                dim1 = outDim1,
                dim2 = outDim2,
                transform = transform,
                confidenceThreshold = confidenceThreshold
            )
            val elapsed = SystemClock.elapsedRealtime() - t0

            return InferenceFrameResult(
                detections = detections,
                inferenceTimeMs = elapsed,
                modelInputWidth = inputWidth,
                modelInputHeight = inputHeight,
                sourceWidth = bitmap.width,
                sourceHeight = bitmap.height
            )
        }
    }

    fun imageProxyToUprightBitmap(imageProxy: ImageProxy): Bitmap {
        val raw = imageProxy.toBitmap()
        val rotation = imageProxy.imageInfo.rotationDegrees
        if (rotation == 0) return raw
        val matrix = Matrix().apply { postRotate(rotation.toFloat()) }
        val rotated = Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true)
        if (rotated !== raw) raw.recycle()
        return rotated
    }

    private fun fillInputBufferFromLetterbox() {
        letterboxBitmap.getPixels(pixelBuffer, 0, inputWidth, 0, 0, inputWidth, inputHeight)
        inputBuffer.rewind()
        val floatView = inputBuffer.asFloatBuffer()
        val totalPixels = inputWidth * inputHeight
        val inv255 = 1f / 255f

        if (inputIsNchw) {
            // Plane 0: Red, Plane 1: Green, Plane 2: Blue
            for (i in 0 until totalPixels) {
                floatView.put(i, ((pixelBuffer[i] shr 16) and 0xFF) * inv255)
            }
            val gOffset = totalPixels
            val bOffset = totalPixels * 2
            for (i in 0 until totalPixels) {
                val px = pixelBuffer[i]
                floatView.put(gOffset + i, ((px shr 8) and 0xFF) * inv255)
                floatView.put(bOffset + i, (px and 0xFF) * inv255)
            }
        } else {
            // NHWC interleaved RGB
            var idx = 0
            for (i in 0 until totalPixels) {
                val px = pixelBuffer[i]
                floatView.put(idx++, ((px shr 16) and 0xFF) * inv255)
                floatView.put(idx++, ((px shr 8) and 0xFF) * inv255)
                floatView.put(idx++, (px and 0xFF) * inv255)
            }
        }
        inputBuffer.rewind()
    }

    private fun loadModelFile(assetPath: String): MappedByteBuffer {
        context.assets.openFd(assetPath).use { fd ->
            FileInputStream(fd.fileDescriptor).use { fis ->
                return fis.channel.map(
                    FileChannel.MapMode.READ_ONLY,
                    fd.startOffset,
                    fd.declaredLength
                )
            }
        }
    }

    fun close() {
        synchronized(lock) {
            closeLocked()
        }
    }

    private fun closeLocked() {
        interpreter?.close()
        interpreter = null
        nnApiDelegate?.close()
        nnApiDelegate = null
    }
}
