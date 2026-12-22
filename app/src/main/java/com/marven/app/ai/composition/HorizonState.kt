package com.marven.app.ai.composition

import kotlin.math.abs

data class HorizonState(
    val rollDegrees: Float = 0f,
    val pitchDegrees: Float = 0f,
    val isLevel: Boolean = false,
    val isSensorAvailable: Boolean = true
) {
    companion object {
        const val LEVEL_THRESHOLD_DEGREES = 1.0f

        fun compute(rollDegrees: Float, pitchDegrees: Float, isAvailable: Boolean = true): HorizonState {
            val level = isAvailable && abs(rollDegrees) <= LEVEL_THRESHOLD_DEGREES
            return HorizonState(
                rollDegrees = rollDegrees,
                pitchDegrees = pitchDegrees,
                isLevel = level,
                isSensorAvailable = isAvailable
            )
        }
    }
}
