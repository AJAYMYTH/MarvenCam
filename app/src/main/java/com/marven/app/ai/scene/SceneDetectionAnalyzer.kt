package com.marven.app.ai.scene

import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.LinkedList
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs
import kotlin.math.sqrt

@Singleton
class SceneDetectionAnalyzer @Inject constructor() : ImageAnalysis.Analyzer {

    private val _detectedScene = MutableStateFlow(DetectedScene.NONE)
    val detectedScene: StateFlow<DetectedScene> = _detectedScene.asStateFlow()

    private var frameCounter = 0
    private val historyWindowSize = 5
    private val classificationHistory = LinkedList<DetectedScene>()

    fun reset() {
        classificationHistory.clear()
        _detectedScene.value = DetectedScene.NONE
    }

    override fun analyze(image: ImageProxy) {
        try {
            analyzeFrame(image)
        } finally {
            image.close()
        }
    }

    /**
     * Analyzes image frame buffers without closing the image proxy.
     * Enables composite analysis across multiple analyzers on the same frame.
     */
    fun analyzeFrame(image: ImageProxy) {
        // Run analysis on every 3rd frame (~10 fps on standard 30fps preview)
        if (frameCounter++ % 3 != 0) {
            return
        }

        try {
            val planes = image.planes
            if (planes.isEmpty()) return

            val yPlane = planes[0]
            val yBuffer = yPlane.buffer
            val yPixelStride = yPlane.pixelStride
            val yRowStride = yPlane.rowStride

            val hasChroma = planes.size >= 3
            val uPlane = if (hasChroma) planes[1] else null
            val vPlane = if (hasChroma) planes[2] else null
            val uBuffer = uPlane?.buffer
            val vBuffer = vPlane?.buffer
            val uPixelStride = uPlane?.pixelStride ?: 1
            val uRowStride = uPlane?.rowStride ?: 0
            val vPixelStride = vPlane?.pixelStride ?: 1
            val vRowStride = vPlane?.rowStride ?: 0

            val width = image.width
            val height = image.height

            // 16 x 16 sample grid
            val gridDim = 16
            var totalLuma = 0L
            var topHalfLuma = 0L
            var bottomHalfLuma = 0L
            var totalU = 0L
            var totalV = 0L
            var topHalfU = 0L
            var topHalfV = 0L
            var bottomHalfU = 0L
            var bottomHalfV = 0L

            var centerSkinToneMatches = 0
            var centerSamplesCount = 0
            var highContrastEdges = 0
            var totalDistFromNeutral = 0.0

            val sampleMatrix = Array(gridDim) { IntArray(gridDim) }

            for (gy in 0 until gridDim) {
                val y = (gy * (height - 1)) / (gridDim - 1)
                val yRowOffset = y * yRowStride

                val uY = y / 2
                val uRowOffset = uY * uRowStride
                val vY = y / 2
                val vRowOffset = vY * vRowStride

                val isTopHalf = gy < gridDim / 2

                for (gx in 0 until gridDim) {
                    val x = (gx * (width - 1)) / (gridDim - 1)
                    val yIndex = yRowOffset + x * yPixelStride
                    val luma = if (yIndex < yBuffer.remaining()) {
                        yBuffer.get(yIndex).toInt() and 0xFF
                    } else 128
                    sampleMatrix[gy][gx] = luma

                    totalLuma += luma
                    if (isTopHalf) topHalfLuma += luma else bottomHalfLuma += luma

                    var uVal = 128
                    var vVal = 128
                    if (hasChroma && uBuffer != null && vBuffer != null) {
                        val uX = x / 2
                        val uIndex = uRowOffset + uX * uPixelStride
                        if (uIndex < uBuffer.remaining()) {
                            uVal = uBuffer.get(uIndex).toInt() and 0xFF
                        }
                        val vX = x / 2
                        val vIndex = vRowOffset + vX * vPixelStride
                        if (vIndex < vBuffer.remaining()) {
                            vVal = vBuffer.get(vIndex).toInt() and 0xFF
                        }
                    }

                    totalU += uVal
                    totalV += vVal
                    if (isTopHalf) {
                        topHalfU += uVal
                        topHalfV += vVal
                    } else {
                        bottomHalfU += uVal
                        bottomHalfV += vVal
                    }

                    val chromaDist = sqrt(
                        ((uVal - 128).toDouble() * (uVal - 128)) +
                                ((vVal - 128).toDouble() * (vVal - 128))
                    )
                    totalDistFromNeutral += chromaDist

                    // Center 50% bounding region (gx 4..11, gy 4..11)
                    if (gx in 4..11 && gy in 4..11) {
                        centerSamplesCount++
                        // Skin tone check in YUV/CbCr: U in [90..130], V in [135..175], luma in [50..235]
                        if (uVal in 90..130 && vVal in 135..175 && luma in 50..235) {
                            centerSkinToneMatches++
                        }
                    }
                }
            }

            // High contrast transitions (horizontal & vertical differences)
            for (gy in 0 until gridDim) {
                for (gx in 0 until gridDim) {
                    if (gx + 1 < gridDim) {
                        val diffH = abs(sampleMatrix[gy][gx] - sampleMatrix[gy][gx + 1])
                        if (diffH > 70) highContrastEdges++
                    }
                    if (gy + 1 < gridDim) {
                        val diffV = abs(sampleMatrix[gy][gx] - sampleMatrix[gy + 1][gx])
                        if (diffV > 70) highContrastEdges++
                    }
                }
            }

            val totalSamples = gridDim * gridDim
            val halfSamples = totalSamples / 2

            val metrics = FrameSceneMetrics(
                avgLuma = totalLuma.toFloat() / totalSamples,
                topHalfAvgLuma = topHalfLuma.toFloat() / halfSamples,
                bottomHalfAvgLuma = bottomHalfLuma.toFloat() / halfSamples,
                avgU = totalU.toFloat() / totalSamples,
                avgV = totalV.toFloat() / totalSamples,
                topHalfAvgU = topHalfU.toFloat() / halfSamples,
                topHalfAvgV = topHalfV.toFloat() / halfSamples,
                bottomHalfAvgU = bottomHalfU.toFloat() / halfSamples,
                bottomHalfAvgV = bottomHalfV.toFloat() / halfSamples,
                centerSkinToneRatio = if (centerSamplesCount > 0) {
                    centerSkinToneMatches.toFloat() / centerSamplesCount
                } else 0f,
                highContrastEdgeCount = highContrastEdges,
                saturation = (totalDistFromNeutral / totalSamples).toFloat()
            )

            val rawCandidate = SceneClassifier.classify(metrics)
            updateDebouncedScene(rawCandidate)

        } catch (e: Exception) {
            // Frame analysis catch
        }
    }

    private fun updateDebouncedScene(candidate: DetectedScene) {
        classificationHistory.addLast(candidate)
        if (classificationHistory.size > historyWindowSize) {
            classificationHistory.removeFirst()
        }

        // Count occurrences in sliding window
        val frequencyMap = classificationHistory.groupingBy { it }.eachCount()
        val majorityEntry = frequencyMap.maxByOrNull { it.value }

        // Require at least 3 identical classifications out of 5 frames to switch
        if (majorityEntry != null && majorityEntry.value >= 3) {
            if (_detectedScene.value != majorityEntry.key) {
                _detectedScene.value = majorityEntry.key
            }
        }
    }
}
