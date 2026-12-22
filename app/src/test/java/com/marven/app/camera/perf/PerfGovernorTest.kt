package com.marven.app.camera.perf

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PerfGovernorTest {

    @Test
    fun `initial state reflects device tier correctly`() {
        val lowGovernor = PerfGovernor(DeviceProfile.DeviceTier.LOW)
        assertEquals(3, lowGovernor.analysisSkip)
        assertEquals(AnalysisResolution(320, 240), lowGovernor.analysisResolution)
        assertEquals(3, lowGovernor.smoothingTaps)

        val midGovernor = PerfGovernor(DeviceProfile.DeviceTier.MID)
        assertEquals(2, midGovernor.analysisSkip)
        assertEquals(AnalysisResolution(480, 360), midGovernor.analysisResolution)
        assertEquals(5, midGovernor.smoothingTaps)

        val highGovernor = PerfGovernor(DeviceProfile.DeviceTier.HIGH)
        assertEquals(1, highGovernor.analysisSkip)
        assertEquals(AnalysisResolution(640, 480), highGovernor.analysisResolution)
        assertEquals(7, highGovernor.smoothingTaps)
    }

    @Test
    fun `high frame times trigger degradation`() {
        val governor = PerfGovernor(DeviceProfile.DeviceTier.HIGH)
        val initialSkip = governor.analysisSkip
        val initialTaps = governor.smoothingTaps

        // Report high frame times (> 24ms)
        repeat(15) {
            governor.reportFrameTime(35.0f)
        }

        assertTrue("EMA should exceed degrade threshold", governor.currentEmaMs > PerfGovernor.DEGRADE_THRESHOLD_MS)
        assertTrue("Skip should increase under heavy load", governor.analysisSkip > initialSkip)
        assertTrue("Smoothing taps should decrease under heavy load", governor.smoothingTaps < initialTaps)
    }

    @Test
    fun `low frame times trigger recovery after degradation`() {
        val governor = PerfGovernor(DeviceProfile.DeviceTier.HIGH)

        // Force degradation
        repeat(15) {
            governor.reportFrameTime(40.0f)
        }
        val degradedSkip = governor.analysisSkip
        assertTrue("Must be degraded first", degradedSkip > 1)

        // Report fast frame times (< 12ms)
        repeat(25) {
            governor.reportFrameTime(5.0f)
        }

        assertTrue("EMA should fall below recover threshold", governor.currentEmaMs < PerfGovernor.RECOVER_THRESHOLD_MS)
        assertTrue("Skip should recover downward", governor.analysisSkip < degradedSkip)
    }

    @Test
    fun `skip never exceeds maximum cap of 5`() {
        val governor = PerfGovernor(DeviceProfile.DeviceTier.LOW)

        repeat(50) {
            governor.reportFrameTime(100.0f)
        }

        assertTrue("Skip should be capped at 5", governor.analysisSkip <= 5)
        assertEquals(AnalysisResolution(160, 120), governor.analysisResolution)
        assertEquals(1, governor.smoothingTaps)
    }

    @Test
    fun `recovery never exceeds initial tier baseline`() {
        val governor = PerfGovernor(DeviceProfile.DeviceTier.MID)

        // Report super fast frames immediately
        repeat(30) {
            governor.reportFrameTime(2.0f)
        }

        // Mid baseline is skip=2, size=480x360, taps=5
        assertEquals(2, governor.analysisSkip)
        assertEquals(AnalysisResolution(480, 360), governor.analysisResolution)
        assertEquals(5, governor.smoothingTaps)
    }
}
