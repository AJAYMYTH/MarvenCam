package com.marven.app.ai.scene

import com.marven.app.camera.CameraMode
import org.junit.Assert.assertEquals
import org.junit.Test

class SceneClassifierTest {

    @Test
    fun testLowLightClassification() {
        val lowLightMetrics = FrameSceneMetrics(
            avgLuma = 25f,
            topHalfAvgLuma = 28f,
            bottomHalfAvgLuma = 22f,
            avgU = 128f,
            avgV = 128f,
            topHalfAvgU = 128f,
            topHalfAvgV = 128f,
            bottomHalfAvgU = 128f,
            bottomHalfAvgV = 128f,
            centerSkinToneRatio = 0f,
            highContrastEdgeCount = 5,
            saturation = 2f
        )
        val scene = SceneClassifier.classify(lowLightMetrics)
        assertEquals(DetectedScene.LOW_LIGHT, scene)
        assertEquals(CameraMode.Night, scene.recommendedMode)
    }

    @Test
    fun testDocumentClassification() {
        val docMetrics = FrameSceneMetrics(
            avgLuma = 180f,
            topHalfAvgLuma = 185f,
            bottomHalfAvgLuma = 175f,
            avgU = 128f,
            avgV = 127f,
            topHalfAvgU = 128f,
            topHalfAvgV = 128f,
            bottomHalfAvgU = 128f,
            bottomHalfAvgV = 127f,
            centerSkinToneRatio = 0f,
            highContrastEdgeCount = 48,
            saturation = 4f
        )
        val scene = SceneClassifier.classify(docMetrics)
        assertEquals(DetectedScene.DOCUMENT, scene)
        assertEquals(CameraMode.Document, scene.recommendedMode)
    }

    @Test
    fun testPortraitClassification() {
        val portraitMetrics = FrameSceneMetrics(
            avgLuma = 130f,
            topHalfAvgLuma = 135f,
            bottomHalfAvgLuma = 125f,
            avgU = 110f,
            avgV = 150f,
            topHalfAvgU = 110f,
            topHalfAvgV = 150f,
            bottomHalfAvgU = 112f,
            bottomHalfAvgV = 148f,
            centerSkinToneRatio = 0.35f,
            highContrastEdgeCount = 12,
            saturation = 18f
        )
        val scene = SceneClassifier.classify(portraitMetrics)
        assertEquals(DetectedScene.PORTRAIT, scene)
        assertEquals(CameraMode.Portrait, scene.recommendedMode)
    }

    @Test
    fun testSunsetClassification() {
        val sunsetMetrics = FrameSceneMetrics(
            avgLuma = 110f,
            topHalfAvgLuma = 145f,
            bottomHalfAvgLuma = 75f,
            avgU = 120f,
            avgV = 142f,
            topHalfAvgU = 118f,
            topHalfAvgV = 145f,
            bottomHalfAvgU = 122f,
            bottomHalfAvgV = 138f,
            centerSkinToneRatio = 0.02f,
            highContrastEdgeCount = 10,
            saturation = 20f
        )
        val scene = SceneClassifier.classify(sunsetMetrics)
        assertEquals(DetectedScene.SUNSET, scene)
    }

    @Test
    fun testFoodClassification() {
        val foodMetrics = FrameSceneMetrics(
            avgLuma = 140f,
            topHalfAvgLuma = 142f,
            bottomHalfAvgLuma = 138f,
            avgU = 118f,
            avgV = 148f,
            topHalfAvgU = 120f,
            topHalfAvgV = 146f,
            bottomHalfAvgU = 116f,
            bottomHalfAvgV = 150f,
            centerSkinToneRatio = 0.05f,
            highContrastEdgeCount = 24,
            saturation = 22f
        )
        val scene = SceneClassifier.classify(foodMetrics)
        assertEquals(DetectedScene.FOOD, scene)
    }

    @Test
    fun testLandscapeClassification() {
        val landscapeMetrics = FrameSceneMetrics(
            avgLuma = 125f,
            topHalfAvgLuma = 150f,
            bottomHalfAvgLuma = 100f,
            avgU = 120f,
            avgV = 120f,
            topHalfAvgU = 124f,
            topHalfAvgV = 122f,
            bottomHalfAvgU = 115f,
            bottomHalfAvgV = 118f,
            centerSkinToneRatio = 0.01f,
            highContrastEdgeCount = 8,
            saturation = 12f
        )
        val scene = SceneClassifier.classify(landscapeMetrics)
        assertEquals(DetectedScene.LANDSCAPE, scene)
    }

    @Test
    fun testStandardNeutralClassification() {
        val neutralMetrics = FrameSceneMetrics(
            avgLuma = 128f,
            topHalfAvgLuma = 128f,
            bottomHalfAvgLuma = 128f,
            avgU = 128f,
            avgV = 128f,
            topHalfAvgU = 128f,
            topHalfAvgV = 128f,
            bottomHalfAvgU = 128f,
            bottomHalfAvgV = 128f,
            centerSkinToneRatio = 0.05f,
            highContrastEdgeCount = 8,
            saturation = 2f
        )
        val scene = SceneClassifier.classify(neutralMetrics)
        assertEquals(DetectedScene.NONE, scene)
    }
}
