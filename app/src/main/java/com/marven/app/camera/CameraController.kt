package com.marven.app.camera

import android.content.Context
import android.hardware.camera2.CaptureRequest
import android.util.Log
import androidx.annotation.OptIn
import androidx.camera.camera2.interop.Camera2CameraControl
import androidx.camera.camera2.interop.CaptureRequestOptions
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.Preview
import androidx.camera.core.UseCase
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FallbackStrategy
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.VideoCapture
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import com.marven.app.camera.extensions.ExtensionsController
import com.marven.app.camera.pro.ProCameraController
import com.marven.app.camera.pro.ProImageAnalyzer
import com.marven.app.settings.AspectRatioOption
import com.marven.app.settings.CameraSettings
import com.marven.app.settings.QualityPreset
import com.marven.app.settings.VideoResolution
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.Executor
import javax.inject.Inject
import javax.inject.Singleton

enum class FlashMode {
    OFF,
    ON,
    AUTO
}

@Singleton
class CameraController @Inject constructor(
    @ApplicationContext private val context: Context,
    val focusController: FocusController,
    val exposureController: ExposureController,
    val lensController: LensController,
    val capabilities: CameraCapabilities,
    val proCameraController: ProCameraController,
    val proImageAnalyzer: ProImageAnalyzer,
    val extensionsController: ExtensionsController,
    val compositeImageAnalyzer: CompositeImageAnalyzer
) {
    private val TAG = "CameraController"
    private var cameraProvider: ProcessCameraProvider? = null
    private var camera: Camera? = null

    var preview: Preview? = null
        private set
    var imageCapture: ImageCapture? = null
        private set
    var videoCapture: VideoCapture<Recorder>? = null
        private set
    var imageAnalysis: ImageAnalysis? = null
        private set

    private val mainExecutor: Executor = ContextCompat.getMainExecutor(context)
    private val analysisExecutor: java.util.concurrent.ExecutorService = java.util.concurrent.Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "MythCamera-Analysis").apply {
            isDaemon = true
            priority = Thread.NORM_PRIORITY - 1
        }
    }
    private var currentSurfaceProvider: Preview.SurfaceProvider? = null
    private var currentLifecycleOwner: LifecycleOwner? = null
    private var currentSettings: CameraSettings = CameraSettings()

    private val _flashMode = MutableStateFlow(FlashMode.AUTO)
    val flashMode: StateFlow<FlashMode> = _flashMode.asStateFlow()

    private val _currentMode = MutableStateFlow<CameraMode>(CameraMode.Photo)
    val currentMode: StateFlow<CameraMode> = _currentMode.asStateFlow()
    val isFrontCamera: Boolean get() = lensController.currentLensFacing.value == CameraSelector.LENS_FACING_FRONT

    /**
     * Tracks the settings that were used to build the current cached use cases.
     * When these haven't changed, Preview and ImageCapture are reused as-is.
     */
    private var cachedAspectRatio: AspectRatioOption? = null
    private var cachedPhotoQuality: QualityPreset? = null
    private var cachedVideoResolution: VideoResolution? = null
    private var cachedLensFacing: Int? = null
    private var currentSelector: CameraSelector? = null

    private var isConcurrentCaptureSupported: Boolean = false
    private var isSupersetBound: Boolean = false

    init {
        ensureProvider {
            currentLifecycleOwner?.let { owner ->
                bindCamera(owner, currentSettings)
            }
        }
    }

    private fun ensureProvider(onReady: (ProcessCameraProvider) -> Unit) {
        val existing = cameraProvider
        if (existing != null) {
            onReady(existing)
            return
        }

        val future = ProcessCameraProvider.getInstance(context)
        future.addListener({
            try {
                val provider = future.get()
                cameraProvider = provider
                extensionsController.initializeAsync(provider) {
                    onReady(provider)
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to get ProcessCameraProvider", e)
            }
        }, mainExecutor)
    }

    private fun isVideoMode(mode: CameraMode): Boolean {
        return when (mode) {
            is CameraMode.Video, is CameraMode.SlowMotion, is CameraMode.TimeLapse -> true
            else -> false
        }
    }

    /**
     * Returns true if the core use cases (Preview, ImageCapture, VideoCapture) need to be
     * rebuilt because hardware-affecting settings changed.
     */
    private fun needsUseCaseRecreation(settings: CameraSettings): Boolean {
        val lensFacing = lensController.currentLensFacing.value
        return preview == null ||
                imageCapture == null ||
                videoCapture == null ||
                settings.aspectRatio != cachedAspectRatio ||
                settings.photoQuality != cachedPhotoQuality ||
                settings.videoResolution != cachedVideoResolution ||
                lensFacing != cachedLensFacing
    }

    /**
     * Creates or recreates the core use cases (Preview, ImageCapture, VideoCapture, ImageAnalysis)
     * only when hardware-affecting settings change. Otherwise, the existing instances are reused.
     */
    private fun ensureUseCases(settings: CameraSettings) {
        if (!needsUseCaseRecreation(settings)) {
            // Reuse existing use cases — only update dynamic properties
            updateDynamicProperties(settings)
            return
        }

        val lensFacing = lensController.currentLensFacing.value

        // 1. Aspect Ratio & Resolution Strategy
        val aspectStrategy = when (settings.aspectRatio) {
            AspectRatioOption.RATIO_16_9 -> AspectRatioStrategy.RATIO_16_9_FALLBACK_AUTO_STRATEGY
            else -> AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY
        }
        val resolutionSelector = ResolutionSelector.Builder()
            .setAspectRatioStrategy(aspectStrategy)
            .build()

        // 2. Preview UseCase
        val newPreview = Preview.Builder()
            .setResolutionSelector(resolutionSelector)
            .build()
        currentSurfaceProvider?.let { newPreview.setSurfaceProvider(it) }
        preview = newPreview

        // 3. ImageCapture with Quality Settings
        val captureMode = when (settings.photoQuality) {
            QualityPreset.HIGH -> ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY
            QualityPreset.MEDIUM -> ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY
            QualityPreset.LOW -> ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY
        }

        val flash = when (_flashMode.value) {
            FlashMode.ON -> ImageCapture.FLASH_MODE_ON
            FlashMode.OFF -> ImageCapture.FLASH_MODE_OFF
            FlashMode.AUTO -> ImageCapture.FLASH_MODE_AUTO
        }

        val imageCaptureBuilder = ImageCapture.Builder()
            .setResolutionSelector(resolutionSelector)
            .setCaptureMode(captureMode)
            .setFlashMode(flash)
        imageCaptureBuilder.setJpegQuality(settings.photoQuality.jpegQuality)
        imageCapture = imageCaptureBuilder.build()

        // 4. VideoCapture with Target Resolution
        val videoQuality = when (settings.videoResolution) {
            VideoResolution.UHD_4K -> Quality.UHD
            VideoResolution.FHD_1080P -> Quality.FHD
            VideoResolution.HD_720P -> Quality.HD
        }

        val recorder = Recorder.Builder()
            .setQualitySelector(
                QualitySelector.from(
                    videoQuality,
                    FallbackStrategy.lowerQualityOrHigherThan(Quality.FHD)
                )
            )
            .build()

        videoCapture = VideoCapture.withOutput(recorder)

        // 5. ImageAnalysis (always recreated since it's lightweight)
        val analysis = ImageAnalysis.Builder()
            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
            .build()
        analysis.setAnalyzer(analysisExecutor, compositeImageAnalyzer)
        imageAnalysis = analysis

        // Cache the settings that produced these use cases
        cachedAspectRatio = settings.aspectRatio
        cachedPhotoQuality = settings.photoQuality
        cachedVideoResolution = settings.videoResolution
        cachedLensFacing = lensFacing

        Log.d(TAG, "Use cases created: ratio=${settings.aspectRatio}, quality=${settings.photoQuality}, video=${settings.videoResolution}")
    }

    /**
     * Updates dynamic properties on cached use cases without recreating them.
     */
    private fun updateDynamicProperties(settings: CameraSettings) {
        val flash = when (_flashMode.value) {
            FlashMode.ON -> ImageCapture.FLASH_MODE_ON
            FlashMode.OFF -> ImageCapture.FLASH_MODE_OFF
            FlashMode.AUTO -> ImageCapture.FLASH_MODE_AUTO
        }
        imageCapture?.flashMode = flash

        val isVideo = isVideoMode(_currentMode.value)
        val isPro = _currentMode.value == CameraMode.Pro
        compositeImageAnalyzer.isProEnabled = isPro
        compositeImageAnalyzer.isSceneDetectionEnabled = settings.aiSceneDetectionEnabled && !isVideo
        compositeImageAnalyzer.isSkinAnalysisEnabled = !isVideo
        compositeImageAnalyzer.isFrontCamera = isFrontCamera
    }

    fun attachPreviewSurface(surfaceProvider: Preview.SurfaceProvider, lifecycleOwner: LifecycleOwner, settings: CameraSettings? = null) {
        val sameSurface = this.currentSurfaceProvider == surfaceProvider
        val sameOwner = this.currentLifecycleOwner == lifecycleOwner
        this.currentSurfaceProvider = surfaceProvider
        this.currentLifecycleOwner = lifecycleOwner
        if (settings != null) this.currentSettings = settings

        if (sameSurface && sameOwner && camera != null) {
            return
        }

        preview?.setSurfaceProvider(surfaceProvider)
        bindCamera(lifecycleOwner, currentSettings)
    }

    fun updateSettings(settings: CameraSettings) {
        val needsRebind = settings.photoQuality != currentSettings.photoQuality ||
                settings.aspectRatio != currentSettings.aspectRatio ||
                settings.videoResolution != currentSettings.videoResolution ||
                settings.aiSceneDetectionEnabled != currentSettings.aiSceneDetectionEnabled
        val oldSettings = currentSettings
        currentSettings = settings

        if (needsRebind) {
            currentLifecycleOwner?.let { bindCamera(it, currentSettings) }
        } else if (settings.stabilizationEnabled != oldSettings.stabilizationEnabled) {
            applyStabilization(settings.stabilizationEnabled)
        }
    }

    fun bindCamera(lifecycleOwner: LifecycleOwner, settings: CameraSettings = currentSettings) {
        this.currentLifecycleOwner = lifecycleOwner
        this.currentSettings = settings

        ensureProvider { provider ->
            try {
                val baseSelector = capabilities.getWidestCameraSelector(
                    lensController.currentLensFacing.value,
                    lensController.minZoom.value
                )

                extensionsController.updateCapabilities(baseSelector)

                val selector = when (_currentMode.value) {
                    is CameraMode.Portrait -> extensionsController.getExtensionCameraSelector(baseSelector, androidx.camera.extensions.ExtensionMode.BOKEH)
                    is CameraMode.Night -> extensionsController.getExtensionCameraSelector(baseSelector, androidx.camera.extensions.ExtensionMode.NIGHT)
                    else -> baseSelector
                }

                // Create or reuse use cases based on whether settings changed
                ensureUseCases(settings)

                // Attach surface to preview if needed
                currentSurfaceProvider?.let { preview?.setSurfaceProvider(it) }

                val isVideo = isVideoMode(_currentMode.value)
                val isPro = _currentMode.value == CameraMode.Pro

                // Update analyzer flags
                compositeImageAnalyzer.isProEnabled = isPro
                compositeImageAnalyzer.isSceneDetectionEnabled = settings.aiSceneDetectionEnabled && !isVideo
                compositeImageAnalyzer.isSkinAnalysisEnabled = !isVideo
                compositeImageAnalyzer.isFrontCamera = isFrontCamera

                // Do not use unbindAll(): a controller can coexist with another CameraX
                // client, and mode changes must only affect this controller's use cases.
                provider.unbind(*listOfNotNull(preview, imageCapture, videoCapture, imageAnalysis).toTypedArray())

                val shouldBindAnalysis = !isVideo || isPro

                // Attempt to bind the complete superset of use cases: Preview, ImageCapture, ImageAnalysis, VideoCapture
                // This enables zero-rebind instantaneous mode switching across Photo, Video, Pro, Document, etc.
                val boundCamera = try {
                    val cam = provider.bindToLifecycle(
                        lifecycleOwner,
                        selector,
                        preview,
                        imageCapture,
                        imageAnalysis,
                        videoCapture
                    )
                    isSupersetBound = true
                    isConcurrentCaptureSupported = true
                    Log.i(TAG, "Successfully bound superset of all 4 use cases (Preview, ImageCapture, ImageAnalysis, VideoCapture)")
                    cam
                } catch (e: Exception) {
                    Log.d(TAG, "Full superset binding not supported on this device/selector, falling back to mode-specific subset", e)
                    isSupersetBound = false
                    try {
                        val cam = if (isVideo) {
                            provider.bindToLifecycle(lifecycleOwner, selector, preview, imageCapture, videoCapture)
                        } else if (shouldBindAnalysis) {
                            provider.bindToLifecycle(lifecycleOwner, selector, preview, imageCapture, imageAnalysis)
                        } else {
                            provider.bindToLifecycle(lifecycleOwner, selector, preview, imageCapture, videoCapture)
                        }
                        isConcurrentCaptureSupported = true
                        cam
                    } catch (e2: Exception) {
                        Log.w(TAG, "Concurrent 3-usecase binding failed, falling back to minimal subset", e2)
                        isConcurrentCaptureSupported = false
                        if (isVideo) {
                            provider.bindToLifecycle(lifecycleOwner, selector, preview, videoCapture)
                        } else if (shouldBindAnalysis) {
                            try {
                                provider.bindToLifecycle(lifecycleOwner, selector, preview, imageCapture, imageAnalysis)
                            } catch (e3: Exception) {
                                provider.bindToLifecycle(lifecycleOwner, selector, preview, imageCapture)
                            }
                        } else {
                            provider.bindToLifecycle(lifecycleOwner, selector, preview, imageCapture)
                        }
                    }
                }
                camera = boundCamera
                currentSelector = selector

                // Update controllers with bound camera info
                exposureController.updateExposureState(camera?.cameraInfo)
                lensController.updateZoomBounds(camera?.cameraInfo)

                if (isPro) {
                    val isFront = lensController.currentLensFacing.value == CameraSelector.LENS_FACING_FRONT
                    proCameraController.updateLensCapabilities(isFront)
                    proCameraController.applyProSettings(camera?.cameraControl)
                }

                // Torch handling for video mode
                if (isVideo && _flashMode.value == FlashMode.ON) {
                    camera?.cameraControl?.enableTorch(true)
                }

                // Video and Optical Image Stabilization (EIS/OIS)
                applyStabilization(settings.stabilizationEnabled)

                Log.d(TAG, "Camera bound: mode=${_currentMode.value.title}, quality=${settings.photoQuality.name}, ratio=${settings.aspectRatio.name}, concurrent=$isConcurrentCaptureSupported, reused=${!needsUseCaseRecreation(settings)}")
            } catch (e: Exception) {
                Log.e(TAG, "Camera binding failed", e)
            }
        }
    }

    /**
     * Configures Camera2 Video Stabilization (EIS) and Optical Stabilization (OIS) on the active camera stream.
     */
    @OptIn(ExperimentalCamera2Interop::class)
    fun applyStabilization(enabled: Boolean) {
        val control = camera?.cameraControl ?: return
        try {
            val camera2Control = Camera2CameraControl.from(control)
            val options = CaptureRequestOptions.Builder()
                .setCaptureRequestOption(
                    CaptureRequest.CONTROL_VIDEO_STABILIZATION_MODE,
                    if (enabled) CaptureRequest.CONTROL_VIDEO_STABILIZATION_MODE_ON
                    else CaptureRequest.CONTROL_VIDEO_STABILIZATION_MODE_OFF
                )
                .setCaptureRequestOption(
                    CaptureRequest.LENS_OPTICAL_STABILIZATION_MODE,
                    if (enabled) CaptureRequest.LENS_OPTICAL_STABILIZATION_MODE_ON
                    else CaptureRequest.LENS_OPTICAL_STABILIZATION_MODE_OFF
                )
                .build()
            camera2Control.setCaptureRequestOptions(options)
            Log.d(TAG, "Applied stabilization: $enabled")
        } catch (e: Exception) {
            Log.w(TAG, "Failed to apply stabilization options to camera", e)
        }
    }

    /**
     * Switches camera mode, rebinding only the differential use cases instead of
     * recreating all use cases from scratch (Guardrail 1 compliance).
     */
    fun setMode(mode: CameraMode) {
        if (_currentMode.value == mode) return
        val oldMode = _currentMode.value
        _currentMode.value = mode

        val isOldVideo = isVideoMode(oldMode)
        val newIsVideo = isVideoMode(mode)
        val isOldPro = oldMode == CameraMode.Pro
        val isNewPro = mode == CameraMode.Pro
        val isOldExtension = oldMode is CameraMode.Portrait || oldMode is CameraMode.Night
        val isNewExtension = mode is CameraMode.Portrait || mode is CameraMode.Night

        if (isNewPro) {
            val isFront = lensController.currentLensFacing.value == CameraSelector.LENS_FACING_FRONT
            proCameraController.updateLensCapabilities(isFront)
            proCameraController.applyProSettings(camera?.cameraControl)
        } else if (isOldPro) {
            proCameraController.clearProOverrides(camera?.cameraControl)
        }

        // Extensions require a different CameraSelector, so we must rebind.
        if (isOldExtension || isNewExtension) {
            // Extension modes need a new CameraSelector — full rebind but use cases are reused
            currentLifecycleOwner?.let { rebindUseCases(it) }
            return
        }

        // When the full superset is bound, switch modes purely by changing parameters and UI chrome, not rebinding
        if (isSupersetBound) {
            updateDynamicProperties(currentSettings)
            if (newIsVideo && _flashMode.value == FlashMode.ON) {
                camera?.cameraControl?.enableTorch(true)
            } else if (!newIsVideo) {
                camera?.cameraControl?.enableTorch(false)
            }
            Log.d(TAG, "Mode switched instantaneously via superset parameters without rebind: ${mode.title}")
            return
        }

        if (isOldPro != isNewPro || isOldVideo != newIsVideo) {
            // Differential rebind: swap VideoCapture <-> ImageAnalysis without recreating core use cases
            currentLifecycleOwner?.let { rebindUseCases(it) }
            return
        }

        // Simple mode switch within the same pipeline type (e.g., Photo <-> Document)
        // No rebind needed — just update analyzer flags
        updateDynamicProperties(currentSettings)

        if (newIsVideo && _flashMode.value == FlashMode.ON) {
            camera?.cameraControl?.enableTorch(true)
        } else if (!newIsVideo) {
            camera?.cameraControl?.enableTorch(false)
        }
    }

    /**
     * Rebinds use cases to the lifecycle without recreating them.
     * Reuses the cached Preview, ImageCapture, VideoCapture, and ImageAnalysis instances.
     */
    private fun rebindUseCases(lifecycleOwner: LifecycleOwner) {
        val provider = cameraProvider ?: return
        val settings = currentSettings

        try {
            val baseSelector = capabilities.getWidestCameraSelector(
                lensController.currentLensFacing.value,
                lensController.minZoom.value
            )

            extensionsController.updateCapabilities(baseSelector)

            val selector = when (_currentMode.value) {
                is CameraMode.Portrait -> extensionsController.getExtensionCameraSelector(baseSelector, androidx.camera.extensions.ExtensionMode.BOKEH)
                is CameraMode.Night -> extensionsController.getExtensionCameraSelector(baseSelector, androidx.camera.extensions.ExtensionMode.NIGHT)
                else -> baseSelector
            }

            val isVideo = isVideoMode(_currentMode.value)
            val isPro = _currentMode.value == CameraMode.Pro

            // Update analyzer flags
            compositeImageAnalyzer.isProEnabled = isPro
            compositeImageAnalyzer.isSceneDetectionEnabled = settings.aiSceneDetectionEnabled && !isVideo
            compositeImageAnalyzer.isSkinAnalysisEnabled = !isVideo
            compositeImageAnalyzer.isFrontCamera = isFrontCamera

            val shouldBindAnalysis = !isVideo || isPro
            val selectorChanged = currentSelector != selector
            currentSelector = selector

            if (selectorChanged) {
                currentSurfaceProvider?.let { preview?.setSurfaceProvider(it) }
                provider.unbind(*listOfNotNull(preview, imageCapture, videoCapture, imageAnalysis).toTypedArray())

                val boundCamera = try {
                    if (isVideo) {
                        provider.bindToLifecycle(lifecycleOwner, selector, preview, imageCapture, videoCapture)
                    } else if (shouldBindAnalysis) {
                        provider.bindToLifecycle(lifecycleOwner, selector, preview, imageCapture, imageAnalysis)
                    } else {
                        provider.bindToLifecycle(lifecycleOwner, selector, preview, imageCapture, videoCapture)
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "Selective rebind failed, trying reduced set", e)
                    if (isVideo) {
                        provider.bindToLifecycle(lifecycleOwner, selector, preview, videoCapture)
                    } else {
                        provider.bindToLifecycle(lifecycleOwner, selector, preview, imageCapture)
                    }
                }
                camera = boundCamera
            } else {
                // Differential unbind/bind: keep Preview and ImageCapture bound continuously!
                try {
                    val targetUseCases = mutableListOf<UseCase>()
                    preview?.let { targetUseCases.add(it) }
                    imageCapture?.let { targetUseCases.add(it) }
                    if (isVideo) {
                        videoCapture?.let { targetUseCases.add(it) }
                    } else if (shouldBindAnalysis) {
                        imageAnalysis?.let { targetUseCases.add(it) }
                    }

                    // Unbind only use cases that are bound but no longer desired
                    val toUnbind = mutableListOf<UseCase>()
                    videoCapture?.let { if (provider.isBound(it) && !targetUseCases.contains(it)) toUnbind.add(it) }
                    imageAnalysis?.let { if (provider.isBound(it) && !targetUseCases.contains(it)) toUnbind.add(it) }

                    if (toUnbind.isNotEmpty()) {
                        provider.unbind(*toUnbind.toTypedArray())
                    }

                    // Bind only use cases that are not yet bound
                    val toBind = targetUseCases.filter { !provider.isBound(it) }
                    if (toBind.isNotEmpty()) {
                        camera = provider.bindToLifecycle(lifecycleOwner, selector, *toBind.toTypedArray())
                    }
                    Log.d(TAG, "Differential use-case switch completed without unbindAll: unbound=${toUnbind.size}, bound=${toBind.size}")
                } catch (e: Exception) {
                    Log.w(TAG, "Differential rebind failed, falling back to full rebind", e)
                    currentSurfaceProvider?.let { preview?.setSurfaceProvider(it) }
                    provider.unbind(*listOfNotNull(preview, imageCapture, videoCapture, imageAnalysis).toTypedArray())
                    camera = if (isVideo) {
                        provider.bindToLifecycle(lifecycleOwner, selector, preview, imageCapture, videoCapture)
                    } else if (shouldBindAnalysis) {
                        provider.bindToLifecycle(lifecycleOwner, selector, preview, imageCapture, imageAnalysis)
                    } else {
                        provider.bindToLifecycle(lifecycleOwner, selector, preview, imageCapture)
                    }
                }
            }

            exposureController.updateExposureState(camera?.cameraInfo)
            lensController.updateZoomBounds(camera?.cameraInfo)

            if (isPro) {
                val isFront = lensController.currentLensFacing.value == CameraSelector.LENS_FACING_FRONT
                proCameraController.updateLensCapabilities(isFront)
                proCameraController.applyProSettings(camera?.cameraControl)
            }

            if (isVideo && _flashMode.value == FlashMode.ON) {
                camera?.cameraControl?.enableTorch(true)
            }

            Log.d(TAG, "Use cases rebound (reused): mode=${_currentMode.value.title}")
        } catch (e: Exception) {
            Log.e(TAG, "Selective rebind failed", e)
            // Fallback: full bindCamera
            bindCamera(lifecycleOwner, settings)
        }
    }

    fun switchCamera() {
        lensController.toggleLensFacing()
        // Lens change invalidates cached use cases
        cachedLensFacing = null
        if (_currentMode.value == CameraMode.Pro) {
            val isFront = lensController.currentLensFacing.value == CameraSelector.LENS_FACING_FRONT
            proCameraController.updateLensCapabilities(isFront)
        }
        currentLifecycleOwner?.let { bindCamera(it, currentSettings) }
    }

    /**
     * CameraX 1.4's ImageCapture does not expose a RAW output format. Returning false is
     * deliberate: it prevents a JPEG stream from ever being labelled as a DNG. A future
     * Camera2/DngCreator session can replace this capability gate without changing callers.
     */
    fun setRawCaptureEnabled(enabled: Boolean): Boolean {
        val isFront = lensController.currentLensFacing.value == CameraSelector.LENS_FACING_FRONT
        val supported = capabilities.isRawSupported(isFront)
        if (enabled) {
            val reason = if (supported) {
                "This CameraX version has no RAW ImageCapture output; continuing with JPEG"
            } else {
                "Camera has no RAW_SENSOR capability; continuing with JPEG"
            }
            Log.w(TAG, reason)
        }
        return false
    }

    fun cycleFlashMode(): FlashMode {
        val next = when (_flashMode.value) {
            FlashMode.AUTO -> FlashMode.ON
            FlashMode.ON -> FlashMode.OFF
            FlashMode.OFF -> FlashMode.AUTO
        }
        _flashMode.value = next

        imageCapture?.flashMode = when (next) {
            FlashMode.ON -> ImageCapture.FLASH_MODE_ON
            FlashMode.OFF -> ImageCapture.FLASH_MODE_OFF
            FlashMode.AUTO -> ImageCapture.FLASH_MODE_AUTO
        }

        val isVideo = when (_currentMode.value) {
            is CameraMode.Video, is CameraMode.SlowMotion, is CameraMode.TimeLapse -> true
            else -> false
        }
        if (isVideo) {
            camera?.cameraControl?.enableTorch(next == FlashMode.ON)
        }

        return next
    }

    fun setExposure(index: Int) {
        exposureController.setExposure(camera?.cameraControl, index)
    }

    fun getCameraControl() = camera?.cameraControl
    fun getCameraInfo() = camera?.cameraInfo
}
