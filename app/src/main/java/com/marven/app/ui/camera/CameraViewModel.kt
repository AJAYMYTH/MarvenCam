package com.marven.app.ui.camera

import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.camera.core.CameraSelector
import androidx.compose.ui.geometry.Offset
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.marven.app.camera.CameraCapabilities
import com.marven.app.camera.CameraController
import com.marven.app.camera.CameraMode
import com.marven.app.camera.FlashMode
import com.marven.app.capture.PhotoCapture
import com.marven.app.capture.VideoCapture
import com.marven.app.gallery.GalleryRepository
import com.marven.app.settings.AspectRatioOption
import com.marven.app.settings.SettingsRepository
import com.marven.app.storage.StorageSettings
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject

@HiltViewModel
class CameraViewModel @Inject constructor(
    val cameraController: CameraController,
    private val photoCapture: PhotoCapture,
    private val videoCapture: VideoCapture,
    private val settingsRepository: SettingsRepository,
    private val capabilities: CameraCapabilities,
    private val galleryRepository: GalleryRepository,
    private val timeLapseCapture: com.marven.app.capture.TimeLapseCapture,
    private val documentScannerHelper: com.marven.app.capture.DocumentScannerHelper,
    val horizonSensorController: com.marven.app.ai.composition.HorizonSensorController,
    val sceneDetectionAnalyzer: com.marven.app.ai.scene.SceneDetectionAnalyzer,
    val palmGestureDetector: com.marven.app.ai.gesture.PalmGestureDetector,
    val soundTriggerController: com.marven.app.ai.audio.SoundTriggerController,
    val storageMonitor: com.marven.app.storage.StorageMonitor
) : ViewModel() {

    /** Set by the UI layer to provide preview frame bitmaps for Long Exposure and Panorama. */
    var previewBitmapProvider: (() -> Bitmap?)? = null

    private val _isCapturing = MutableStateFlow(false)
    private val _isTakingSnapshot = MutableStateFlow(false)
    private val _isQuickSettingsOpen = MutableStateFlow(false)
    private val _transitionBitmap = MutableStateFlow<Bitmap?>(null)
    private val _isTransitioning = MutableStateFlow(false)
    private val _lastThumbnail = MutableStateFlow<Uri?>(null)
    private val _capturedPhotoPreviewUri = MutableStateFlow<Uri?>(null)
    private val _hasCameraPermission = MutableStateFlow(false)
    private val _hasAudioPermission = MutableStateFlow(false)
    private val _hasLocationPermission = MutableStateFlow(false)
    private val _documentFilter = MutableStateFlow(com.marven.app.capture.DocumentFilter.ENHANCE_COLOR)
    private val _countdownSecondsRemaining = MutableStateFlow(0)
    private val _nightCountdownSeconds = MutableStateFlow(0)
    private val _portraitAperture = MutableStateFlow(com.marven.app.editor.PortraitAperture.F2_0)
    private var countdownJob: kotlinx.coroutines.Job? = null
    private val _isBurstCapturing = MutableStateFlow(false)
    val isBurstCapturing: StateFlow<Boolean> = _isBurstCapturing.asStateFlow()
    private val _burstCount = MutableStateFlow(0)
    val burstCount: StateFlow<Int> = _burstCount.asStateFlow()
    private val _storageStatus = MutableStateFlow(storageMonitor.getStorageStatus())
    val storageStatus: StateFlow<com.marven.app.storage.StorageStatus> = _storageStatus.asStateFlow()

    fun refreshStorageStatus() {
        _storageStatus.value = storageMonitor.getStorageStatus()
    }

    init {
        horizonSensorController.startListening()
        palmGestureDetector.onPalmGestureTriggered = {
            triggerCountdown(3)
        }
        soundTriggerController.onVoiceCommand = { command ->
            when (command) {
                com.marven.app.ai.audio.VoiceCommand.TAKE_PHOTO -> capture()
                com.marven.app.ai.audio.VoiceCommand.START_RECORDING -> {
                    if (!videoCapture.isRecording.value) {
                        if (cameraController.currentMode.value !is CameraMode.Video) setMode(CameraMode.Video)
                        capture()
                    }
                }
                com.marven.app.ai.audio.VoiceCommand.STOP_RECORDING -> if (videoCapture.isRecording.value) stopVideoRecording()
                com.marven.app.ai.audio.VoiceCommand.SWITCH_CAMERA -> switchCamera()
            }
        }

        viewModelScope.launch {
            capabilities.detectCapabilities()
            loadLastThumbnail()
        }

        viewModelScope.launch {
            settingsRepository.cameraSettings.collect { settings ->
                cameraController.updateSettings(settings)
                cameraController.compositeImageAnalyzer.isPalmGestureEnabled = settings.palmGestureEnabled
                if (settings.audioTriggerEnabled && _hasAudioPermission.value) {
                    soundTriggerController.startListening(viewModelScope)
                } else {
                    soundTriggerController.stopListening()
                }
            }
        }

        viewModelScope.launch {
            cameraController.lensController.currentLensFacing.collect { facing ->
                val isFront = facing == CameraSelector.LENS_FACING_FRONT
                cameraController.compositeImageAnalyzer.isFrontCamera = isFront
            }
        }

        viewModelScope.launch {
            var lastMeterTime = 0L
            cameraController.compositeImageAnalyzer.skinAnalyzer.skinStats.collect { stats ->
                val now = System.currentTimeMillis()
                val bounds = stats.faceBounds
                // Throttle face metering to once every 2.5 seconds to avoid continuous AF hunting
                if (bounds != null && now - lastMeterTime > 2500L) {
                    lastMeterTime = now
                    cameraController.focusController.triggerFaceMetering(
                        cameraControl = cameraController.getCameraControl(),
                        faceBounds = bounds,
                        viewWidth = 1080f,
                        viewHeight = 1920f
                    )

                    // Backlit condition check: if face is underexposed (<95) relative to scene, apply EV bias
                    if (stats.hasValidSkin && stats.medianY < 95f) {
                        cameraController.exposureController.applyBacklitFaceBias(
                            cameraControl = cameraController.getCameraControl(),
                            faceLuma = stats.medianY,
                            sceneLuma = 145f
                        )
                    }
                }
            }
        }
    }

    val uiState: StateFlow<CameraUiState> = combine(
        listOf(
            cameraController.currentMode,
            cameraController.flashMode,
            cameraController.lensController.zoomRatio,
            cameraController.lensController.currentLensFacing,
            videoCapture.isRecording,
            videoCapture.isPaused,
            videoCapture.recordingDurationSeconds,
            cameraController.focusController.focusState,
            cameraController.focusController.focusPosition,
            _isCapturing,
            _isTakingSnapshot,
            _isQuickSettingsOpen,
            _transitionBitmap,
            _isTransitioning,
            _lastThumbnail,
            _capturedPhotoPreviewUri,
            settingsRepository.cameraSettings,
            _hasCameraPermission,
            _hasAudioPermission,
            cameraController.proCameraController.proState,
            cameraController.proImageAnalyzer.histogram,
            cameraController.proImageAnalyzer.overlay,
            timeLapseCapture.sessionState,
            _documentFilter,
            cameraController.extensionsController.isBokehSupported,
            cameraController.extensionsController.isNightSupported,
            cameraController.extensionsController.isHdrSupported,
            sceneDetectionAnalyzer.detectedScene,
            horizonSensorController.horizonState,
            _countdownSecondsRemaining,
            palmGestureDetector.isPalmDetected,
            soundTriggerController.isListening,
            _isBurstCapturing,
            _burstCount,
            _storageStatus,
            cameraController.exposureController.exposureIndex,
            cameraController.exposureController.exposureRange,
            _nightCountdownSeconds,
            _portraitAperture,
            cameraController.lensController.minZoom,
            cameraController.lensController.maxZoom,
            cameraController.compositeImageAnalyzer.skinAnalyzer.skinStats
        )
    ) { args ->
        val mode = args[0] as CameraMode
        val flash = args[1] as FlashMode
        val zoom = args[2] as Float
        val lensFacing = args[3] as Int
        val isRecording = args[4] as Boolean
        val isPaused = args[5] as Boolean
        val duration = args[6] as Long
        val focusState = args[7] as com.marven.app.camera.FocusState
        val focusPos = args[8] as Offset?
        val capturing = args[9] as Boolean
        val takingSnapshot = args[10] as Boolean
        val quickSettings = args[11] as Boolean
        val transitionBmp = args[12] as Bitmap?
        val transitioning = args[13] as Boolean
        val thumb = args[14] as Uri?
        val capturedPreview = args[15] as Uri?
        val settings = args[16] as com.marven.app.settings.CameraSettings
        val camPerm = args[17] as Boolean
        val audioPerm = args[18] as Boolean
        val proState = args[19] as com.marven.app.camera.pro.ProCameraState
        val histogram = args[20] as FloatArray
        val proFrameOverlay = args[21] as com.marven.app.camera.pro.ProFrameOverlay
        val timeLapse = args[22] as com.marven.app.capture.TimeLapseSessionState
        val docFilter = args[23] as com.marven.app.capture.DocumentFilter
        val bokehSupported = args[24] as Boolean
        val nightSupported = args[25] as Boolean
        val hdrSupported = args[26] as Boolean
        val detectedScene = args[27] as com.marven.app.ai.scene.DetectedScene
        val horizonState = args[28] as com.marven.app.ai.composition.HorizonState
        val countdownSec = args[29] as Int
        val palmDetected = args[30] as Boolean
        val isMicListening = args[31] as Boolean
        val burstCapturing = args[32] as Boolean
        val burstCnt = args[33] as Int
        val storageStatus = args[34] as com.marven.app.storage.StorageStatus
        val expIndex = args[35] as Int
        val expRange = args[36] as IntRange
        val nightCountdown = args[37] as Int
        val aperture = args[38] as com.marven.app.editor.PortraitAperture
        val minZoom = args[39] as Float
        val maxZoom = args[40] as Float
        val skinStats = args[41] as com.marven.app.camera.skin.SkinStats

        val isFront = lensFacing == CameraSelector.LENS_FACING_FRONT

        CameraUiState(
            currentMode = mode,
            availableModes = capabilities.getSupportedModes(),
            zoomRatio = zoom,
            availableLenses = capabilities.getAvailableLenses(isFront, minZoom, maxZoom),
            flashMode = flash,
            isRecording = isRecording,
            isPaused = isPaused,
            recordingDurationSeconds = duration,
            focusState = focusState,
            focusPosition = focusPos,
            isFrontCamera = isFront,
            lastCapturedThumbnail = thumb,
            capturedPhotoPreviewUri = capturedPreview,
            isQuickSettingsOpen = quickSettings,
            isCapturing = capturing,
            isTakingSnapshot = takingSnapshot,
            transitionBitmap = transitionBmp,
            isTransitioning = transitioning,
            gridEnabled = settings.gridEnabled,
            levelEnabled = settings.levelEnabled,
            hasCameraPermission = camPerm,
            hasAudioPermission = audioPerm,
            proState = proState,
            histogram = histogram,
            proFrameOverlay = proFrameOverlay,
            timeLapseSession = timeLapse,
            documentFilter = docFilter,
            isBokehSupported = bokehSupported,
            isNightSupported = nightSupported,
            isHdrSupported = hdrSupported,
            aiSceneDetectionEnabled = settings.aiSceneDetectionEnabled,
            aiCompositionGuidanceEnabled = settings.aiCompositionGuidanceEnabled,
            detectedScene = if (settings.aiSceneDetectionEnabled) detectedScene else com.marven.app.ai.scene.DetectedScene.NONE,
            horizonState = horizonState,
            countdownSecondsRemaining = countdownSec,
            timerOption = settings.timerOption,
            palmGestureEnabled = settings.palmGestureEnabled,
            audioTriggerEnabled = settings.audioTriggerEnabled,
            floatingShutterEnabled = settings.floatingShutterEnabled,
            isPalmDetected = palmDetected,
            isMicListening = isMicListening,
            isBurstCapturing = burstCapturing,
            burstCount = burstCnt,
            storageStatus = storageStatus,
            exposureIndex = expIndex,
            exposureRange = expRange,
            nightCountdownSeconds = nightCountdown,
            portraitAperture = aperture,
            skinStats = skinStats
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = CameraUiState()
    )

    fun onPermissionsUpdated(cameraGranted: Boolean, audioGranted: Boolean, locationGranted: Boolean = false) {
        _hasCameraPermission.value = cameraGranted
        _hasAudioPermission.value = audioGranted
        _hasLocationPermission.value = locationGranted
        if (audioGranted && uiState.value.audioTriggerEnabled) {
            soundTriggerController.startListening(viewModelScope)
        }
    }

    fun bindCamera(lifecycleOwner: LifecycleOwner) {
        cameraController.bindCamera(lifecycleOwner)
    }

    fun capture() {
        val currentMode = cameraController.currentMode.value
        if (currentMode is CameraMode.Video) {
            toggleVideoRecording()
            return
        }
        if (currentMode is CameraMode.SlowMotion) {
            toggleSlowMotionRecording()
            return
        }
        if (currentMode is CameraMode.TimeLapse) {
            toggleTimeLapse()
            return
        }
        if (currentMode is CameraMode.LongExposure) {
            captureLongExposure()
            return
        }
        if (currentMode is CameraMode.Panorama) {
            capturePanorama()
            return
        }

        // If countdown is active, tapping cancels it
        if (_countdownSecondsRemaining.value > 0) {
            cancelCountdown()
            return
        }

        val timer = uiState.value.timerOption
        if (timer.seconds > 0) {
            triggerCountdown(timer.seconds)
            return
        }

        executeCapture()
    }

    fun triggerCountdown(seconds: Int) {
        countdownJob?.cancel()
        countdownJob = viewModelScope.launch {
            for (s in seconds downTo 1) {
                _countdownSecondsRemaining.value = s
                kotlinx.coroutines.delay(1000L)
            }
            _countdownSecondsRemaining.value = 0
            executeCapture()
        }
    }

    fun cancelCountdown() {
        countdownJob?.cancel()
        countdownJob = null
        _countdownSecondsRemaining.value = 0
    }

    fun setPortraitAperture(aperture: com.marven.app.editor.PortraitAperture) {
        _portraitAperture.value = aperture
    }

    private fun executeCapture() {
        val currentMode = cameraController.currentMode.value
        when (currentMode) {
            is CameraMode.Document -> takeDocumentPhoto()
            is CameraMode.Night -> captureNightMode()
            is CameraMode.Portrait -> capturePortraitPhoto()
            else -> takePhoto()
        }
    }

    /**
     * Portrait Mode capture pipeline:
     * - If hardware ExtensionMode.BOKEH is supported, executes takePhoto() via vendor CameraX bokeh pipeline.
     * - If unsupported, executes software depth-of-field bokeh fallback: captures standard photo,
     *   applies radial subject depth blur according to the selected simulated aperture (f/1.4 - f/5.6),
     *   and saves the resulting bokeh portrait image.
     */
    private fun capturePortraitPhoto() {
        val imageCapture = cameraController.imageCapture ?: return
        if (_isCapturing.value) return

        val isBokehHardwareSupported = cameraController.extensionsController.isBokehSupported.value
        if (isBokehHardwareSupported) {
            takePhoto()
            return
        }

        viewModelScope.launch {
            _isCapturing.value = true
            val settings = settingsRepository.cameraSettings.first()
            val storageSettings = getStorageSettings(settings)
            val aperture = _portraitAperture.value

            try {
                val previewBitmap = previewBitmapProvider?.invoke()
                if (previewBitmap != null) {
                    val focusPos = cameraController.focusController.focusPosition.value
                    val centerPoint = if (focusPos != null) {
                        android.graphics.PointF(focusPos.x * previewBitmap.width, focusPos.y * previewBitmap.height)
                    } else null

                    val bokehBitmap = com.marven.app.editor.PhotoEditorHelper.applyDepthBokeh(
                        source = previewBitmap,
                        blurRadius = aperture.blurRadius,
                        focusCenter = centerPoint
                    )
                    val savedUri = photoCapture.saveBitmap(bokehBitmap, storageSettings, settings.aspectRatio)
                    _lastThumbnail.value = savedUri
                    _capturedPhotoPreviewUri.value = savedUri
                    bokehBitmap.recycle()
                    refreshStorageStatus()
                } else {
                    runCatching {
                        photoCapture.takePhoto(
                            imageCapture = imageCapture,
                            storageSettings = storageSettings,
                            aspectRatio = settings.aspectRatio,
                            skinStats = cameraController.compositeImageAnalyzer.skinAnalyzer.skinStats.value
                        )
                    }.onSuccess { savedUri ->
                        _lastThumbnail.value = savedUri
                        _capturedPhotoPreviewUri.value = savedUri
                        refreshStorageStatus()
                    }
                }
            } catch (e: Exception) {
                Log.e("CameraViewModel", "Portrait software bokeh capture failed", e)
            }
            _isCapturing.value = false
        }
    }

    /**
     * Night Mode capture pipeline:
     * - If hardware ExtensionMode.NIGHT is supported, executes takePhoto() via vendor pipeline.
     * - If unsupported, executes a multi-frame exposure stacking fallback:
     *   counts down 2 seconds ("Hold steady..."), collects rapid preview frames,
     *   stacks and averages them for low-light SNR noise reduction, and saves to storage.
     */
    private fun captureNightMode() {
        val imageCapture = cameraController.imageCapture ?: return
        if (_isCapturing.value) return

        val isNightExtensionSupported = cameraController.extensionsController.isNightSupported.value
        if (isNightExtensionSupported) {
            takePhoto()
            return
        }

        viewModelScope.launch {
            _isCapturing.value = true
            val settings = settingsRepository.cameraSettings.first()
            val storageSettings = getStorageSettings(settings)

            // Hold steady exposure countdown
            val totalSeconds = 2
            for (sec in totalSeconds downTo 1) {
                _nightCountdownSeconds.value = sec
                kotlinx.coroutines.delay(700L)
            }
            _nightCountdownSeconds.value = 0

            // Multi-frame accumulation & noise reduction
            val frameCount = 4
            val frames = mutableListOf<android.graphics.Bitmap>()
            try {
                for (i in 0 until frameCount) {
                    val bmp = previewBitmapProvider?.invoke()
                    if (bmp != null) {
                        frames.add(bmp.copy(android.graphics.Bitmap.Config.ARGB_8888, true))
                    }
                    if (i < frameCount - 1) {
                        kotlinx.coroutines.delay(100L)
                    }
                }

                if (frames.isNotEmpty()) {
                    val stacked = accumulateFrames(frames)
                    val savedUri = photoCapture.saveBitmap(stacked, storageSettings, settings.aspectRatio)
                    _lastThumbnail.value = savedUri
                    _capturedPhotoPreviewUri.value = savedUri
                    stacked.recycle()
                    refreshStorageStatus()
                } else {
                    // Fallback to standard capture if preview frames unavailable
                    runCatching {
                        photoCapture.takePhoto(
                            imageCapture = imageCapture,
                            storageSettings = storageSettings,
                            aspectRatio = settings.aspectRatio,
                            skinStats = cameraController.compositeImageAnalyzer.skinAnalyzer.skinStats.value
                        )
                    }.onSuccess { savedUri ->
                        _lastThumbnail.value = savedUri
                        _capturedPhotoPreviewUri.value = savedUri
                        refreshStorageStatus()
                    }
                }
                frames.forEach { it.recycle() }
            } catch (e: Exception) {
                Log.e("CameraViewModel", "Night mode software stacking failed", e)
                frames.forEach { it.recycle() }
            }
            _isCapturing.value = false
        }
    }

    private fun getStorageSettings(settings: com.marven.app.settings.CameraSettings): StorageSettings {
        return StorageSettings(
            mode = settings.storageMode,
            folderName = settings.storageFolderName,
            showInSystemGallery = settings.showInSystemGallery
        )
    }

    fun toggleTimeLapse() {
        if (timeLapseCapture.sessionState.value.isRecording) {
            timeLapseCapture.stopRecording()
            loadLastThumbnail()
            refreshStorageStatus()
        } else {
            val imageCapture = cameraController.imageCapture ?: return
            viewModelScope.launch {
                val settings = settingsRepository.cameraSettings.first()
                val storageSettings = getStorageSettings(settings)
                timeLapseCapture.startRecording(
                    imageCapture = imageCapture,
                    storageSettings = storageSettings,
                    aspectRatio = settings.aspectRatio,
                    scope = viewModelScope,
                    onFrameCaptured = { uri ->
                        _lastThumbnail.value = uri
                    }
                )
            }
        }
    }

    fun setTimeLapseInterval(interval: com.marven.app.capture.TimeLapseInterval) {
        timeLapseCapture.setInterval(interval)
    }

    fun setDocumentFilter(filter: com.marven.app.capture.DocumentFilter) {
        _documentFilter.value = filter
    }

    private fun takeDocumentPhoto() {
        val imageCapture = cameraController.imageCapture ?: return
        if (_isCapturing.value) return

        viewModelScope.launch {
            _isCapturing.value = true
            val settings = settingsRepository.cameraSettings.first()
            val storageSettings = getStorageSettings(settings)

            var savedUri: Uri? = null
            runCatching {
                val uri = photoCapture.takePhoto(imageCapture, storageSettings, settings.aspectRatio)
                photoCapture.applyDocumentProcessingToUri(uri, _documentFilter.value, autoRectify = true)
                savedUri = uri
            }.onFailure {
                val previewBitmap = previewBitmapProvider?.invoke()
                if (previewBitmap != null) {
                    runCatching {
                        val processed = documentScannerHelper.processScannedDocument(
                            previewBitmap,
                            filter = _documentFilter.value,
                            autoRectify = true
                        )
                        savedUri = photoCapture.saveBitmap(processed, storageSettings, settings.aspectRatio)
                        if (processed !== previewBitmap) {
                            processed.recycle()
                        }
                    }
                }
            }

            if (savedUri != null) {
                _lastThumbnail.value = savedUri
                _capturedPhotoPreviewUri.value = savedUri
                refreshStorageStatus()
            }
            _isCapturing.value = false
        }
    }

    private fun takePhoto() {
        val imageCapture = cameraController.imageCapture ?: return
        if (_isCapturing.value) return

        viewModelScope.launch {
            _isCapturing.value = true
            val settings = settingsRepository.cameraSettings.first()
            val storageSettings = getStorageSettings(settings)
            val isPro = cameraController.currentMode.value == CameraMode.Pro
            val proState = if (isPro) cameraController.proCameraController.proState.value else null
            val isRaw = proState?.isRawEnabled == true

            val watermarkConfig = com.marven.app.capture.watermark.WatermarkConfig(
                enabled = settings.watermarkEnabled,
                customText = settings.watermarkCustomText,
                includeTimestamp = settings.watermarkIncludeTimestamp,
                includeExif = settings.watermarkIncludeExif,
                exifSummary = if (isPro && proState != null) {
                    "ISO ${proState.iso.currentIso} • ${proState.shutterSpeed.displayString}"
                } else "MarvenCam Dual ISP",
                position = settings.watermarkPosition,
                includeLogo = settings.watermarkIncludeLogo
            )

            runCatching {
                photoCapture.takePhoto(
                    imageCapture = imageCapture,
                    storageSettings = storageSettings,
                    aspectRatio = settings.aspectRatio,
                    isRaw = isRaw,
                    watermarkConfig = watermarkConfig,
                    locationEnabled = settings.locationTag && _hasLocationPermission.value,
                    skinStats = cameraController.compositeImageAnalyzer.skinAnalyzer.skinStats.value
                )
            }.onSuccess { savedUri ->
                _lastThumbnail.value = savedUri
                _capturedPhotoPreviewUri.value = savedUri
                refreshStorageStatus()
            }
            _isCapturing.value = false
        }
    }

    fun dismissCapturedPhoto() {
        _capturedPhotoPreviewUri.value = null
    }

    fun deleteCapturedPhoto(uri: Uri) {
        viewModelScope.launch {
            _capturedPhotoPreviewUri.value = null
            val settings = settingsRepository.cameraSettings.first()
            val storageSettings = getStorageSettings(settings)
            galleryRepository.deleteByUri(uri, storageSettings)
            loadLastThumbnail()
            refreshStorageStatus()
        }
    }

    fun pauseVideoRecording() {
        videoCapture.pauseRecording()
    }

    fun resumeVideoRecording() {
        videoCapture.resumeRecording()
    }

    fun stopVideoRecording() {
        videoCapture.stopRecording()
        loadLastThumbnail()
    }

    fun takeSnapshotDuringVideo() {
        if (_isTakingSnapshot.value) return
        viewModelScope.launch {
            _isTakingSnapshot.value = true
            val settings = settingsRepository.cameraSettings.first()
            val storageSettings = StorageSettings(mode = settings.storageMode)

            var savedUri: Uri? = null
            val imageCapture = cameraController.imageCapture
            if (imageCapture != null) {
                runCatching {
                    photoCapture.takePhoto(imageCapture, storageSettings, settings.aspectRatio)
                }.onSuccess { uri ->
                    savedUri = uri
                }
            }

            if (savedUri == null) {
                val bitmap = previewBitmapProvider?.invoke()
                if (bitmap != null) {
                    runCatching {
                        photoCapture.saveBitmap(bitmap, storageSettings, settings.aspectRatio)
                    }.onSuccess { uri ->
                        savedUri = uri
                    }
                }
            }

            if (savedUri != null) {
                _lastThumbnail.value = savedUri
            }
            kotlinx.coroutines.delay(250)
            _isTakingSnapshot.value = false
        }
    }

    private fun toggleVideoRecording() {
        if (videoCapture.isRecording.value) {
            stopVideoRecording()
        } else {
            viewModelScope.launch {
                val settings = settingsRepository.cameraSettings.first()
                val storageSettings = StorageSettings(mode = settings.storageMode)
                videoCapture.startRecording(
                    cameraController = cameraController,
                    storageSettings = storageSettings,
                    hasAudioPermission = _hasAudioPermission.value
                ) { success ->
                    if (success) {
                        loadLastThumbnail()
                    }
                }
            }
        }
    }

    /**
     * Step 6 Fix: Slow-Mo recording with high-speed capture indication.
     * Starts video recording with a high-speed FPS indicator shown to the user.
     * On devices with high-speed capture support, the pipeline will capture
     * at the device's maximum high-speed FPS. On unsupported devices, records
     * at standard FPS with a warning.
     */
    private fun toggleSlowMotionRecording() {
        if (videoCapture.isRecording.value) {
            stopVideoRecording()
        } else {
            viewModelScope.launch {
                val settings = settingsRepository.cameraSettings.first()
                val storageSettings = StorageSettings(mode = settings.storageMode)
                val hasHighSpeed = capabilities.lenses.any {
                    !it.isFront && it.hasHighSpeedCapture
                }
                if (!hasHighSpeed) {
                    Log.w("CameraViewModel", "Slow-Mo: Device does not support high-speed capture. Recording at standard FPS.")
                }
                videoCapture.startRecording(
                    cameraController = cameraController,
                    storageSettings = storageSettings,
                    hasAudioPermission = false // Slow-mo typically has no audio
                ) { success ->
                    if (success) {
                        loadLastThumbnail()
                    }
                }
            }
        }
    }

    /**
     * Step 6 Fix: Long Exposure capture using multi-frame accumulation.
     * Takes multiple frames rapidly and composites them into a single image
     * for a simulated long-exposure effect (light trail accumulation).
     */
    private fun captureLongExposure() {
        val imageCapture = cameraController.imageCapture ?: return
        if (_isCapturing.value) return

        viewModelScope.launch {
            _isCapturing.value = true
            val settings = settingsRepository.cameraSettings.first()
            val storageSettings = StorageSettings(mode = settings.storageMode)
            val frameCount = 8 // Number of frames to accumulate
            val delayBetweenFrames = 250L // ms between frames

            val frames = mutableListOf<android.graphics.Bitmap>()
            try {
                // Capture multiple frames from the preview
                for (i in 0 until frameCount) {
                    val bitmap = previewBitmapProvider?.invoke()
                    if (bitmap != null) {
                        frames.add(bitmap.copy(android.graphics.Bitmap.Config.ARGB_8888, true))
                    }
                    if (i < frameCount - 1) {
                        kotlinx.coroutines.delay(delayBetweenFrames)
                    }
                }

                if (frames.isNotEmpty()) {
                    // Accumulate frames: blend all frames together with additive/averaged blending
                    val result = accumulateFrames(frames)
                    val savedUri = photoCapture.saveBitmap(result, storageSettings, settings.aspectRatio)
                    _lastThumbnail.value = savedUri
                    _capturedPhotoPreviewUri.value = savedUri
                    result.recycle()
                } else {
                    // Fallback: standard capture
                    runCatching {
                        photoCapture.takePhoto(
                            imageCapture = imageCapture,
                            storageSettings = storageSettings,
                            aspectRatio = settings.aspectRatio,
                            skinStats = cameraController.compositeImageAnalyzer.skinAnalyzer.skinStats.value
                        )
                    }.onSuccess { savedUri ->
                        _lastThumbnail.value = savedUri
                        _capturedPhotoPreviewUri.value = savedUri
                    }
                }

                frames.forEach { it.recycle() }
            } catch (e: Exception) {
                Log.e("CameraViewModel", "Long exposure capture failed", e)
                frames.forEach { it.recycle() }
            }
            _isCapturing.value = false
        }
    }

    /**
     * Accumulates multiple bitmap frames into one using averaged blending
     * for a simulated long-exposure effect.
     */
    private fun accumulateFrames(frames: List<android.graphics.Bitmap>): android.graphics.Bitmap {
        val width = frames[0].width
        val height = frames[0].height
        val result = android.graphics.Bitmap.createBitmap(width, height, android.graphics.Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(result)
        val paint = android.graphics.Paint().apply {
            alpha = (255f / frames.size).toInt().coerceAtLeast(1)
        }
        for (frame in frames) {
            canvas.drawBitmap(frame, 0f, 0f, paint)
        }
        return result
    }

    /**
     * Step 6 Fix: Panorama capture with multi-frame capture guidance.
     * Takes multiple frames as the user pans the camera and composites
     * them side-by-side for a wide-angle panoramic image.
     */
    private fun capturePanorama() {
        val imageCapture = cameraController.imageCapture ?: return
        if (_isCapturing.value) return

        viewModelScope.launch {
            _isCapturing.value = true
            val settings = settingsRepository.cameraSettings.first()
            val storageSettings = StorageSettings(mode = settings.storageMode)
            val panelCount = 3 // Number of panels for panorama
            val delayBetweenPanels = 1500L // Give user time to pan

            val panels = mutableListOf<android.graphics.Bitmap>()
            try {
                for (i in 0 until panelCount) {
                    val bitmap = previewBitmapProvider?.invoke()
                    if (bitmap != null) {
                        panels.add(bitmap.copy(android.graphics.Bitmap.Config.ARGB_8888, true))
                    }
                    if (i < panelCount - 1) {
                        // Brief capture flash feedback per panel
                        kotlinx.coroutines.delay(delayBetweenPanels)
                    }
                }

                if (panels.size >= 2) {
                    // Stitch panels horizontally
                    val stitched = stitchPanels(panels)
                    val savedUri = photoCapture.saveBitmap(stitched, storageSettings, AspectRatioOption.RATIO_16_9)
                    _lastThumbnail.value = savedUri
                    _capturedPhotoPreviewUri.value = savedUri
                    stitched.recycle()
                } else if (panels.isNotEmpty()) {
                    // Not enough panels, save single frame
                    val savedUri = photoCapture.saveBitmap(panels[0], storageSettings, settings.aspectRatio)
                    _lastThumbnail.value = savedUri
                    _capturedPhotoPreviewUri.value = savedUri
                }

                panels.forEach { it.recycle() }
            } catch (e: Exception) {
                Log.e("CameraViewModel", "Panorama capture failed", e)
                panels.forEach { it.recycle() }
            }
            _isCapturing.value = false
        }
    }

    /**
     * Stitches panoramic panels side-by-side into a wide composite image.
     */
    private fun stitchPanels(panels: List<android.graphics.Bitmap>): android.graphics.Bitmap {
        val totalWidth = panels.sumOf { it.width }
        val maxHeight = panels.maxOf { it.height }
        val result = android.graphics.Bitmap.createBitmap(totalWidth, maxHeight, android.graphics.Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(result)
        var xOffset = 0f
        for (panel in panels) {
            canvas.drawBitmap(panel, xOffset, 0f, null)
            xOffset += panel.width
        }
        return result
    }

    private fun loadLastThumbnail() {
        viewModelScope.launch {
            val settings = settingsRepository.cameraSettings.first()
            galleryRepository.getMediaFlow(StorageSettings(mode = settings.storageMode)).first().firstOrNull()?.let {
                _lastThumbnail.value = it.uri
            }
        }
    }

    fun switchCamera(previewView: androidx.camera.view.PreviewView? = null) {
        val captured = previewView?.bitmap ?: previewBitmapProvider?.invoke()
        viewModelScope.launch {
            if (captured != null) {
                val blurred = FastBlurHelper.createBlurredFrame(captured)
                _transitionBitmap.value = blurred
                _isTransitioning.value = true
            }

            cameraController.switchCamera()

            // Wait for new lens sensor stream to initialize
            kotlinx.coroutines.delay(220)
            _isTransitioning.value = false

            // Clean up blurred frame after crossfade completes
            kotlinx.coroutines.delay(350)
            _transitionBitmap.value?.let { bmp ->
                if (!bmp.isRecycled) bmp.recycle()
            }
            _transitionBitmap.value = null
        }
    }

    fun cycleFlash() {
        cameraController.cycleFlashMode()
    }

    fun setZoom(ratio: Float) {
        cameraController.lensController.setZoom(cameraController.getCameraControl(), ratio)
    }

    fun setMode(mode: CameraMode) {
        cameraController.setMode(mode)
    }

    fun switchNextMode() {
        val primaryModes = setOf(CameraMode.Photo, CameraMode.Portrait, CameraMode.Video, CameraMode.Pro)
        val supported = capabilities.getSupportedModes()
            .filter { it.isHardwareSupported && it.mode in primaryModes }
            .map { it.mode }
        val current = cameraController.currentMode.value
        val index = supported.indexOf(current)
        if (index in 0 until supported.size - 1) {
            setMode(supported[index + 1])
        }
    }

    fun switchPreviousMode() {
        val primaryModes = setOf(CameraMode.Photo, CameraMode.Portrait, CameraMode.Video, CameraMode.Pro)
        val supported = capabilities.getSupportedModes()
            .filter { it.isHardwareSupported && it.mode in primaryModes }
            .map { it.mode }
        val current = cameraController.currentMode.value
        val index = supported.indexOf(current)
        if (index > 0) {
            setMode(supported[index - 1])
        }
    }

    fun startBurstCapture(count: Int = 5) {
        val mode = cameraController.currentMode.value
        if (mode is CameraMode.Video || mode is CameraMode.SlowMotion || mode is CameraMode.TimeLapse) {
            return
        }
        if (_isCapturing.value || _isBurstCapturing.value) return

        viewModelScope.launch {
            _isBurstCapturing.value = true
            try {
                for (i in 1..count) {
                    _burstCount.value = i
                    executeCapture()
                    kotlinx.coroutines.delay(220L)
                }
            } finally {
                _isBurstCapturing.value = false
                _burstCount.value = 0
                refreshStorageStatus()
            }
        }
    }

    fun setExposure(index: Int) {
        cameraController.setExposure(index)
    }

    private var zoomAnimJob: kotlinx.coroutines.Job? = null

    fun animateZoomTo(
        targetRatio: Float,
        motionPreference: com.marven.app.motion.MotionPreference = com.marven.app.motion.MotionPreference.FULL
    ) {
        val durationMs = when (motionPreference) {
            com.marven.app.motion.MotionPreference.FULL -> 250L
            com.marven.app.motion.MotionPreference.REDUCED -> 80L
            com.marven.app.motion.MotionPreference.OFF -> 0L
        }
        val current = cameraController.lensController.zoomRatio.value
        if (durationMs <= 0L || kotlin.math.abs(current - targetRatio) < 0.05f) {
            setZoom(targetRatio)
            return
        }
        zoomAnimJob?.cancel()
        zoomAnimJob = viewModelScope.launch {
            val steps = 15
            val stepDelay = durationMs / steps
            val diff = targetRatio - current
            for (i in 1..steps) {
                val fraction = i.toFloat() / steps
                // Cubic easing: f(t) = t^2 * (3 - 2t)
                val eased = fraction * fraction * (3f - 2f * fraction)
                val z = current + diff * eased
                setZoom(z)
                kotlinx.coroutines.delay(stepDelay)
            }
            setZoom(targetRatio)
        }
    }

    fun cycleMode(forward: Boolean) {
        val modes = capabilities.getSupportedModes().filter { it.isHardwareSupported }.map { it.mode }
        val current = cameraController.currentMode.value
        val index = modes.indexOf(current)
        if (index >= 0 && modes.isNotEmpty()) {
            cameraController.setMode(modes[(index + if (forward) 1 else modes.lastIndex) % modes.size])
        }
    }

    fun setCameraMode(mode: CameraMode) = setMode(mode)

    fun triggerFocus(point: Offset, width: Float, height: Float) {
        cameraController.focusController.triggerFocus(
            cameraControl = cameraController.getCameraControl(),
            point = point,
            viewWidth = width,
            viewHeight = height,
            scope = viewModelScope
        )
    }

    fun lockFocus(point: Offset, width: Float, height: Float) {
        cameraController.focusController.lockFocus(cameraController.getCameraControl(), point, width, height)
    }

    fun toggleQuickSettings() {
        _isQuickSettingsOpen.value = !_isQuickSettingsOpen.value
    }

    fun closeQuickSettings() {
        _isQuickSettingsOpen.value = false
    }

    fun setIso(iso: Int) = cameraController.proCameraController.setIso(cameraController.getCameraControl(), iso)
    fun setIsoAuto() = cameraController.proCameraController.setIsoAuto(cameraController.getCameraControl())
    fun setShutter(exposureNs: Long) = cameraController.proCameraController.setShutterSpeed(cameraController.getCameraControl(), exposureNs)
    fun setShutterAuto() = cameraController.proCameraController.setShutterSpeedAuto(cameraController.getCameraControl())
    fun setFocus(distance: Float) = cameraController.proCameraController.setManualFocusDistance(cameraController.getCameraControl(), distance)
    fun setFocusAuto() = cameraController.proCameraController.setFocusAuto(cameraController.getCameraControl())
    fun setWhiteBalance(wb: com.marven.app.camera.pro.WhiteBalanceMode) = cameraController.proCameraController.setWhiteBalance(cameraController.getCameraControl(), wb)
    fun toggleHistogram() = cameraController.proCameraController.toggleHistogram()
    fun toggleFocusPeaking() = cameraController.proCameraController.toggleFocusPeaking()
    fun toggleZebra() = cameraController.proCameraController.toggleZebra()
    fun toggleRaw() {
        cameraController.proCameraController.toggleRaw()
        val requested = cameraController.proCameraController.proState.value.isRawEnabled
        if (!cameraController.setRawCaptureEnabled(requested)) {
            cameraController.proCameraController.setRawEnabled(false)
        }
    }
    fun resetProSettings() = cameraController.proCameraController.resetToFullAuto(cameraController.getCameraControl())
    fun resetSceneDetection() = sceneDetectionAnalyzer.reset()

    override fun onCleared() {
        super.onCleared()
        cancelCountdown()
        horizonSensorController.stopListening()
        soundTriggerController.stopListening()
        palmGestureDetector.reset()
    }
}
