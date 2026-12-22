package com.marven.app.ui.camera

import android.media.MediaActionSound
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.Photo
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.marven.app.motion.MotionViewModel
import com.marven.app.settings.AspectRatioOption
import com.marven.app.settings.QualityPreset
import com.marven.app.settings.SettingsViewModel
import com.marven.app.settings.VideoResolution
import com.marven.app.ui.theme.ProAccentAmber
import com.marven.app.ui.theme.RecordingRed

@Composable
fun CameraScreen(
    onNavigateToGallery: () -> Unit,
    onNavigateToSettings: () -> Unit,
    cameraViewModel: CameraViewModel = hiltViewModel(),
    settingsViewModel: SettingsViewModel = hiltViewModel(),
    motionViewModel: MotionViewModel = hiltViewModel()
) {
    val uiState by cameraViewModel.uiState.collectAsStateWithLifecycle()
    val motionPref by motionViewModel.motionPreference.collectAsStateWithLifecycle()
    val settings by settingsViewModel.settings.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current
    val haptic = LocalHapticFeedback.current
    val sound = remember { MediaActionSound() }
    var isMoreModesOpen by remember { mutableStateOf(false) }
    var activePreviewView by remember { mutableStateOf<androidx.camera.view.PreviewView?>(null) }

    LaunchedEffect(lifecycleOwner) {
        cameraViewModel.bindCamera(lifecycleOwner)
    }

    LaunchedEffect(settings) {
        cameraViewModel.cameraController.updateSettings(settings)
    }

    // Framing container sized according to the selected aspect ratio
    val previewModifier = when (settings.aspectRatio) {
        AspectRatioOption.RATIO_4_3 -> Modifier
            .fillMaxWidth()
            .aspectRatio(3f / 4f)
        AspectRatioOption.RATIO_1_1 -> Modifier
            .fillMaxWidth()
            .aspectRatio(1f)
        AspectRatioOption.RATIO_16_9 -> Modifier
            .fillMaxSize()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
        contentAlignment = Alignment.Center
    ) {
        // 1. Live CameraX Viewfinder Surface Box (Respects Aspect Ratio)
        Box(
            modifier = previewModifier
                .clipToBounds(),
            contentAlignment = Alignment.Center
        ) {
            CameraPreview(
                cameraController = cameraViewModel.cameraController,
                currentZoom = uiState.zoomRatio,
                onFocusTap = { offset, w, h ->
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    cameraViewModel.triggerFocus(offset, w, h)
                },
                onFocusLock = { offset, w, h ->
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    cameraViewModel.lockFocus(offset, w, h)
                },
                onZoomChange = { zoom -> cameraViewModel.setZoom(zoom) },
                onDoubleTap = { cameraViewModel.switchCamera(activePreviewView) },
                onVerticalSwipe = { up ->
                    if (up) cameraViewModel.setMode(com.marven.app.camera.CameraMode.Pro)
                    else cameraViewModel.toggleQuickSettings()
                },
                onHorizontalSwipe = { isLeft ->
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    if (isLeft) cameraViewModel.switchNextMode()
                    else cameraViewModel.switchPreviousMode()
                },
                onPreviewReady = { previewView ->
                    activePreviewView = previewView
                    cameraViewModel.previewBitmapProvider = { previewView.bitmap }
                },
                modifier = Modifier.fillMaxSize()
            )

            // 2. Composition Grid Overlay (Rule of Thirds, Golden Ratio, Diagonal)
            if (settings.gridEnabled) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height
                    val lineColor = Color.White.copy(alpha = 0.35f)
                    val strokeWidth = 1.dp.toPx()

                    when (settings.gridType) {
                        com.marven.app.settings.GridType.RULE_OF_THIRDS -> {
                            drawLine(lineColor, Offset(w / 3f, 0f), Offset(w / 3f, h), strokeWidth)
                            drawLine(lineColor, Offset(2f * w / 3f, 0f), Offset(2f * w / 3f, h), strokeWidth)
                            drawLine(lineColor, Offset(0f, h / 3f), Offset(w, h / 3f), strokeWidth)
                            drawLine(lineColor, Offset(0f, 2f * h / 3f), Offset(w, 2f * h / 3f), strokeWidth)
                        }
                        com.marven.app.settings.GridType.GOLDEN_RATIO -> {
                            val x1 = w * 0.382f
                            val x2 = w * 0.618f
                            val y1 = h * 0.382f
                            val y2 = h * 0.618f
                            drawLine(lineColor, Offset(x1, 0f), Offset(x1, h), strokeWidth)
                            drawLine(lineColor, Offset(x2, 0f), Offset(x2, h), strokeWidth)
                            drawLine(lineColor, Offset(0f, y1), Offset(w, y1), strokeWidth)
                            drawLine(lineColor, Offset(0f, y2), Offset(w, y2), strokeWidth)

                            val markerColor = Color(0xFFFFD54F).copy(alpha = 0.6f)
                            val markerRadius = 3.dp.toPx()
                            drawCircle(markerColor, markerRadius, Offset(x1, y1))
                            drawCircle(markerColor, markerRadius, Offset(x2, y1))
                            drawCircle(markerColor, markerRadius, Offset(x1, y2))
                            drawCircle(markerColor, markerRadius, Offset(x2, y2))
                        }
                        com.marven.app.settings.GridType.DIAGONAL -> {
                            drawLine(lineColor, Offset(0f, 0f), Offset(w, h), strokeWidth)
                            drawLine(lineColor, Offset(w, 0f), Offset(0f, h), strokeWidth)
                            val subLineColor = lineColor.copy(alpha = 0.22f)
                            drawLine(subLineColor, Offset(0f, h), Offset(w * 0.5f, 0f), strokeWidth)
                            drawLine(subLineColor, Offset(w, h), Offset(w * 0.5f, 0f), strokeWidth)
                            drawLine(subLineColor, Offset(0f, 0f), Offset(w * 0.5f, h), strokeWidth)
                            drawLine(subLineColor, Offset(w, 0f), Offset(w * 0.5f, h), strokeWidth)
                        }
                    }
                }
            }

            // 3. Smart Horizon Level Guide Overlay
            com.marven.app.ui.camera.ai.InteractiveHorizonLevel(
                horizonState = uiState.horizonState,
                enabled = settings.levelEnabled,
                modifier = Modifier.align(Alignment.Center)
            )

            // 4. Focus Indicator Overlay with EV Compensation Slider
            FocusIndicator(
                focusState = uiState.focusState,
                position = uiState.focusPosition,
                exposureIndex = uiState.exposureIndex,
                exposureRange = uiState.exposureRange,
                onExposureChange = { cameraViewModel.setExposure(it) }
            )

            // 5. Pro Mode Luminance Histogram Overlay
            if (uiState.currentMode == com.marven.app.camera.CameraMode.Pro && uiState.proState.overlays.histogramEnabled) {
                com.marven.app.ui.camera.pro.LuminanceHistogramView(
                    histogram = uiState.histogram,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(top = 70.dp, start = 16.dp)
                )
            }

            if (uiState.currentMode == com.marven.app.camera.CameraMode.Pro) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    if (uiState.proState.overlays.zebraEnabled) {
                        uiState.proFrameOverlay.zebraPoints.forEach { (x, y) ->
                            val px = x * size.width; val py = y * size.height
                            drawLine(Color.White.copy(alpha = .72f), Offset(px - 8.dp.toPx(), py + 8.dp.toPx()), Offset(px + 8.dp.toPx(), py - 8.dp.toPx()), 2.dp.toPx())
                        }
                    }
                    if (uiState.proState.overlays.focusPeakingEnabled) {
                        uiState.proFrameOverlay.focusPoints.forEach { (x, y) ->
                            drawCircle(Color(0xFF00E676), 2.dp.toPx(), Offset(x * size.width, y * size.height))
                        }
                    }
                }
            }

            // 6. Portrait Mode Bokeh Overlay
            if (uiState.currentMode == com.marven.app.camera.CameraMode.Portrait) {
                PortraitModeOverlay(
                    isBokehHardwareSupported = uiState.isBokehSupported,
                    currentAperture = uiState.portraitAperture,
                    onApertureSelect = { cameraViewModel.setPortraitAperture(it) },
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 70.dp)
                )
            }

            // 7. Night Mode Overlay
            if (uiState.currentMode == com.marven.app.camera.CameraMode.Night) {
                NightModeOverlay(
                    isNightHardwareSupported = uiState.isNightSupported,
                    isCapturing = uiState.isCapturing,
                    countdownSeconds = uiState.nightCountdownSeconds,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 70.dp)
                )
            }

            // 8. Document Scanner Framing Guide
            if (uiState.currentMode == com.marven.app.camera.CameraMode.Document) {
                DocumentScannerGuide(
                    currentFilter = uiState.documentFilter,
                    onFilterSelect = { filter -> cameraViewModel.setDocumentFilter(filter) }
                )
            }

            // 9. Freeze-Frame Blur Transition on Rebind / Flip (motion-aware)
            com.marven.app.motion.MarvenAnimatedVisibility(
                visible = uiState.isTransitioning && uiState.transitionBitmap != null,
                modifier = Modifier.fillMaxSize()
            ) {
                uiState.transitionBitmap?.let { bmp ->
                    androidx.compose.foundation.Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = androidx.compose.ui.layout.ContentScale.Crop
                    )
                }
            }
        }

        // 5. Visual Shutter Flash Feedback (motion-aware)
        com.marven.app.motion.MarvenAnimatedVisibility(
            visible = uiState.isCapturing || uiState.isTakingSnapshot
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.White.copy(alpha = 0.75f))
            )
        }

        // 6. If Video is Recording: Show Dedicated Video Capturing Screen
        if (uiState.isRecording) {
            VideoCapturingOverlay(
                isRecording = uiState.isRecording,
                isPaused = uiState.isPaused,
                durationSeconds = uiState.recordingDurationSeconds,
                videoResolutionLabel = settings.videoResolution.label,
                onPause = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    cameraViewModel.pauseVideoRecording()
                },
                onResume = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    cameraViewModel.resumeVideoRecording()
                },
                onStop = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    cameraViewModel.stopVideoRecording()
                },
                onTakeSnapshot = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    if (settings.shutterSound) {
                        sound.play(MediaActionSound.SHUTTER_CLICK)
                    }
                    cameraViewModel.takeSnapshotDuringVideo()
                },
                modifier = Modifier.fillMaxSize()
            )
        } else {
            // 7. Top Controls Bar (Flash, Aspect Ratio, Timer, Quick Settings, Motion, Settings)
            TopBar(
                flashMode = uiState.flashMode,
                aspectRatio = settings.aspectRatio,
                timerOption = settings.timerOption,
                hdrEnabled = settings.hdrAuto,
                isHdrSupported = uiState.isHdrSupported,
                isMicListening = uiState.isMicListening,
                motionPreference = motionPref,
                onFlashClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    cameraViewModel.cycleFlash()
                },
                onAspectRatioClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    settingsViewModel.cycleAspectRatio()
                },
                onTimerClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    settingsViewModel.cycleTimerOption()
                },
                onHdrClick = { settingsViewModel.toggleHdrAuto() },
                onMotionClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    motionViewModel.cycleMotionPreference()
                },
                onSetMotion = { motionViewModel.setMotionPreference(it) },
                onQuickSettingsClick = { cameraViewModel.toggleQuickSettings() },
                onSettingsClick = onNavigateToSettings,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .displayCutoutPadding()
            )

            // AI Scene Detection Banner
            com.marven.app.ui.camera.ai.SceneRecommendationBanner(
                detectedScene = uiState.detectedScene,
                currentMode = uiState.currentMode,
                enabled = uiState.aiSceneDetectionEnabled,
                onSwitchMode = { mode ->
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    cameraViewModel.setCameraMode(mode)
                },
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 56.dp)
            )

            // Storage Monitor Badge (photos/video time remaining & low disk space warning)
            StorageBadge(
                storageStatus = uiState.storageStatus,
                currentMode = uiState.currentMode,
                onClick = onNavigateToSettings,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(top = 56.dp, end = 16.dp)
            )

            // Floating Shutter Button
            FloatingShutterButton(
                enabled = settings.floatingShutterEnabled,
                onCapture = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    if (settings.shutterSound) {
                        sound.play(MediaActionSound.SHUTTER_CLICK)
                    }
                    cameraViewModel.capture()
                },
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 24.dp)
            )

            // 8. Bottom Controls Section
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Time Lapse Interval Picker
                com.marven.app.motion.MarvenAnimatedVisibility(
                    visible = uiState.currentMode == com.marven.app.camera.CameraMode.TimeLapse
                ) {
                    TimeLapseOverlay(
                        sessionState = uiState.timeLapseSession,
                        onIntervalSelected = { interval -> cameraViewModel.setTimeLapseInterval(interval) },
                        modifier = Modifier.padding(bottom = 6.dp)
                    )
                }

                // Pro Controls Panel
                com.marven.app.motion.MarvenAnimatedVisibility(
                    visible = uiState.currentMode == com.marven.app.camera.CameraMode.Pro
                ) {
                    com.marven.app.ui.camera.pro.ProControlsPanel(
                        state = uiState.proState,
                        onSetIso = { iso -> cameraViewModel.setIso(iso) },
                        onSetIsoAuto = { cameraViewModel.setIsoAuto() },
                        onSetShutter = { exposureNs -> cameraViewModel.setShutter(exposureNs) },
                        onSetShutterAuto = { cameraViewModel.setShutterAuto() },
                        onSetFocus = { distance -> cameraViewModel.setFocus(distance) },
                        onSetFocusAuto = { cameraViewModel.setFocusAuto() },
                        onSetWhiteBalance = { wb -> cameraViewModel.setWhiteBalance(wb) },
                        onToggleHistogram = { cameraViewModel.toggleHistogram() },
                        onToggleFocusPeaking = { cameraViewModel.toggleFocusPeaking() },
                        onToggleZebra = { cameraViewModel.toggleZebra() },
                        onToggleRaw = { cameraViewModel.toggleRaw() },
                        onResetAll = { cameraViewModel.resetProSettings() },
                        modifier = Modifier.padding(bottom = 6.dp)
                    )
                }

                // Zoom Selector Buttons with continuous slider & presets
                ZoomControls(
                    currentZoom = uiState.zoomRatio,
                    availableLenses = uiState.availableLenses,
                    onZoomSelect = { ratio ->
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        cameraViewModel.animateZoomTo(ratio, motionPref)
                    }
                )

                Spacer(Modifier.height(12.dp))

                // Mode Carousel
                ModeCarousel(
                    modes = uiState.availableModes,
                    selectedMode = uiState.currentMode,
                    onModeSelect = { mode ->
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        cameraViewModel.setMode(mode)
                    },
                    onMoreClick = { isMoreModesOpen = true }
                )

                Spacer(Modifier.height(16.dp))

                // Shutter & Bottom Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 32.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Gallery Thumbnail Button
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .border(2.dp, Color.White, CircleShape)
                            .background(Color.DarkGray)
                            .clickable { onNavigateToGallery() }
                    ) {
                        if (uiState.lastCapturedThumbnail != null) {
                            AsyncImage(
                                model = ImageRequest.Builder(LocalContext.current)
                                    .data(uiState.lastCapturedThumbnail)
                                    .crossfade(true)
                                    .build(),
                                contentDescription = "Last photo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.Photo,
                                contentDescription = "Gallery",
                                tint = Color.White
                            )
                        }
                    }

                    // Shutter Button with tactile spring physics & long-press burst
                    ShutterButton(
                        currentMode = uiState.currentMode,
                        isRecording = uiState.isRecording,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            if (settings.shutterSound) {
                                sound.play(MediaActionSound.SHUTTER_CLICK)
                            }
                            cameraViewModel.capture()
                        },
                        onLongClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            cameraViewModel.startBurstCapture()
                        },
                        burstCount = uiState.burstCount
                    )

                    // Switch Camera Lens Button
                    IconButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            cameraViewModel.switchCamera(activePreviewView)
                        },
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.2f))
                    ) {
                        Icon(
                            imageVector = Icons.Default.Cameraswitch,
                            contentDescription = "Switch Camera",
                            tint = Color.White,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }

                Spacer(Modifier.height(16.dp))
            }
        }

        // 9. Quick Settings Modal Bottom Sheet
        if (uiState.isQuickSettingsOpen) {
            QuickSettingsSheet(
                settings = settings,
                flashMode = uiState.flashMode,
                motionPreference = motionPref,
                isHdrSupported = uiState.isHdrSupported,
                onToggleHdr = { settingsViewModel.toggleHdrAuto() },
                onCycleFlash = { cameraViewModel.cycleFlash() },
                onCycleTimer = { settingsViewModel.cycleTimerOption() },
                onToggleRaw = { cameraViewModel.toggleRaw() },
                onCycleFps = {
                    val next = when (settings.videoFps) { 30 -> 60; 60 -> 24; else -> 30 }
                    settingsViewModel.setVideoFps(next)
                },
                onToggleStabilization = { settingsViewModel.toggleStabilization() },
                onToggleGrid = { settingsViewModel.toggleGrid() },
                onToggleLevel = { settingsViewModel.toggleLevel() },
                onToggleWatermark = { settingsViewModel.toggleWatermark() },
                onCycleVideoResolution = {
                    val next = when (settings.videoResolution) {
                        VideoResolution.FHD_1080P -> VideoResolution.UHD_4K
                        VideoResolution.UHD_4K -> VideoResolution.HD_720P
                        VideoResolution.HD_720P -> VideoResolution.FHD_1080P
                    }
                    settingsViewModel.setVideoResolution(next)
                },
                onCycleMotion = { motionViewModel.cycleMotionPreference() },
                onDismiss = { cameraViewModel.closeQuickSettings() }
            )
        }

        if (isMoreModesOpen) {
            MoreModesSheet(
                modes = uiState.availableModes,
                onSelect = { mode -> cameraViewModel.setMode(mode); isMoreModesOpen = false },
                onDismiss = { isMoreModesOpen = false }
            )
        }

        // 10. Simple Captured Image Review Screen Overlay
        uiState.capturedPhotoPreviewUri?.let { previewUri ->
            CapturedImagePreviewScreen(
                imageUri = previewUri,
                onDismiss = { cameraViewModel.dismissCapturedPhoto() },
                onRetake = {
                    cameraViewModel.deleteCapturedPhoto(previewUri)
                },
                onDelete = {
                    cameraViewModel.deleteCapturedPhoto(previewUri)
                },
                onNavigateToGallery = {
                    cameraViewModel.dismissCapturedPhoto()
                    onNavigateToGallery()
                },
                modifier = Modifier.fillMaxSize()
            )
        }

        // 11. Hands-Free Countdown Timer Overlay
        CountdownTimerOverlay(
            secondsRemaining = uiState.countdownSecondsRemaining,
            onCancel = { cameraViewModel.cancelCountdown() }
        )
    }
}
