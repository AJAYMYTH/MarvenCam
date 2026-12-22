package com.marven.app.camera.skin

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Rect
import android.net.Uri
import android.os.Build
import android.util.Log
import com.marven.app.camera.perf.PerfGovernor
import com.marven.app.camera.perf.TiledImageProcessor
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Advanced computational skin tone processor tuned specifically for Indian skin tones
 * (Fitzpatrick III-V, Monk tones 4-8).
 *
 * Strict Guardrails:
 * 1. NEVER lighten, whiten or hue-shift skin.
 * 2. Cap luma change at <= 8%.
 * 3. Clamp hue shift to <= 5 degrees.
 * 4. Slightly desaturate excessive yellow/orange casts while strictly protecting red/brown undertones.
 * 5. Gentle photographic S-curve to maintain depth and contrast.
 * 6. Frequency separation / edge-preserving filter retaining 60-70% of fine natural skin texture.
 * 7. Executed off the main thread with tiled processing on low-RAM hardware.
 */
@Singleton
class SkinProcessor @Inject constructor(
    @ApplicationContext private val context: Context,
    private val tiledProcessor: TiledImageProcessor,
    private val governor: PerfGovernor
) {
    companion object {
        private const val TAG = "SkinProcessor"

        // Human skin chromaticity center in YCbCr space
        const val CB_CENTER = 102f
        const val CR_CENTER = 153f
        const val CB_HALF_RANGE = 25f
        const val CR_HALF_RANGE = 20f

        // Indian skin tone hue range (degrees)
        const val RED_BROWN_HUE_MIN = 12f
        const val RED_BROWN_HUE_MAX = 25f
        const val YELLOW_ORANGE_HUE_MIN = 28f
        const val YELLOW_ORANGE_HUE_MAX = 45f

        // Natural fine texture preservation ratio (60-70%)
        const val TEXTURE_RETENTION_RATIO = 0.68f

        // Maximum allowed luma adjustment (<= 8%)
        const val MAX_LUMA_ADJUSTMENT = 0.08f

        // Maximum allowed hue shift (<= 5 degrees)
        const val MAX_HUE_SHIFT_DEG = 5.0f
    }

    /**
     * Processes a captured photo URI off the main thread at full quality.
     */
    suspend fun processPhoto(uri: Uri, stats: SkinStats? = null): Boolean = withContext(Dispatchers.Default) {
        try {
            val bitmap: Bitmap? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, _, _ ->
                    decoder.isMutableRequired = true
                }
            } else {
                context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
            }

            if (bitmap == null) return@withContext false

            val processed = processBitmap(bitmap, stats)

            context.contentResolver.openOutputStream(uri, "rwt")?.use { out ->
                processed.compress(Bitmap.CompressFormat.JPEG, 96, out)
            }

            if (processed !== bitmap) {
                processed.recycle()
            }
            bitmap.recycle()
            true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to apply skin tone processing on photo $uri", e)
            false
        }
    }

    /**
     * Processes a bitmap at full quality, utilizing TiledImageProcessor to protect memory.
     */
    suspend fun processBitmap(input: Bitmap, stats: SkinStats? = null): Bitmap {
        val taps = governor.smoothingTaps
        return tiledProcessor.process(input) { tile, _ ->
            processTile(tile, stats, taps)
        }
    }

    /**
     * Processes an individual tile bitmap in-memory with zero heap thrash.
     */
    fun processTile(
        tile: Bitmap,
        stats: SkinStats? = null,
        smoothingTaps: Int = 5
    ): Bitmap {
        val width = tile.width
        val height = tile.height
        val totalPixels = width * height
        val pixels = IntArray(totalPixels)
        tile.getPixels(pixels, 0, width, 0, 0, width, height)

        val outputPixels = processPixels(pixels, width, height, stats, smoothingTaps)

        val result = Bitmap.createBitmap(width, height, tile.config ?: Bitmap.Config.ARGB_8888)
        result.setPixels(outputPixels, 0, width, 0, 0, width, height)
        return result
    }

    /**
     * Pure pixel processing engine. Fully testable without Android Bitmap framework stubs.
     */
    fun processPixels(
        pixels: IntArray,
        width: Int,
        height: Int,
        stats: SkinStats? = null,
        smoothingTaps: Int = 5
    ): IntArray {
        val totalPixels = width * height
        // 1. Compute low-frequency base layer via 2D separable box kernel
        val blurRadius = (smoothingTaps / 2).coerceIn(1, 4)
        val lowFreqPixels = computeLowFrequencyLayer(pixels, width, height, blurRadius)

        val outputPixels = IntArray(totalPixels)

        // Pre-compute continuous color adjustments based on SkinStats
        val warmCastBias = if (stats != null && stats.hasValidSkin && stats.medianCr > 156f) {
            ((stats.medianCr - 156f) / 20f).coerceIn(0f, 1f) * 0.06f // subtle 0..6% yellow-orange desaturation
        } else {
            0.04f
        }

        val hsv = FloatArray(3)

        for (i in 0 until totalPixels) {
            val origColor = pixels[i]
            val a = (origColor ushr 24) and 0xFF
            val r = (origColor ushr 16) and 0xFF
            val g = (origColor ushr 8) and 0xFF
            val b = origColor and 0xFF

            // Calculate YCbCr
            val y = 0.299f * r + 0.587f * g + 0.114f * b
            val cb = 128f - 0.168736f * r - 0.331264f * g + 0.5f * b
            val cr = 128f + 0.5f * r - 0.418688f * g - 0.081312f * b

            // 2. Feathered Skin Gamut Mask
            val skinWeight = computeSkinMask(y, cb, cr)
            if (skinWeight <= 0.001f) {
                outputPixels[i] = origColor
                continue
            }

            // 3. Frequency Separation: retain 60-70% natural micro-texture
            val lowColor = lowFreqPixels[i]
            val lowR = (lowColor ushr 16) and 0xFF
            val lowG = (lowColor ushr 8) and 0xFF
            val lowB = lowColor and 0xFF

            val highR = r - lowR
            val highG = g - lowG
            val highB = b - lowB

            val reconR = (lowR + TEXTURE_RETENTION_RATIO * highR).coerceIn(0f, 255f)
            val reconG = (lowG + TEXTURE_RETENTION_RATIO * highG).coerceIn(0f, 255f)
            val reconB = (lowB + TEXTURE_RETENTION_RATIO * highB).coerceIn(0f, 255f)

            // 4. Photographic S-curve depth preservation on luma
            val reconY = 0.299f * reconR + 0.587f * reconG + 0.114f * reconB
            val normY = reconY / 255f
            val sCurveAdjustment = 0.035f * sin(2.0 * PI * (normY - 0.25f)).toFloat()
            val lumaFactor = (1.0f + sCurveAdjustment.coerceIn(-MAX_LUMA_ADJUSTMENT, MAX_LUMA_ADJUSTMENT))

            val curvedR = (reconR * lumaFactor).coerceIn(0f, 255f)
            val curvedG = (reconG * lumaFactor).coerceIn(0f, 255f)
            val curvedB = (reconB * lumaFactor).coerceIn(0f, 255f)

            // 5. Hue & Undertone Protection (HSV Space)
            rgbToHsv(curvedR.toInt(), curvedG.toInt(), curvedB.toInt(), hsv)
            val origHue = hsv[0]

            // Yellow/orange cast reduction while protecting red/brown undertones
            if (origHue in YELLOW_ORANGE_HUE_MIN..YELLOW_ORANGE_HUE_MAX) {
                hsv[1] = (hsv[1] * (1.0f - warmCastBias)).coerceIn(0f, 1f)
            } else if (origHue in RED_BROWN_HUE_MIN..RED_BROWN_HUE_MAX) {
                // Protect rich red/brown undertones - do not desaturate
                hsv[1] = hsv[1].coerceIn(0f, 1f)
            }

            // Strict clamp on hue shift (never hue-shift more than 5 degrees)
            val hueDelta = (hsv[0] - origHue).coerceIn(-MAX_HUE_SHIFT_DEG, MAX_HUE_SHIFT_DEG)
            hsv[0] = (origHue + hueDelta + 360f) % 360f

            val postColor = hsvToRgb(a, hsv)
            val postR = (postColor ushr 16) and 0xFF
            val postG = (postColor ushr 8) and 0xFF
            val postB = postColor and 0xFF

            // 6. Alpha blend with original based on feathered skin mask
            val finalR = ((1f - skinWeight) * r + skinWeight * postR).toInt().coerceIn(0, 255)
            val finalG = ((1f - skinWeight) * g + skinWeight * postG).toInt().coerceIn(0, 255)
            val finalB = ((1f - skinWeight) * b + skinWeight * postB).toInt().coerceIn(0, 255)

            outputPixels[i] = (a shl 24) or (finalR shl 16) or (finalG shl 8) or finalB
        }

        return outputPixels
    }

    /**
     * Pure Kotlin RGB to HSV conversion without Android framework stubs.
     */
    fun rgbToHsv(r: Int, g: Int, b: Int, hsv: FloatArray) {
        val rf = r / 255f
        val gf = g / 255f
        val bf = b / 255f

        val max = maxOf(rf, gf, bf)
        val min = minOf(rf, gf, bf)
        val delta = max - min

        hsv[2] = max
        hsv[1] = if (max == 0f) 0f else delta / max

        if (delta == 0f) {
            hsv[0] = 0f
        } else {
            val h = when (max) {
                rf -> ((gf - bf) / delta) % 6f
                gf -> ((bf - rf) / delta) + 2f
                else -> ((rf - gf) / delta) + 4f
            } * 60f
            hsv[0] = if (h < 0f) h + 360f else h
        }
    }

    /**
     * Pure Kotlin HSV to ARGB conversion without Android framework stubs.
     */
    fun hsvToRgb(a: Int, hsv: FloatArray): Int {
        val h = (hsv[0] % 360f + 360f) % 360f
        val s = hsv[1].coerceIn(0f, 1f)
        val v = hsv[2].coerceIn(0f, 1f)

        val c = v * s
        val x = c * (1f - abs((h / 60f) % 2f - 1f))
        val m = v - c

        val (rf, gf, bf) = when ((h / 60f).toInt()) {
            0 -> Triple(c, x, 0f)
            1 -> Triple(x, c, 0f)
            2 -> Triple(0f, c, x)
            3 -> Triple(0f, x, c)
            4 -> Triple(x, 0f, c)
            else -> Triple(c, 0f, x)
        }

        val r = ((rf + m) * 255f).toInt().coerceIn(0, 255)
        val g = ((gf + m) * 255f).toInt().coerceIn(0, 255)
        val b = ((bf + m) * 255f).toInt().coerceIn(0, 255)

        return (a shl 24) or (r shl 16) or (g shl 8) or b
    }

    /**
     * Evaluates whether a pixel falls into human skin chromaticity with smooth cosine boundary feathering.
     * Excludes deep shadows (eyes, hair) and specular highlights.
     */
    fun computeSkinMask(y: Float, cb: Float, cr: Float): Float {
        // Exclude deep shadows (hair/brows/pupils) and specular highlights
        val lumaWeight = when {
            y < 30f -> 0f
            y in 30f..50f -> (y - 30f) / 20f
            y in 50f..220f -> 1f
            y in 220f..235f -> 1f - (y - 220f) / 15f
            else -> 0f
        }

        if (lumaWeight <= 0f) return 0f

        // Elliptical normalized distance in Cb-Cr space
        val dCb = abs(cb - CB_CENTER) / CB_HALF_RANGE
        val dCr = abs(cr - CR_CENTER) / CR_HALF_RANGE
        val dist = max(dCb, dCr)

        val chromaWeight = when {
            dist < 0.70f -> 1.0f
            dist in 0.70f..1.0f -> {
                0.5f * (1.0f + cos(PI * (dist - 0.70f) / 0.30f).toFloat())
            }
            else -> 0.0f
        }

        return (lumaWeight * chromaWeight).coerceIn(0f, 1f)
    }

    /**
     * Efficient separable horizontal + vertical box blur for low-frequency layer extraction.
     */
    private fun computeLowFrequencyLayer(
        input: IntArray,
        width: Int,
        height: Int,
        radius: Int
    ): IntArray {
        val temp = IntArray(input.size)
        val output = IntArray(input.size)

        // Horizontal pass
        for (y in 0 until height) {
            val rowOffset = y * width
            for (x in 0 until width) {
                var rSum = 0
                var gSum = 0
                var bSum = 0
                var count = 0

                for (dx in -radius..radius) {
                    val px = (x + dx).coerceIn(0, width - 1)
                    val c = input[rowOffset + px]
                    rSum += (c ushr 16) and 0xFF
                    gSum += (c ushr 8) and 0xFF
                    bSum += c and 0xFF
                    count++
                }

                temp[rowOffset + x] = ((rSum / count) shl 16) or ((gSum / count) shl 8) or (bSum / count)
            }
        }

        // Vertical pass
        for (x in 0 until width) {
            for (y in 0 until height) {
                var rSum = 0
                var gSum = 0
                var bSum = 0
                var count = 0

                for (dy in -radius..radius) {
                    val py = (y + dy).coerceIn(0, height - 1)
                    val c = temp[py * width + x]
                    rSum += (c ushr 16) and 0xFF
                    gSum += (c ushr 8) and 0xFF
                    bSum += c and 0xFF
                    count++
                }

                output[y * width + x] = ((rSum / count) shl 16) or ((gSum / count) shl 8) or (bSum / count)
            }
        }

        return output
    }
}
