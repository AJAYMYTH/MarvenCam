package com.marven.app.camera.pro

import android.content.Context
import android.util.Range
import com.marven.app.camera.CameraCapabilities
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class ProCameraControllerTest {

    private lateinit var capabilities: CameraCapabilities
    private lateinit var proCameraController: ProCameraController

    @Before
    fun setUp() {
        val mockContext = mockk<Context>(relaxed = true)
        val mockExtensionsController = mockk<com.marven.app.camera.extensions.ExtensionsController>(relaxed = true)
        capabilities = CameraCapabilities(mockContext, mockExtensionsController)
        proCameraController = ProCameraController(capabilities)
    }

    @Test
    fun testInitialStateIsFullAuto() {
        val state = proCameraController.proState.value
        assertTrue(state.iso.isAuto)
        assertTrue(state.shutterSpeed.isAuto)
        assertTrue(state.manualFocus.isAuto)
        assertEquals(WhiteBalanceMode.AUTO, state.whiteBalance)
        assertTrue(state.overlays.histogramEnabled)
        assertFalse(state.overlays.focusPeakingEnabled)
        assertFalse(state.overlays.zebraEnabled)
        assertFalse(state.isRawEnabled)
    }

    @Test
    fun testSetIsoAndResetAuto() {
        proCameraController.setIso(null, 800)
        var state = proCameraController.proState.value
        assertFalse(state.iso.isAuto)
        assertEquals(800, state.iso.currentIso)

        proCameraController.setIsoAuto(null)
        state = proCameraController.proState.value
        assertTrue(state.iso.isAuto)
    }

    @Test
    fun testShutterSpeedDisplayFormatting() {
        val fastShutter = ShutterSpeedState(isAuto = false, currentExposureNs = 10_000_000L) // 1/100s
        assertEquals("1/100s", fastShutter.displayString)

        val veryFastShutter = ShutterSpeedState(isAuto = false, currentExposureNs = 1_000_000L) // 1/1000s
        assertEquals("1/1000s", veryFastShutter.displayString)

        val longShutter = ShutterSpeedState(isAuto = false, currentExposureNs = 2_000_000_000L) // 2.0s
        assertEquals("2.0s", longShutter.displayString)

        val autoShutter = ShutterSpeedState(isAuto = true)
        assertEquals("Auto", autoShutter.displayString)
    }

    @Test
    fun testSetFocusAndResetAuto() {
        proCameraController.setManualFocusDistance(null, 3.5f)
        var state = proCameraController.proState.value
        assertFalse(state.manualFocus.isAuto)
        assertEquals(3.5f, state.manualFocus.focusDistance, 0.01f)

        proCameraController.setFocusAuto(null)
        state = proCameraController.proState.value
        assertTrue(state.manualFocus.isAuto)
    }

    @Test
    fun testWhiteBalanceSelection() {
        proCameraController.setWhiteBalance(null, WhiteBalanceMode.DAYLIGHT)
        assertEquals(WhiteBalanceMode.DAYLIGHT, proCameraController.proState.value.whiteBalance)

        proCameraController.setWhiteBalance(null, WhiteBalanceMode.TUNGSTEN)
        assertEquals(WhiteBalanceMode.TUNGSTEN, proCameraController.proState.value.whiteBalance)
    }

    @Test
    fun testOverlayToggles() {
        // Histogram defaults to true, toggles to false
        proCameraController.toggleHistogram()
        assertFalse(proCameraController.proState.value.overlays.histogramEnabled)

        proCameraController.toggleFocusPeaking()
        assertTrue(proCameraController.proState.value.overlays.focusPeakingEnabled)

        proCameraController.toggleZebra()
        assertTrue(proCameraController.proState.value.overlays.zebraEnabled)
    }

    @Test
    fun testResetToFullAuto() {
        proCameraController.setIso(null, 1600)
        proCameraController.setShutterSpeed(null, 5_000_000L)
        proCameraController.setManualFocusDistance(null, 4.0f)
        proCameraController.setWhiteBalance(null, WhiteBalanceMode.CLOUDY)

        proCameraController.resetToFullAuto(null)
        val state = proCameraController.proState.value
        assertTrue(state.iso.isAuto)
        assertTrue(state.shutterSpeed.isAuto)
        assertTrue(state.manualFocus.isAuto)
        assertEquals(WhiteBalanceMode.AUTO, state.whiteBalance)
    }
}
