package com.marven.app.ui.camera

import android.net.Uri
import androidx.compose.ui.geometry.Offset
import com.marven.app.camera.CameraMode
import com.marven.app.camera.FlashMode
import com.marven.app.camera.FocusState
import com.marven.app.camera.ModeAvailability

data class CameraUiState(
    val currentMode: CameraMode = CameraMode.Photo,
    val availableModes: List<ModeAvailability> = emptyList(),
    val zoomRatio: Float = 1.0f,
    val availableLenses: List<Float> = listOf(1.0f),
    val flashMode: FlashMode = FlashMode.AUTO,
    val isRecording: Boolean = false,
    val isPaused: Boolean = false,
    val recordingDurationSeconds: Long = 0L,
    val focusState: FocusState = FocusState.Idle,
    val focusPosition: Offset? = null,
    val isFrontCamera: Boolean = false,
    val lastCapturedThumbnail: Uri? = null,
    val capturedPhotoPreviewUri: Uri? = null,
    val isQuickSettingsOpen: Boolean = false,
    val isCapturing: Boolean = false,
    val isTakingSnapshot: Boolean = false,
    val transitionBitmap: android.graphics.Bitmap? = null,
    val isTransitioning: Boolean = false,
    val gridEnabled: Boolean = false,
    val levelEnabled: Boolean = false,
    val hasCameraPermission: Boolean = false,
    val hasAudioPermission: Boolean = false,
    val proState: com.marven.app.camera.pro.ProCameraState = com.marven.app.camera.pro.ProCameraState(),
    val histogram: FloatArray = FloatArray(64),
    val proFrameOverlay: com.marven.app.camera.pro.ProFrameOverlay = com.marven.app.camera.pro.ProFrameOverlay(),
    val timeLapseSession: com.marven.app.capture.TimeLapseSessionState = com.marven.app.capture.TimeLapseSessionState(),
    val documentFilter: com.marven.app.capture.DocumentFilter = com.marven.app.capture.DocumentFilter.ENHANCE_COLOR,
    val isBokehSupported: Boolean = false,
    val isNightSupported: Boolean = false,
    val isHdrSupported: Boolean = false,
    val aiSceneDetectionEnabled: Boolean = true,
    val aiCompositionGuidanceEnabled: Boolean = true,
    val detectedScene: com.marven.app.ai.scene.DetectedScene = com.marven.app.ai.scene.DetectedScene.NONE,
    val horizonState: com.marven.app.ai.composition.HorizonState = com.marven.app.ai.composition.HorizonState(),
    val countdownSecondsRemaining: Int = 0,
    val timerOption: com.marven.app.settings.TimerOption = com.marven.app.settings.TimerOption.OFF,
    val palmGestureEnabled: Boolean = true,
    val audioTriggerEnabled: Boolean = false,
    val floatingShutterEnabled: Boolean = false,
    val isPalmDetected: Boolean = false,
    val isMicListening: Boolean = false,
    val isBurstCapturing: Boolean = false,
    val burstCount: Int = 0,
    val storageStatus: com.marven.app.storage.StorageStatus = com.marven.app.storage.StorageStatus(),
    val exposureIndex: Int = 0,
    val exposureRange: IntRange = -4..4,
    val nightCountdownSeconds: Int = 0,
    val portraitAperture: com.marven.app.editor.PortraitAperture = com.marven.app.editor.PortraitAperture.F2_0,
    val skinStats: com.marven.app.camera.skin.SkinStats = com.marven.app.camera.skin.SkinStats.EMPTY
)
