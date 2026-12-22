package com.marven.app.capture.watermark

import android.graphics.Bitmap
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class WatermarkControllerTest {

    @Test
    fun testDisabledWatermarkReturnsSource() {
        val controller = WatermarkController()
        val mockBitmap = mockk<Bitmap>()
        val config = WatermarkConfig(enabled = false)

        val result = controller.applyWatermark(mockBitmap, config)
        assertSame(mockBitmap, result)
    }

    @Test
    fun testWatermarkConfigDefaults() {
        val config = WatermarkConfig()
        assertEquals(false, config.enabled)
        assertEquals("", config.customText)
        assertEquals(true, config.includeTimestamp)
        assertEquals(true, config.includeExif)
        assertEquals("", config.exifSummary)
        assertEquals(WatermarkPosition.BOTTOM_LEFT, config.position)
        assertEquals(0.9f, config.opacity, 0.01f)
        assertEquals(false, config.includeLogo)
        assertEquals(null, config.customLogoBitmap)
    }

    @Test
    fun testWatermarkPositionLabels() {
        assertEquals("Bottom Left", WatermarkPosition.BOTTOM_LEFT.label)
        assertEquals("Bottom Right", WatermarkPosition.BOTTOM_RIGHT.label)
        assertEquals("Center", WatermarkPosition.CENTER.label)
        assertEquals("Top Left", WatermarkPosition.TOP_LEFT.label)
        assertEquals("Top Right", WatermarkPosition.TOP_RIGHT.label)
    }
}
