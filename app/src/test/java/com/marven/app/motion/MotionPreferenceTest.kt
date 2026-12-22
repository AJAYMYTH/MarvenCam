package com.marven.app.motion

import org.junit.Assert.assertEquals
import org.junit.Test

class MotionPreferenceTest {

    @Test
    fun testMotionPreferenceValues() {
        val values = MotionPreference.values()
        assertEquals(3, values.size)
        assertEquals(MotionPreference.FULL, values[0])
        assertEquals(MotionPreference.REDUCED, values[1])
        assertEquals(MotionPreference.OFF, values[2])
    }

    @Test
    fun testMotionPreferenceCycle() {
        fun next(current: MotionPreference): MotionPreference = when (current) {
            MotionPreference.FULL -> MotionPreference.REDUCED
            MotionPreference.REDUCED -> MotionPreference.OFF
            MotionPreference.OFF -> MotionPreference.FULL
        }

        assertEquals(MotionPreference.REDUCED, next(MotionPreference.FULL))
        assertEquals(MotionPreference.OFF, next(MotionPreference.REDUCED))
        assertEquals(MotionPreference.FULL, next(MotionPreference.OFF))
    }
}