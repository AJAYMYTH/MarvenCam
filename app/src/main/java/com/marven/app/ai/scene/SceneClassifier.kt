package com.marven.app.ai.scene

import kotlin.math.abs

/**
 * Metric snapshot extracted from downsampled YUV frame analysis.
 */
data class FrameSceneMetrics(
    val avgLuma: Float,
    val topHalfAvgLuma: Float,
    val bottomHalfAvgLuma: Float,
    val avgU: Float,
    val avgV: Float,
    val topHalfAvgU: Float,
    val topHalfAvgV: Float,
    val bottomHalfAvgU: Float,
    val bottomHalfAvgV: Float,
    val centerSkinToneRatio: Float,
    val highContrastEdgeCount: Int,
    val saturation: Float
)

object SceneClassifier {

    /**
     * Classifies frame metrics into a candidate scene type.
     */
    fun classify(metrics: FrameSceneMetrics): DetectedScene {
        // 1. Extreme low-light condition
        if (metrics.avgLuma < 42f) {
            return DetectedScene.LOW_LIGHT
        }

        // 2. High-contrast text document / paper on desk
        // Characterized by bright background, neutral chroma, and high transition edges
        if (metrics.avgLuma in 85f..240f &&
            metrics.highContrastEdgeCount >= 32 &&
            abs(metrics.avgU - 128f) < 18f &&
            abs(metrics.avgV - 128f) < 18f
        ) {
            return DetectedScene.DOCUMENT
        }

        // 3. Portrait: Subject with human skin tones centered in frame
        if (metrics.centerSkinToneRatio >= 0.22f && metrics.avgLuma in 50f..225f) {
            return DetectedScene.PORTRAIT
        }

        // 4. Sunset / Sunrise:
        // Top half significantly brighter than bottom, top half warm (V > 135, U < 128)
        if (metrics.topHalfAvgLuma > 105f &&
            metrics.topHalfAvgV > 136f &&
            metrics.topHalfAvgU < 127f &&
            (metrics.topHalfAvgLuma - metrics.bottomHalfAvgLuma) > 20f
        ) {
            return DetectedScene.SUNSET
        }

        // 5. Food: Close-up warm saturation with moderate edge textures
        if (metrics.avgV > 136f &&
            metrics.centerSkinToneRatio < 0.12f &&
            metrics.highContrastEdgeCount in 14..45 &&
            metrics.avgLuma in 65f..215f &&
            metrics.saturation > 15f
        ) {
            return DetectedScene.FOOD
        }

        // 6. Landscape: Sky in top half (cool or neutral bright) and ground/greenery in bottom
        if (metrics.topHalfAvgLuma > 115f &&
            (metrics.topHalfAvgLuma - metrics.bottomHalfAvgLuma) > 15f &&
            metrics.centerSkinToneRatio < 0.10f &&
            (metrics.bottomHalfAvgU < 125f || metrics.bottomHalfAvgV < 125f)
        ) {
            return DetectedScene.LANDSCAPE
        }

        return DetectedScene.NONE
    }
}
