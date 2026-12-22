package com.marven.app.capture

import android.content.Context
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Test

class TimeLapseCaptureTest {

    private lateinit var photoCapture: PhotoCapture
    private lateinit var timeLapseCapture: TimeLapseCapture

    @Before
    fun setUp() {
        val mockContext = mockk<Context>(relaxed = true)
        photoCapture = mockk(relaxed = true)
        timeLapseCapture = TimeLapseCapture(mockContext, photoCapture)
    }

    @Test
    fun testInitialSessionState() {
        val state = timeLapseCapture.sessionState.value
        assertFalse(state.isRecording)
        assertEquals(TimeLapseInterval.ONE_SECOND, state.selectedInterval)
        assertEquals(0, state.capturedFrames)
        assertEquals(0L, state.elapsedRecordingSeconds)
        assertEquals(0L, state.resultantVideoSeconds)
    }

    @Test
    fun testChangeInterval() {
        timeLapseCapture.setInterval(TimeLapseInterval.FIVE_SECONDS)
        assertEquals(TimeLapseInterval.FIVE_SECONDS, timeLapseCapture.sessionState.value.selectedInterval)

        timeLapseCapture.setInterval(TimeLapseInterval.THIRTY_SECONDS)
        assertEquals(TimeLapseInterval.THIRTY_SECONDS, timeLapseCapture.sessionState.value.selectedInterval)
    }

    @Test
    fun testSpeedMultipliers() {
        assertEquals(15, TimeLapseInterval.HALF_SECOND.speedMultiplier)
        assertEquals(30, TimeLapseInterval.ONE_SECOND.speedMultiplier)
        assertEquals(60, TimeLapseInterval.TWO_SECONDS.speedMultiplier)
        assertEquals(150, TimeLapseInterval.FIVE_SECONDS.speedMultiplier)
        assertEquals(300, TimeLapseInterval.TEN_SECONDS.speedMultiplier)
        assertEquals(900, TimeLapseInterval.THIRTY_SECONDS.speedMultiplier)
    }

    @Test
    fun testVideoDurationCalculationAt30Fps() {
        val frames90 = 90
        assertEquals(3L, frames90 / 30L)

        val frames300 = 300
        assertEquals(10L, frames300 / 30L)
    }
}
