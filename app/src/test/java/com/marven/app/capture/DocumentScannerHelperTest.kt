package com.marven.app.capture

import android.graphics.Bitmap
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class DocumentScannerHelperTest {

    @Test
    fun testDetectDocumentCorners() {
        val helper = DocumentScannerHelper()
        val mockBitmap = mockk<Bitmap>()
        every { mockBitmap.width } returns 1000
        every { mockBitmap.height } returns 2000

        val corners = helper.detectDocumentCorners(mockBitmap)
        assertEquals(8, corners.size)

        // Top-Left (80, 160)
        assertEquals(80f, corners[0], 0.01f)
        assertEquals(160f, corners[1], 0.01f)

        // Top-Right (920, 160)
        assertEquals(920f, corners[2], 0.01f)
        assertEquals(160f, corners[3], 0.01f)

        // Bottom-Right (920, 1840)
        assertEquals(920f, corners[4], 0.01f)
        assertEquals(1840f, corners[5], 0.01f)

        // Bottom-Left (80, 1840)
        assertEquals(80f, corners[6], 0.01f)
        assertEquals(1840f, corners[7], 0.01f)
    }

    @Test
    fun testOriginalFilterReturnsSameBitmap() = runBlocking {
        val helper = DocumentScannerHelper()
        val mockBitmap = mockk<Bitmap>()
        val result = helper.applyDocumentFilter(mockBitmap, DocumentFilter.ORIGINAL)
        assertSame(mockBitmap, result)
    }

    @Test
    fun testDocumentFilterLabels() {
        assertEquals("Original", DocumentFilter.ORIGINAL.label)
        assertEquals("Enhanced Color", DocumentFilter.ENHANCE_COLOR.label)
        assertEquals("Grayscale", DocumentFilter.GRAYSCALE.label)
        assertEquals("Clean B&W", DocumentFilter.BLACK_AND_WHITE.label)
    }
}
