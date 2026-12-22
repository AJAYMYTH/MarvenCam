package com.marven.app.camera.skin

import android.graphics.PointF
import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.Face
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetector
import com.google.mlkit.vision.face.FaceDetectorOptions
import com.google.mlkit.vision.face.FaceLandmark
import com.marven.app.camera.perf.PerfGovernor
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton

/**
 * High-performance skin analyzer running exclusively on the background analysis stream.
 *
 * Uses ML Kit face detection configured for fast landmark tracking. Extracts 12x12 cheek
 * patches directly from raw Y/U/V byte buffers (without full-frame bitmap conversion).
 * Emits continuous SkinStats (median Y, Cb, Cr) and reports execution time to PerfGovernor.
 */
@Singleton
class SkinAnalyzer @Inject constructor(
    private val governor: PerfGovernor
) : ImageAnalysis.Analyzer {

    private val isBusy = AtomicBoolean(false)
    private var frameCounter = 0L

    private val _skinStats = MutableStateFlow(SkinStats.EMPTY)
    val skinStats: StateFlow<SkinStats> = _skinStats.asStateFlow()

    private val detector: FaceDetector by lazy {
        val options = FaceDetectorOptions.Builder()
            .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST)
            .setLandmarkMode(FaceDetectorOptions.LANDMARK_MODE_ALL)
            .enableTracking()
            .build()
        FaceDetection.getClient(options)
    }

    override fun analyze(image: ImageProxy) {
        try {
            analyzeFrame(image)
        } finally {
            image.close()
        }
    }

    /**
     * Analyzes image buffers without closing the image proxy.
     * Called by [com.marven.app.camera.CompositeImageAnalyzer] on the dedicated analysis thread.
     */
    @OptIn(ExperimentalGetImage::class)
    fun analyzeFrame(image: ImageProxy) {
        // Frame skipping guided by PerfGovernor
        val skip = governor.analysisSkip
        if (frameCounter++ % skip != 0L) {
            return
        }

        // Drop frame if analyzer is already busy (zero queued frames backlog)
        if (!isBusy.compareAndSet(false, true)) {
            return
        }

        val startTime = SystemClock.elapsedRealtime()

        try {
            val mediaImage = image.image ?: return
            val rotationDegrees = image.imageInfo.rotationDegrees

            // Direct YUV InputImage wrapping mediaImage (zero-copy, no bitmap conversion)
            val inputImage = InputImage.fromMediaImage(mediaImage, rotationDegrees)

            // Synchronous await on dedicated background analysis thread with 400ms timeout
            val facesTask = detector.process(inputImage)
            val faces: List<Face> = Tasks.await(facesTask, 400, TimeUnit.MILLISECONDS)

            if (faces.isEmpty()) {
                if (_skinStats.value != SkinStats.EMPTY) {
                    _skinStats.value = SkinStats.EMPTY
                }
                return
            }

            // Target the most prominent face (largest bounding box area)
            val primaryFace = faces.maxByOrNull { it.boundingBox.width() * it.boundingBox.height() } ?: faces.first()

            val leftCheekLandmark = primaryFace.getLandmark(FaceLandmark.LEFT_CHEEK)?.position
            val rightCheekLandmark = primaryFace.getLandmark(FaceLandmark.RIGHT_CHEEK)?.position

            val box = primaryFace.boundingBox
            val leftCheekPoint = leftCheekLandmark ?: PointF(
                box.left + box.width() * 0.30f,
                box.top + box.height() * 0.55f
            )
            val rightCheekPoint = rightCheekLandmark ?: PointF(
                box.left + box.width() * 0.70f,
                box.top + box.height() * 0.55f
            )

            // Map upright coordinates back to raw buffer indices
            val bufferLeft = CoordinateMapper.mapUprightToBuffer(
                uprightX = leftCheekPoint.x,
                uprightY = leftCheekPoint.y,
                bufferWidth = image.width,
                bufferHeight = image.height,
                rotationDegrees = rotationDegrees
            )

            val bufferRight = CoordinateMapper.mapUprightToBuffer(
                uprightX = rightCheekPoint.x,
                uprightY = rightCheekPoint.y,
                bufferWidth = image.width,
                bufferHeight = image.height,
                rotationDegrees = rotationDegrees
            )

            // Direct 12x12 patch YUV sampling (median Y, Cb, Cr)
            val sampledStats = YuvSampler.sampleCheeks(
                image = image,
                centers = listOf(bufferLeft, bufferRight)
            )

            val (uprightW, uprightH) = CoordinateMapper.getUprightDimensions(
                bufferWidth = image.width,
                bufferHeight = image.height,
                rotationDegrees = rotationDegrees
            )
            val normalizedBounds = CoordinateMapper.toNormalizedUprightRect(
                uprightRect = box,
                uprightWidth = uprightW,
                uprightHeight = uprightH
            )

            _skinStats.value = sampledStats.copy(
                faceCount = faces.size,
                faceBounds = normalizedBounds
            )
        } catch (e: Exception) {
            // Task cancellation, timeout, or frame buffer release
        } finally {
            val durationMs = (SystemClock.elapsedRealtime() - startTime).toFloat()
            governor.reportFrameTime(durationMs)
            isBusy.set(false)
        }
    }
}
