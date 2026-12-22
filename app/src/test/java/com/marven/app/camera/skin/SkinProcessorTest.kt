package com.marven.app.camera.skin

import android.content.Context
import com.marven.app.camera.perf.DeviceProfile
import com.marven.app.camera.perf.PerfGovernor
import com.marven.app.camera.perf.TiledImageProcessor
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import kotlin.math.abs

class SkinProcessorTest {

    private lateinit var processor: SkinProcessor

    @Before
    fun setup() {
        val context = mockk<Context>(relaxed = true)
        val profile = mockk<DeviceProfile>(relaxed = true)
        val tiledProcessor = TiledImageProcessor(profile)
        val governor = PerfGovernor(DeviceProfile.DeviceTier.HIGH)
        processor = SkinProcessor(context, tiledProcessor, governor)
    }

    @Test
    fun `computeSkinMask identifies natural skin tones and rejects non-skin`() {
        // Natural Indian skin tone (Fitzpatrick IV / Monk 6): Y=135, Cb=104, Cr=152
        val skinMask = processor.computeSkinMask(y = 135f, cb = 104f, cr = 152f)
        assertTrue("Skin mask should be close to 1.0 for natural skin", skinMask > 0.9f)

        // Non-skin: Sky blue (Cb=180, Cr=75)
        val blueMask = processor.computeSkinMask(y = 150f, cb = 180f, cr = 75f)
        assertEquals(0.0f, blueMask, 0.001f)

        // Non-skin: Deep hair shadow (Y=20)
        val shadowMask = processor.computeSkinMask(y = 20f, cb = 104f, cr = 152f)
        assertEquals(0.0f, shadowMask, 0.001f)

        // Non-skin: Blown-out specular reflection (Y=245)
        val highlightMask = processor.computeSkinMask(y = 245f, cb = 104f, cr = 152f)
        assertEquals(0.0f, highlightMask, 0.001f)
    }

    @Test
    fun `luma change is strictly capped at or below 8 percent`() {
        val width = 16
        val height = 16
        val pixels = IntArray(width * height)

        // Typical Indian skin tone RGB: (160, 115, 80) -> Monk tone 6
        val origR = 160
        val origG = 115
        val origB = 80
        val origColor = (0xFF shl 24) or (origR shl 16) or (origG shl 8) or origB
        pixels.fill(origColor)

        val processed = processor.processPixels(pixels, width, height, stats = null, smoothingTaps = 5)

        val origY = 0.299f * origR + 0.587f * origG + 0.114f * origB

        for (i in 0 until (width * height)) {
            val c = processed[i]
            val pr = (c ushr 16) and 0xFF
            val pg = (c ushr 8) and 0xFF
            val pb = c and 0xFF
            val postY = 0.299f * pr + 0.587f * pg + 0.114f * pb

            val deltaYRatio = abs(postY - origY) / 255.0f
            assertTrue(
                "Luma change ($deltaYRatio) must never exceed 8% (0.08)",
                deltaYRatio <= 0.08f + 0.005f
            )
        }
    }

    @Test
    fun `hue shift is clamped to at most 5 degrees`() {
        val width = 16
        val height = 16
        val pixels = IntArray(width * height)

        // Indian skin tone: warm golden brown
        val origR = 175
        val origG = 120
        val origB = 85
        val origColor = (0xFF shl 24) or (origR shl 16) or (origG shl 8) or origB
        pixels.fill(origColor)

        val origHsv = FloatArray(3)
        processor.rgbToHsv(origR, origG, origB, origHsv)
        val initialHue = origHsv[0]

        // Pass stats indicating strong warm cast
        val warmStats = SkinStats(
            medianY = 135f,
            medianCb = 95f,
            medianCr = 165f,
            hasValidSkin = true
        )
        val processed = processor.processPixels(pixels, width, height, stats = warmStats, smoothingTaps = 5)

        val postHsv = FloatArray(3)
        for (i in 0 until (width * height)) {
            val c = processed[i]
            val pr = (c ushr 16) and 0xFF
            val pg = (c ushr 8) and 0xFF
            val pb = c and 0xFF
            processor.rgbToHsv(pr, pg, pb, postHsv)

            val hueDelta = abs(postHsv[0] - initialHue)
            val wrappedDelta = minOf(hueDelta, 360f - hueDelta)
            assertTrue(
                "Hue shift ($wrappedDelta deg) must strictly remain <= 5.0 degrees",
                wrappedDelta <= 5.0f + 0.1f
            )
        }
    }

    @Test
    fun `texture retention preserves fine micro-contrast`() {
        val width = 8
        val height = 8
        val pixels = IntArray(width * height)

        val baseColor = (0xFF shl 24) or (160 shl 16) or (115 shl 8) or 80
        val texturePoreColor = (0xFF shl 24) or (145 shl 16) or (105 shl 8) or 72
        pixels.fill(baseColor)

        // Inject fine high-frequency skin pore detail
        pixels[3 * width + 3] = texturePoreColor
        pixels[3 * width + 4] = texturePoreColor

        val processed = processor.processPixels(pixels, width, height, stats = null, smoothingTaps = 3)

        val origDiff = 160 - 145 // 15 luma delta
        val procRBase = (processed[0] ushr 16) and 0xFF
        val procRPore = (processed[3 * width + 3] ushr 16) and 0xFF
        val procDiff = procRBase - procRPore

        val retentionRatio = procDiff.toFloat() / origDiff.toFloat()
        assertTrue(
            "Fine texture retention ratio ($retentionRatio) should stay within 55-85% (nominally 68% with S-curve)",
            retentionRatio in 0.55f..0.85f
        )
    }

    @Test
    fun `rgbToHsv and hsvToRgb conversions are bidirectional and accurate`() {
        val hsv = FloatArray(3)
        val testColors = listOf(
            Triple(200, 140, 100), // Skin tone
            Triple(120, 80, 50),   // Darker skin tone
            Triple(255, 200, 150), // Fairer skin tone
            Triple(50, 50, 50),    // Neutral dark
            Triple(220, 220, 220)  // Neutral bright
        )

        for ((r, g, b) in testColors) {
            processor.rgbToHsv(r, g, b, hsv)
            val rgb = processor.hsvToRgb(0xFF, hsv)
            val reR = (rgb ushr 16) and 0xFF
            val reG = (rgb ushr 8) and 0xFF
            val reB = rgb and 0xFF

            assertEquals("Red reconstructed", r.toFloat(), reR.toFloat(), 1.5f)
            assertEquals("Green reconstructed", g.toFloat(), reG.toFloat(), 1.5f)
            assertEquals("Blue reconstructed", b.toFloat(), reB.toFloat(), 1.5f)
        }
    }
}
