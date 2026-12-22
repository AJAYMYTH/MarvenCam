package com.marven.app.camera.pro

import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

data class ProFrameOverlay(
    val focusPoints: List<Pair<Float, Float>> = emptyList(),
    val zebraPoints: List<Pair<Float, Float>> = emptyList()
)

@Singleton
class ProImageAnalyzer @Inject constructor() : ImageAnalysis.Analyzer {

    private val _histogram = MutableStateFlow(FloatArray(64) { 0f })
    val histogram: StateFlow<FloatArray> = _histogram.asStateFlow()
    private val _overlay = MutableStateFlow(ProFrameOverlay())
    val overlay: StateFlow<ProFrameOverlay> = _overlay.asStateFlow()

    private var frameCounter = 0

    override fun analyze(image: ImageProxy) {
        try {
            analyzeFrame(image)
        } finally {
            image.close()
        }
    }

    fun analyzeFrame(image: ImageProxy) {
        // Sample every 2nd frame to minimize CPU usage while keeping smooth ~15-30fps histogram updates
        if (frameCounter++ % 2 != 0) {
            return
        }

        try {
            val planes = image.planes
            if (planes.isNotEmpty()) {
                val buffer = planes[0].buffer
                val pixelStride = planes[0].pixelStride
                val rowStride = planes[0].rowStride
                val width = image.width
                val height = image.height

                val bins = IntArray(64)
                var maxCount = 0
                val focusPoints = ArrayList<Pair<Float, Float>>(256)
                val zebraPoints = ArrayList<Pair<Float, Float>>(256)

                // Step by 4 horizontally and vertically for fast sampling
                val step = 4
                for (y in 0 until height step step) {
                    val rowOffset = y * rowStride
                    for (x in 0 until width step step) {
                        val index = rowOffset + x * pixelStride
                        if (index < buffer.remaining()) {
                        val luma = buffer.get(index).toInt() and 0xFF
                        if (luma > 240 && zebraPoints.size < 256) zebraPoints += x.toFloat() / width to y.toFloat() / height
                        if (x >= step && focusPoints.size < 256) {
                            val previous = buffer.get(rowOffset + (x - step) * pixelStride).toInt() and 0xFF
                            if (kotlin.math.abs(luma - previous) > 42) focusPoints += x.toFloat() / width to y.toFloat() / height
                        }
                            val bin = (luma * 64) / 256
                            bins[bin]++
                            if (bins[bin] > maxCount) {
                                maxCount = bins[bin]
                            }
                        }
                    }
                }

                // Normalize bins
                val normalized = FloatArray(64)
                if (maxCount > 0) {
                    for (i in 0 until 64) {
                        normalized[i] = bins[i].toFloat() / maxCount.toFloat()
                    }
                }
                _histogram.value = normalized
                _overlay.value = ProFrameOverlay(focusPoints, zebraPoints)
            }
        } catch (e: Exception) {
            // Frame analysis catch
        }
    }
}
