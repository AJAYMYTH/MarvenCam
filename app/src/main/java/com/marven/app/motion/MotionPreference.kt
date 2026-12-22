package com.marven.app.motion

/**
 * Controls the animation level across UI chrome to ensure high responsiveness,
 * especially optimizing smooth experience on lower-end devices.
 * Camera preview, shutter latency, and hardware captures are never affected.
 */
enum class MotionPreference {
    FULL,
    REDUCED,
    OFF
}