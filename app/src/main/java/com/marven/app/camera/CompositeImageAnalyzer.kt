package com.marven.app.camera

import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.marven.app.ai.gesture.PalmGestureDetector
import com.marven.app.ai.scene.SceneDetectionAnalyzer
import com.marven.app.camera.pro.ProImageAnalyzer
import com.marven.app.camera.skin.SkinAnalyzer
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Composite frame analyzer that routes frames to ProImageAnalyzer (histogram),
 * SceneDetectionAnalyzer (smart scene detection), PalmGestureDetector (hands-free capture),
 * and SkinAnalyzer (skin stats extraction) without duplicate use cases or double frame closing.
 */
@Singleton
class CompositeImageAnalyzer @Inject constructor(
    val proImageAnalyzer: ProImageAnalyzer,
    val sceneDetectionAnalyzer: SceneDetectionAnalyzer,
    val palmGestureDetector: PalmGestureDetector,
    val skinAnalyzer: SkinAnalyzer
) : ImageAnalysis.Analyzer {

    @Volatile
    var isProEnabled: Boolean = false

    @Volatile
    var isSceneDetectionEnabled: Boolean = true

    @Volatile
    var isPalmGestureEnabled: Boolean = true

    @Volatile
    var isSkinAnalysisEnabled: Boolean = true

    @Volatile
    var isFrontCamera: Boolean = false

    override fun analyze(image: ImageProxy) {
        try {
            if (isProEnabled) {
                proImageAnalyzer.analyzeFrame(image)
            }
            if (isSceneDetectionEnabled) {
                sceneDetectionAnalyzer.analyzeFrame(image)
            }
            if (isSkinAnalysisEnabled) {
                skinAnalyzer.analyzeFrame(image)
            }
            if (isPalmGestureEnabled && isFrontCamera) {
                palmGestureDetector.analyzeFrame(image, isFrontCamera, isPalmGestureEnabled)
            }
        } catch (e: Exception) {
            // Log/catch frame errors gracefully
        } finally {
            image.close()
        }
    }
}
