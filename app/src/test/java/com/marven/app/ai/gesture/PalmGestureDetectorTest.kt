package com.marven.app.ai.gesture

import org.junit.Assert.assertFalse
import org.junit.Test

class PalmGestureDetectorTest {

    @Test
    fun testInitialStateIsNotDetected() {
        val detector = PalmGestureDetector()
        assertFalse(detector.isPalmDetected.value)
    }

    @Test
    fun testResetClearsState() {
        val detector = PalmGestureDetector()
        detector.reset()
        assertFalse(detector.isPalmDetected.value)
    }
}
