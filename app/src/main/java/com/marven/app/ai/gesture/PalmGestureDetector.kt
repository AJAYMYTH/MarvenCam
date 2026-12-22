package com.marven.app.ai.gesture

import androidx.camera.core.ImageProxy
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs

@Singleton
class PalmGestureDetector @Inject constructor() {

    private val _isPalmDetected = MutableStateFlow(false)
    val isPalmDetected: StateFlow<Boolean> = _isPalmDetected.asStateFlow()

    private var frameCounter = 0
    private var consecutivePalmFrames = 0
    private var lastTriggerTime = 0L

    var onPalmGestureTriggered: (() -> Unit)? = null

    fun reset() {
        consecutivePalmFrames = 0
        _isPalmDetected.value = false
    }

    /**
     * Inspects frame buffers for open hand / palm gesture in front camera.
     */
    fun analyzeFrame(image: ImageProxy, isFrontCamera: Boolean, isEnabled: Boolean) {
        if (!isEnabled || !isFrontCamera) {
            consecutivePalmFrames = 0
            _isPalmDetected.value = false
            return
        }

        // Run every 3rd frame (~10 fps)
        if (frameCounter++ % 3 != 0) return

        // Respect 4-second cooldown after triggering
        val now = System.currentTimeMillis()
        if (now - lastTriggerTime < 4000L) {
            return
        }

        try {
            val planes = image.planes
            if (planes.size < 3) return

            val yBuffer = planes[0].buffer
            val yPixelStride = planes[0].pixelStride
            val yRowStride = planes[0].rowStride

            val uBuffer = planes[1].buffer
            val vBuffer = planes[2].buffer
            val uPixelStride = planes[1].pixelStride
            val uRowStride = planes[1].rowStride
            val vPixelStride = planes[2].pixelStride
            val vRowStride = planes[2].rowStride

            val width = image.width
            val height = image.height

            val grid = 20
            var palmSkinSamples = 0

            for (gy in 2 until grid - 2) {
                val y = (gy * (height - 1)) / (grid - 1)
                val yRowOffset = y * yRowStride
                val uRowOffset = (y / 2) * uRowStride
                val vRowOffset = (y / 2) * vRowStride

                for (gx in 2 until grid - 2) {
                    // Exclude center-center region (where the face usually sits)
                    val isCenterFace = gx in 7..12 && gy in 7..14
                    if (isCenterFace) continue

                    val x = (gx * (width - 1)) / (grid - 1)
                    val yIndex = yRowOffset + x * yPixelStride
                    if (yIndex >= yBuffer.remaining()) continue
                    val luma = yBuffer.get(yIndex).toInt() and 0xFF

                    val uIndex = uRowOffset + (x / 2) * uPixelStride
                    val vIndex = vRowOffset + (x / 2) * vPixelStride
                    if (uIndex >= uBuffer.remaining() || vIndex >= vBuffer.remaining()) continue

                    val u = uBuffer.get(uIndex).toInt() and 0xFF
                    val v = vBuffer.get(vIndex).toInt() and 0xFF

                    // Skin tone criteria
                    if (u in 95..128 && v in 135..175 && luma in 60..230) {
                        palmSkinSamples++
                    }
                }
            }

            // A raised hand/palm occupies between 16 and 70 skin samples in peripheral grid
            val isPalmCandidate = palmSkinSamples in 16..75

            if (isPalmCandidate) {
                consecutivePalmFrames++
                if (consecutivePalmFrames >= 3) {
                    _isPalmDetected.value = true
                    lastTriggerTime = now
                    consecutivePalmFrames = 0
                    onPalmGestureTriggered?.invoke()
                }
            } else {
                consecutivePalmFrames = 0
                _isPalmDetected.value = false
            }

        } catch (e: Exception) {
            // Safe fallback on buffer exceptions
        }
    }
}
