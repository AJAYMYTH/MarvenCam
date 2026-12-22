package com.marven.app.settings

import org.junit.Assert.assertEquals
import org.junit.Test

class TimerOptionTest {

    @Test
    fun testTimerOptionSeconds() {
        assertEquals(0, TimerOption.OFF.seconds)
        assertEquals(3, TimerOption.TIMER_3S.seconds)
        assertEquals(5, TimerOption.TIMER_5S.seconds)
        assertEquals(10, TimerOption.TIMER_10S.seconds)
    }

    @Test
    fun testTimerOptionLabels() {
        assertEquals("Off", TimerOption.OFF.label)
        assertEquals("3s", TimerOption.TIMER_3S.label)
        assertEquals("5s", TimerOption.TIMER_5S.label)
        assertEquals("10s", TimerOption.TIMER_10S.label)
    }
}
