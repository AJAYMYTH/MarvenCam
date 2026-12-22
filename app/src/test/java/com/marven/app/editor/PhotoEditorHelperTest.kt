package com.marven.app.editor

import android.graphics.Bitmap
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkAll
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Before
import org.junit.Test

class PhotoEditorHelperTest {

    private lateinit var mockSourceBitmap: Bitmap

    @Before
    fun setUp() {
        mockkStatic(Bitmap::class)
        mockSourceBitmap = mockk(relaxed = true)
        every { mockSourceBitmap.width } returns 1920
        every { mockSourceBitmap.height } returns 1080
    }

    @After
    fun tearDown() {
        unmockkAll()
    }

    @Test
    fun testPhotoFilterEnumLabels() {
        assertEquals("Original", PhotoFilter.ORIGINAL.label)
        assertEquals("Vivid", PhotoFilter.VIVID.label)
        assertEquals("Warm", PhotoFilter.WARM.label)
        assertEquals("Cool", PhotoFilter.COOL.label)
        assertEquals("B&W", PhotoFilter.MONOCHROME.label)
        assertEquals("Dramatic", PhotoFilter.DRAMATIC.label)
        assertEquals("Vintage", PhotoFilter.VINTAGE.label)
    }

    @Test
    fun testRotateBitmapZeroDegreesReturnsOriginal() {
        val result = PhotoEditorHelper.rotateBitmap(mockSourceBitmap, 0f)
        assertSame(mockSourceBitmap, result)

        val result360 = PhotoEditorHelper.rotateBitmap(mockSourceBitmap, 360f)
        assertSame(mockSourceBitmap, result360)
    }

    @Test
    fun testCropToRatioNullOrZeroReturnsOriginal() {
        val resultNull = PhotoEditorHelper.cropToRatio(mockSourceBitmap, null)
        assertSame(mockSourceBitmap, resultNull)

        val resultZero = PhotoEditorHelper.cropToRatio(mockSourceBitmap, 0f)
        assertSame(mockSourceBitmap, resultZero)

        val resultNegative = PhotoEditorHelper.cropToRatio(mockSourceBitmap, -1f)
        assertSame(mockSourceBitmap, resultNegative)
    }

    @Test
    fun testCropToRatioCalculations() {
        // 1920 x 1080 (16:9 ratio = 1.777f)
        val mockCropped = mockk<Bitmap>(relaxed = true)
        every { Bitmap.createBitmap(any<Bitmap>(), any<Int>(), any<Int>(), any<Int>(), any<Int>()) } returns mockCropped

        // Target 1:1 (square ratio = 1.0f)
        val resultSquare = PhotoEditorHelper.cropToRatio(mockSourceBitmap, 1.0f)
        assertSame(mockCropped, resultSquare)
    }

    @Test
    fun testPhotoEditorUiStateDefaults() {
        val state = PhotoEditorUiState()
        assertNull(state.originalBitmap)
        assertNull(state.previewBitmap)
        assertEquals(0f, state.rotationDegrees)
        assertEquals(PhotoFilter.ORIGINAL, state.selectedFilter)
        assertEquals(0f, state.brightness)
        assertEquals(0f, state.contrast)
        assertEquals(0f, state.saturation)
        assertNull(state.targetRatio)
        assertEquals(EditorTab.FILTERS, state.activeTab)
        assertEquals(false, state.isSaving)
        assertNull(state.savedSuccessUri)
    }
}
