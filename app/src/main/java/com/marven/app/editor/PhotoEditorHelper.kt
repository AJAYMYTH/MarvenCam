package com.marven.app.editor

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PointF
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.Shader

enum class PhotoFilter(val label: String) {
    ORIGINAL("Original"),
    VIVID("Vivid"),
    WARM("Warm"),
    COOL("Cool"),
    MONOCHROME("B&W"),
    DRAMATIC("Dramatic"),
    VINTAGE("Vintage")
}

enum class PortraitAperture(val label: String, val blurRadius: Int) {
    F1_4("f/1.4", 24),
    F2_0("f/2.0", 18),
    F2_8("f/2.8", 12),
    F4_0("f/4.0", 7),
    F5_6("f/5.6", 4)
}

object PhotoEditorHelper {

    fun rotateBitmap(source: Bitmap, degrees: Float): Bitmap {
        if (degrees % 360f == 0f) return source
        val matrix = Matrix().apply { postRotate(degrees) }
        return Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
    }

    fun cropToRatio(source: Bitmap, targetRatio: Float?): Bitmap {
        if (targetRatio == null || targetRatio <= 0f) return source
        val currentRatio = source.width.toFloat() / source.height.toFloat()

        val (cropWidth, cropHeight) = if (currentRatio > targetRatio) {
            val h = source.height
            val w = (h * targetRatio).toInt()
            Pair(w, h)
        } else {
            val w = source.width
            val h = (w / targetRatio).toInt()
            Pair(w, h)
        }

        val startX = (source.width - cropWidth) / 2
        val startY = (source.height - cropHeight) / 2

        return Bitmap.createBitmap(source, startX, startY, cropWidth, cropHeight)
    }

    fun applyColorMatrixFilter(
        source: Bitmap,
        filter: PhotoFilter,
        brightness: Float = 0f, // -100 to 100
        contrast: Float = 0f,   // -100 to 100
        saturation: Float = 0f  // -100 to 100
    ): Bitmap {
        val resultBitmap = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(resultBitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        val combinedMatrix = ColorMatrix()

        // 1. Base Filter Preset
        when (filter) {
            PhotoFilter.ORIGINAL -> {
                // Identity
            }
            PhotoFilter.VIVID -> {
                val satMatrix = ColorMatrix().apply { setSaturation(1.4f) }
                combinedMatrix.postConcat(satMatrix)
            }
            PhotoFilter.WARM -> {
                val warmMatrix = ColorMatrix(
                    floatArrayOf(
                        1.15f, 0f, 0f, 0f, 15f,
                        0f, 1.05f, 0f, 0f, 5f,
                        0f, 0f, 0.90f, 0f, -10f,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
                combinedMatrix.postConcat(warmMatrix)
            }
            PhotoFilter.COOL -> {
                val coolMatrix = ColorMatrix(
                    floatArrayOf(
                        0.90f, 0f, 0f, 0f, -10f,
                        0f, 1.0f, 0f, 0f, 0f,
                        0f, 0f, 1.20f, 0f, 15f,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
                combinedMatrix.postConcat(coolMatrix)
            }
            PhotoFilter.MONOCHROME -> {
                val bwMatrix = ColorMatrix().apply { setSaturation(0f) }
                combinedMatrix.postConcat(bwMatrix)
            }
            PhotoFilter.DRAMATIC -> {
                val dramaticMatrix = ColorMatrix().apply {
                    setSaturation(0.85f)
                }
                combinedMatrix.postConcat(dramaticMatrix)
            }
            PhotoFilter.VINTAGE -> {
                val sepiaMatrix = ColorMatrix(
                    floatArrayOf(
                        0.393f, 0.769f, 0.189f, 0f, 10f,
                        0.349f, 0.686f, 0.168f, 0f, 5f,
                        0.272f, 0.534f, 0.131f, 0f, 0f,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
                combinedMatrix.postConcat(sepiaMatrix)
            }
        }

        // 2. User Adjustments: Saturation
        if (saturation != 0f) {
            val satFactor = (saturation + 100f) / 100f
            val satMatrix = ColorMatrix().apply { setSaturation(satFactor) }
            combinedMatrix.postConcat(satMatrix)
        }

        // 3. User Adjustments: Brightness & Contrast
        if (brightness != 0f || contrast != 0f) {
            val scale = (contrast + 100f) / 100f
            val translate = brightness * 1.5f + (1f - scale) * 128f
            val bcMatrix = ColorMatrix(
                floatArrayOf(
                    scale, 0f, 0f, 0f, translate,
                    0f, scale, 0f, 0f, translate,
                    0f, 0f, scale, 0f, translate,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            combinedMatrix.postConcat(bcMatrix)
        }

        paint.colorFilter = ColorMatrixColorFilter(combinedMatrix)
        canvas.drawBitmap(source, 0f, 0f, paint)

        return resultBitmap
    }

    /**
     * Applies software shallow depth-of-field bokeh blur for portrait captures.
     * Retains crisp sharpness around the subject center while applying a smooth
     * radial falloff and creamy bokeh blur to the background.
     */
    fun applyDepthBokeh(
        source: Bitmap,
        blurRadius: Int = 18,
        focusCenter: PointF? = null
    ): Bitmap {
        val w = source.width
        val h = source.height
        val output = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)

        // 1. Draw base sharp image
        canvas.drawBitmap(source, 0f, 0f, null)

        // 2. Generate smooth blurred bokeh version via bilinear down/upscale
        val scale = (blurRadius.coerceIn(4, 32)).toFloat()
        val smallW = (w / scale).toInt().coerceAtLeast(1)
        val smallH = (h / scale).toInt().coerceAtLeast(1)
        val downsampled = Bitmap.createScaledBitmap(source, smallW, smallH, true)
        val blurred = Bitmap.createScaledBitmap(downsampled, w, h, true)
        downsampled.recycle()

        // 3. Create radial mask: transparent in subject center, opaque at periphery
        val center = focusCenter ?: PointF(w / 2f, h * 0.45f)
        val minDim = minOf(w, h).toFloat()
        val innerRadius = minDim * 0.28f
        val outerRadius = minDim * 0.58f

        val shader = RadialGradient(
            center.x, center.y,
            outerRadius,
            intArrayOf(Color.TRANSPARENT, Color.TRANSPARENT, Color.BLACK),
            floatArrayOf(0f, innerRadius / outerRadius, 1.0f),
            Shader.TileMode.CLAMP
        )

        val maskPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.shader = shader
            xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
        }

        // Draw blurred layer with radial alpha mask onto intermediate canvas
        val bokehLayer = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val bokehCanvas = Canvas(bokehLayer)
        bokehCanvas.drawBitmap(blurred, 0f, 0f, null)
        bokehCanvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), maskPaint)
        blurred.recycle()

        // Composite masked bokeh on top of original sharp image
        canvas.drawBitmap(bokehLayer, 0f, 0f, null)
        bokehLayer.recycle()

        return output
    }
}
