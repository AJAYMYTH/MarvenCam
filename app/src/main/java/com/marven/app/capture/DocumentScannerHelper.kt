package com.marven.app.capture

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

enum class DocumentFilter(val label: String) {
    ORIGINAL("Original"),
    ENHANCE_COLOR("Enhanced Color"),
    GRAYSCALE("Grayscale"),
    BLACK_AND_WHITE("Clean B&W")
}

@Singleton
class DocumentScannerHelper @Inject constructor() {

    suspend fun applyDocumentFilter(
        inputBitmap: Bitmap,
        filter: DocumentFilter
    ): Bitmap = withContext(Dispatchers.Default) {
        if (filter == DocumentFilter.ORIGINAL) return@withContext inputBitmap

        val output = Bitmap.createBitmap(inputBitmap.width, inputBitmap.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        when (filter) {
            DocumentFilter.GRAYSCALE -> {
                val matrix = ColorMatrix().apply { setSaturation(0f) }
                paint.colorFilter = ColorMatrixColorFilter(matrix)
                canvas.drawBitmap(inputBitmap, 0f, 0f, paint)
            }
            DocumentFilter.ENHANCE_COLOR -> {
                // High contrast + slightly boosted saturation for sharp text and vivid charts
                val cm = ColorMatrix(
                    floatArrayOf(
                        1.2f, 0f, 0f, 0f, -20f,
                        0f, 1.2f, 0f, 0f, -20f,
                        0f, 0f, 1.2f, 0f, -20f,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
                paint.colorFilter = ColorMatrixColorFilter(cm)
                canvas.drawBitmap(inputBitmap, 0f, 0f, paint)
            }
            DocumentFilter.BLACK_AND_WHITE -> {
                // Grayscale + steep threshold curve to whiten background and darken text
                val grayMatrix = ColorMatrix().apply { setSaturation(0f) }
                val bwMatrix = ColorMatrix(
                    floatArrayOf(
                        2.0f, 0f, 0f, 0f, -128f,
                        0f, 2.0f, 0f, 0f, -128f,
                        0f, 0f, 2.0f, 0f, -128f,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
                bwMatrix.preConcat(grayMatrix)
                paint.colorFilter = ColorMatrixColorFilter(bwMatrix)
                canvas.drawBitmap(inputBitmap, 0f, 0f, paint)
            }
            DocumentFilter.ORIGINAL -> {}
        }

        output
    }

    /**
     * Estimates document corners within the camera reticle framing guide.
     * Order of vertices: Top-Left, Top-Right, Bottom-Right, Bottom-Left.
     */
    fun detectDocumentCorners(bitmap: Bitmap): FloatArray {
        val w = bitmap.width.toFloat()
        val h = bitmap.height.toFloat()
        val marginX = w * 0.08f
        val marginY = h * 0.08f
        return floatArrayOf(
            marginX, marginY,           // Top-Left
            w - marginX, marginY,       // Top-Right
            w - marginX, h - marginY,   // Bottom-Right
            marginX, h - marginY        // Bottom-Left
        )
    }

    /**
     * Straightens tilted or skewed document captures using 4-point projective transformation.
     */
    suspend fun rectifyPerspective(
        inputBitmap: Bitmap,
        corners: FloatArray = detectDocumentCorners(inputBitmap)
    ): Bitmap = withContext(Dispatchers.Default) {
        val src = corners
        // Calculate destination width & height based on edge lengths
        val topWidth = kotlin.math.hypot(src[2] - src[0], src[3] - src[1])
        val bottomWidth = kotlin.math.hypot(src[4] - src[6], src[5] - src[7])
        val dstWidth = maxOf(topWidth, bottomWidth).toInt().coerceAtLeast(100)

        val leftHeight = kotlin.math.hypot(src[6] - src[0], src[7] - src[1])
        val rightHeight = kotlin.math.hypot(src[4] - src[2], src[5] - src[3])
        val dstHeight = maxOf(leftHeight, rightHeight).toInt().coerceAtLeast(100)

        val dst = floatArrayOf(
            0f, 0f,
            dstWidth.toFloat(), 0f,
            dstWidth.toFloat(), dstHeight.toFloat(),
            0f, dstHeight.toFloat()
        )

        val matrix = Matrix()
        matrix.setPolyToPoly(src, 0, dst, 0, 4)

        val rectified = Bitmap.createBitmap(dstWidth, dstHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(rectified)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(inputBitmap, matrix, paint)

        rectified
    }

    /**
     * Executes the complete document scanning pipeline: perspective rectification followed by contrast/B&W filter.
     */
    suspend fun processScannedDocument(
        inputBitmap: Bitmap,
        filter: DocumentFilter,
        autoRectify: Boolean = true
    ): Bitmap = withContext(Dispatchers.Default) {
        val rectified = if (autoRectify) {
            val r = rectifyPerspective(inputBitmap)
            r
        } else {
            inputBitmap
        }
        val filtered = applyDocumentFilter(rectified, filter)
        if (autoRectify && rectified != inputBitmap && rectified != filtered) {
            rectified.recycle()
        }
        filtered
    }
}
