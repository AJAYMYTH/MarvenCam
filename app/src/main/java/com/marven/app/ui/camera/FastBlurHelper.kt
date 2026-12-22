package com.marven.app.ui.camera

import android.graphics.Bitmap
import android.util.Log

object FastBlurHelper {
    private const val TAG = "FastBlurHelper"

    /**
     * Creates a smooth blurred thumbnail for freeze-frame transition during camera rebind.
     * Uses bilinear downscaling and upscaling for fast execution (< 5ms) on all devices.
     */
    fun createBlurredFrame(source: Bitmap?): Bitmap? {
        if (source == null || source.isRecycled) return null
        return try {
            val scale = 0.125f // 1/8 scale
            val w = (source.width * scale).toInt().coerceAtLeast(16)
            val h = (source.height * scale).toInt().coerceAtLeast(16)
            val downscaled = Bitmap.createScaledBitmap(source, w, h, true)
            Bitmap.createScaledBitmap(downscaled, source.width, source.height, true).also {
                if (downscaled !== it && !downscaled.isRecycled) {
                    downscaled.recycle()
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to create blurred frame for transition", e)
            null
        }
    }
}
