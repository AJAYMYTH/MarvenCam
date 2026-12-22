package com.marven.app.capture.watermark

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

enum class WatermarkPosition(val label: String) {
    BOTTOM_LEFT("Bottom Left"),
    BOTTOM_RIGHT("Bottom Right"),
    CENTER("Center"),
    TOP_LEFT("Top Left"),
    TOP_RIGHT("Top Right")
}

data class WatermarkConfig(
    val enabled: Boolean = false,
    val customText: String = "",
    val includeTimestamp: Boolean = true,
    val includeExif: Boolean = true,
    val exifSummary: String = "",
    val position: WatermarkPosition = WatermarkPosition.BOTTOM_LEFT,
    val opacity: Float = 0.9f,
    val includeLogo: Boolean = false,
    val customLogoBitmap: Bitmap? = null
)

@Singleton
class WatermarkController @Inject constructor() {

    fun applyWatermark(source: Bitmap, config: WatermarkConfig): Bitmap {
        if (!config.enabled) return source

        val output = source.copy(Bitmap.Config.ARGB_8888, true)
        val canvas = Canvas(output)

        val baseSize = (source.width / 42f).coerceIn(24f, 96f)
        val margin = source.width * 0.04f
        val alphaInt = ((config.opacity.coerceIn(0.1f, 1.0f)) * 255).toInt()
        val logoSize = baseSize * 1.25f
        val logoSpacing = baseSize * 0.4f

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(alphaInt, 255, 255, 255)
            textSize = baseSize
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            setShadowLayer(6f, 2f, 2f, Color.argb((alphaInt * 0.7f).toInt(), 0, 0, 0))
        }

        val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb((alphaInt * 0.9f).toInt(), 255, 255, 255)
            textSize = baseSize * 0.65f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            setShadowLayer(4f, 1f, 1f, Color.argb((alphaInt * 0.7f).toInt(), 0, 0, 0))
        }

        val brandText = if (config.customText.isNotBlank()) {
            config.customText
        } else {
            "SHOT ON MARVEN CAM"
        }

        val subDetails = mutableListOf<String>()
        if (config.includeTimestamp) {
            val dateFormat = SimpleDateFormat("yyyy.MM.dd HH:mm", Locale.US)
            subDetails.add(dateFormat.format(Date()))
        }
        if (config.includeExif && config.exifSummary.isNotBlank()) {
            subDetails.add(config.exifSummary)
        }

        val subtitleText = subDetails.joinToString("  |  ")

        val (titleY, subtitleY) = when (config.position) {
            WatermarkPosition.BOTTOM_LEFT, WatermarkPosition.BOTTOM_RIGHT -> {
                val subY = source.height - margin
                val titY = if (subtitleText.isNotEmpty()) subY - (baseSize * 0.9f) else subY
                titY to subY
            }
            WatermarkPosition.TOP_LEFT, WatermarkPosition.TOP_RIGHT -> {
                val titY = margin + baseSize
                val subY = if (subtitleText.isNotEmpty()) titY + (baseSize * 0.85f) else titY
                titY to subY
            }
            WatermarkPosition.CENTER -> {
                val titY = if (config.includeLogo) (source.height / 2f) + (baseSize * 0.5f) else (source.height / 2f)
                val subY = titY + (baseSize * 0.85f)
                titY to subY
            }
        }

        var textX = when (config.position) {
            WatermarkPosition.BOTTOM_LEFT, WatermarkPosition.TOP_LEFT -> {
                titlePaint.textAlign = Paint.Align.LEFT
                subtitlePaint.textAlign = Paint.Align.LEFT
                if (config.includeLogo) margin + logoSize + logoSpacing else margin
            }
            WatermarkPosition.BOTTOM_RIGHT, WatermarkPosition.TOP_RIGHT -> {
                titlePaint.textAlign = Paint.Align.RIGHT
                subtitlePaint.textAlign = Paint.Align.RIGHT
                source.width - margin
            }
            WatermarkPosition.CENTER -> {
                titlePaint.textAlign = Paint.Align.CENTER
                subtitlePaint.textAlign = Paint.Align.CENTER
                source.width / 2f
            }
        }

        if (config.includeLogo) {
            val logoY = when (config.position) {
                WatermarkPosition.CENTER -> titleY - baseSize - logoSize
                else -> titleY - baseSize * 0.95f
            }
            val logoX = when (config.position) {
                WatermarkPosition.BOTTOM_LEFT, WatermarkPosition.TOP_LEFT -> margin
                WatermarkPosition.BOTTOM_RIGHT, WatermarkPosition.TOP_RIGHT -> {
                    val maxTextW = maxOf(titlePaint.measureText(brandText), subtitlePaint.measureText(subtitleText))
                    (source.width - margin) - maxTextW - logoSize - logoSpacing
                }
                WatermarkPosition.CENTER -> (source.width / 2f) - (logoSize / 2f)
            }

            if (config.customLogoBitmap != null) {
                val scaled = Bitmap.createScaledBitmap(config.customLogoBitmap, logoSize.toInt(), logoSize.toInt(), true)
                val logoPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                    alpha = alphaInt
                }
                canvas.drawBitmap(scaled, logoX, logoY, logoPaint)
                if (scaled !== config.customLogoBitmap) {
                    scaled.recycle()
                }
            } else {
                drawCameraLogo(canvas, logoX, logoY, logoSize, alphaInt)
            }
        }

        canvas.drawText(brandText, textX, titleY, titlePaint)
        if (subtitleText.isNotEmpty()) {
            canvas.drawText(subtitleText, textX, subtitleY, subtitlePaint)
        }

        return output
    }

    private fun drawCameraLogo(canvas: Canvas, x: Float, y: Float, size: Float, alphaInt: Int) {
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(alphaInt, 255, 255, 255)
            style = Paint.Style.STROKE
            strokeWidth = (size * 0.08f).coerceAtLeast(2.5f)
            setShadowLayer(4f, 1f, 1f, Color.argb((alphaInt * 0.7f).toInt(), 0, 0, 0))
        }
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(alphaInt, 255, 255, 255)
            style = Paint.Style.FILL
            setShadowLayer(4f, 1f, 1f, Color.argb((alphaInt * 0.7f).toInt(), 0, 0, 0))
        }

        // Camera body rounded rect
        val bodyTop = y + size * 0.24f
        val bodyBottom = y + size * 0.96f
        val bodyRect = android.graphics.RectF(x, bodyTop, x + size, bodyBottom)
        val cornerRadius = size * 0.16f
        canvas.drawRoundRect(bodyRect, cornerRadius, cornerRadius, strokePaint)

        // Top bump / pentaprism
        val bumpLeft = x + size * 0.35f
        val bumpTop = y + size * 0.08f
        val bumpRight = x + size * 0.65f
        canvas.drawRect(bumpLeft, bumpTop, bumpRight, bodyTop, strokePaint)

        // Center lens circle
        val lensCenterX = x + size * 0.5f
        val lensCenterY = bodyTop + (bodyBottom - bodyTop) * 0.5f
        val lensRadius = size * 0.22f
        canvas.drawCircle(lensCenterX, lensCenterY, lensRadius, strokePaint)
        // Center aperture dot
        canvas.drawCircle(lensCenterX, lensCenterY, lensRadius * 0.36f, fillPaint)
    }
}
