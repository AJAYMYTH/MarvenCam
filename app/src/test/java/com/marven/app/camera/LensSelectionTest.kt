package com.marven.app.camera

import android.content.Context
import android.util.Range
import com.marven.app.camera.extensions.ExtensionsController
import io.mockk.every
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class LensSelectionTest {

    private lateinit var context: Context
    private lateinit var extensionsController: ExtensionsController
    private lateinit var capabilities: CameraCapabilities

    @Before
    fun setup() {
        context = mockk(relaxed = true)
        extensionsController = mockk(relaxed = true)
        capabilities = CameraCapabilities(context, extensionsController)
    }

    private fun createMockLens(
        isFront: Boolean,
        focalLengths: FloatArray = floatArrayOf(26f),
        minZoom: Float = 1.0f,
        maxZoom: Float = 10.0f
    ): CameraCapabilities.LensInfo {
        val range = mockk<Range<Float>>()
        every { range.lower } returns minZoom
        every { range.upper } returns maxZoom

        return CameraCapabilities.LensInfo(
            cameraId = if (isFront) "1" else "0",
            isFront = isFront,
            focalLengths = focalLengths,
            zoomRatioRange = range,
            supportedResolutions = emptyList(),
            hasFlash = !isFront,
            hasOis = !isFront,
            hasHdr = true,
            hasHighSpeedCapture = false
        )
    }

    @Test
    fun `logical camera minZoom less than 1 includes 0_5x preset`() {
        // Rear camera with standard lens, but logical multi-camera supports 0.5x
        capabilities.setLensesForTesting(listOf(createMockLens(isFront = false)))

        val lenses = capabilities.getAvailableLenses(
            isFront = false,
            logicalMinZoom = 0.5f,
            logicalMaxZoom = 10.0f
        )

        assertTrue("Should include 0.5x when logical min zoom is 0.5", lenses.contains(0.5f))
        assertTrue("Should include 1.0x anchor", lenses.contains(1.0f))
    }

    @Test
    fun `rear camera without ultrawide hides 0_5x preset`() {
        // Rear camera with only a wide lens (26mm) and logical min zoom 1.0f
        capabilities.setLensesForTesting(listOf(createMockLens(isFront = false, focalLengths = floatArrayOf(26f))))

        val lenses = capabilities.getAvailableLenses(
            isFront = false,
            logicalMinZoom = 1.0f,
            logicalMaxZoom = 8.0f
        )

        assertFalse("Should NOT include 0.5x when no ultra-wide exists", lenses.contains(0.5f))
        assertEquals(1.0f, lenses.first(), 0.01f)
    }

    @Test
    fun `physical ultrawide focal length triggers 0_5x preset even if logical minZoom is 1`() {
        // Device with physical ultra-wide lens (13mm)
        val ultrawideLens = createMockLens(isFront = false, focalLengths = floatArrayOf(13f))
        capabilities.setLensesForTesting(listOf(ultrawideLens))

        val lenses = capabilities.getAvailableLenses(
            isFront = false,
            logicalMinZoom = 0.5f,
            logicalMaxZoom = 10.0f
        )

        assertTrue("Should include ultra-wide preset when physical lens focal length < 22mm", lenses.contains(0.5f))
    }

    @Test
    fun `telephoto presets 2x and 5x adapt to logical max zoom`() {
        capabilities.setLensesForTesting(listOf(createMockLens(isFront = false)))

        val limitedLenses = capabilities.getAvailableLenses(
            isFront = false,
            logicalMinZoom = 1.0f,
            logicalMaxZoom = 3.0f
        )
        assertTrue("Should include 2.0x when maxZoom >= 2.0", limitedLenses.contains(2.0f))
        assertFalse("Should NOT include 5.0x when maxZoom is 3.0", limitedLenses.contains(5.0f))

        val fullLenses = capabilities.getAvailableLenses(
            isFront = false,
            logicalMinZoom = 1.0f,
            logicalMaxZoom = 10.0f
        )
        assertTrue("Should include 2.0x", fullLenses.contains(2.0f))
        assertTrue("Should include 5.0x when maxZoom >= 5.0", fullLenses.contains(5.0f))
    }

    @Test
    fun `front camera without ultrawide only shows standard presets`() {
        // Front camera typically 1x with 30mm focal length
        capabilities.setLensesForTesting(listOf(createMockLens(isFront = true, focalLengths = floatArrayOf(30f))))

        val frontLenses = capabilities.getAvailableLenses(
            isFront = true,
            logicalMinZoom = 1.0f,
            logicalMaxZoom = 4.0f
        )

        assertFalse("Front camera without ultra-wide should NOT include 0.5x", frontLenses.contains(0.5f))
        assertTrue("Front camera should include 1.0x", frontLenses.contains(1.0f))
        assertTrue("Front camera should include 2.0x when within maxZoom", frontLenses.contains(2.0f))
    }
}
