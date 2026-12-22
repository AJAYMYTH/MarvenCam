package com.marven.app.camera.skin

import android.graphics.RectF

/**
 * Normalized rectangle [0..1] representing bounding regions in upright coordinates.
 * Pure Kotlin data class to guarantee correct JVM test execution without Android framework stubs.
 */
data class NormalizedRect(
    val left: Float = 0f,
    val top: Float = 0f,
    val right: Float = 0f,
    val bottom: Float = 0f
) {
    fun toRectF(): RectF = RectF(left, top, right, bottom)
    val width: Float get() = (right - left).coerceAtLeast(0f)
    val height: Float get() = (bottom - top).coerceAtLeast(0f)
}

/**
 * Continuous statistics describing skin tone and face presence extracted
 * from the live camera YUV analysis stream.
 *
 * Adheres strictly to the requirement that skin tones are represented as
 * continuous numeric distributions (median Y, Cb, Cr), NEVER as discrete
 * categorical skin-type labels. Medians reject specular highlights and dark shadows.
 */
data class SkinStats(
    val medianY: Float,       // 0..255 luma
    val medianCb: Float,      // 0..255 blue-difference chroma
    val medianCr: Float,      // 0..255 red-difference chroma
    val faceCount: Int = 0,
    val hasValidSkin: Boolean = false,
    val faceBounds: NormalizedRect? = null,
    val timestampMs: Long = System.currentTimeMillis()
) {
    companion object {
        val EMPTY = SkinStats(
            medianY = 0f,
            medianCb = 0f,
            medianCr = 0f,
            faceCount = 0,
            hasValidSkin = false,
            faceBounds = null,
            timestampMs = 0L
        )
    }
}
