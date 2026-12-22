package com.marven.app.ai.composition

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HorizonStateTest {

    @Test
    fun testLevelCalculationWithinThreshold() {
        val stateZero = HorizonState.compute(rollDegrees = 0.0f, pitchDegrees = 0.0f)
        assertTrue(stateZero.isLevel)
        assertEquals(0.0f, stateZero.rollDegrees, 0.001f)

        val stateWithinPositive = HorizonState.compute(rollDegrees = 0.8f, pitchDegrees = 5.0f)
        assertTrue(stateWithinPositive.isLevel)

        val stateWithinNegative = HorizonState.compute(rollDegrees = -0.95f, pitchDegrees = -3.0f)
        assertTrue(stateWithinNegative.isLevel)

        val stateExactThreshold = HorizonState.compute(rollDegrees = 1.0f, pitchDegrees = 0f)
        assertTrue(stateExactThreshold.isLevel)
    }

    @Test
    fun testTiltedStateExceedsThreshold() {
        val stateTiltedPositive = HorizonState.compute(rollDegrees = 1.2f, pitchDegrees = 2.0f)
        assertFalse(stateTiltedPositive.isLevel)

        val stateTiltedNegative = HorizonState.compute(rollDegrees = -4.5f, pitchDegrees = 0.0f)
        assertFalse(stateTiltedNegative.isLevel)

        val stateSteepTilt = HorizonState.compute(rollDegrees = 45.0f, pitchDegrees = 10.0f)
        assertFalse(stateSteepTilt.isLevel)
    }

    @Test
    fun testSensorUnavailableNeverLevel() {
        val state = HorizonState.compute(rollDegrees = 0.0f, pitchDegrees = 0.0f, isAvailable = false)
        assertFalse(state.isLevel)
        assertFalse(state.isSensorAvailable)
    }
}
