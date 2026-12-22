package com.marven.app.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.marven.app.storage.StorageMode
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val repository: SettingsRepository
) : ViewModel() {

    val settings: StateFlow<CameraSettings> = repository.cameraSettings
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = CameraSettings()
        )

    fun toggleGrid() {
        viewModelScope.launch {
            repository.updateGrid(!settings.value.gridEnabled)
        }
    }

    fun setGridType(gridType: GridType) {
        viewModelScope.launch {
            repository.updateGridType(gridType)
        }
    }

    fun cycleGridType() {
        val next = when (settings.value.gridType) {
            GridType.RULE_OF_THIRDS -> GridType.GOLDEN_RATIO
            GridType.GOLDEN_RATIO -> GridType.DIAGONAL
            GridType.DIAGONAL -> GridType.RULE_OF_THIRDS
        }
        setGridType(next)
    }

    fun toggleLevel() {
        viewModelScope.launch {
            repository.updateLevel(!settings.value.levelEnabled)
        }
    }

    fun toggleShutterSound() {
        viewModelScope.launch {
            repository.updateShutterSound(!settings.value.shutterSound)
        }
    }

    fun toggleLocationTag() {
        viewModelScope.launch {
            repository.updateLocationTag(!settings.value.locationTag)
        }
    }

    fun toggleMirrorFront() {
        viewModelScope.launch {
            repository.updateMirrorFront(!settings.value.mirrorFrontCamera)
        }
    }

    fun toggleHdrAuto() {
        viewModelScope.launch {
            repository.updateHdrAuto(!settings.value.hdrAuto)
        }
    }

    fun toggleStabilization() {
        viewModelScope.launch { repository.updateStabilization(!settings.value.stabilizationEnabled) }
    }

    fun setPhotoQuality(quality: QualityPreset) {
        viewModelScope.launch {
            repository.updatePhotoQuality(quality)
        }
    }

    fun setVideoResolution(res: VideoResolution) {
        viewModelScope.launch {
            repository.updateVideoResolution(res)
        }
    }

    fun setVideoFps(fps: Int) {
        viewModelScope.launch {
            repository.updateVideoFps(fps)
        }
    }

    fun setAspectRatio(ratio: AspectRatioOption) {
        viewModelScope.launch {
            repository.updateAspectRatio(ratio)
        }
    }

    fun cycleAspectRatio() {
        viewModelScope.launch {
            val next = when (settings.value.aspectRatio) {
                AspectRatioOption.RATIO_4_3 -> AspectRatioOption.RATIO_16_9
                AspectRatioOption.RATIO_16_9 -> AspectRatioOption.RATIO_1_1
                AspectRatioOption.RATIO_1_1 -> AspectRatioOption.RATIO_4_3
            }
            repository.updateAspectRatio(next)
        }
    }

    fun setStorageMode(mode: StorageMode) {
        viewModelScope.launch {
            repository.updateStorageMode(mode)
        }
    }

    fun setStorageFolderName(folder: String) {
        viewModelScope.launch {
            repository.updateStorageFolderName(folder.trim().ifEmpty { "MarvenCam" })
        }
    }

    fun setShowInSystemGallery(show: Boolean) {
        viewModelScope.launch {
            repository.updateShowInSystemGallery(show)
        }
    }

    fun toggleAiSceneDetection() {
        viewModelScope.launch {
            repository.updateAiSceneDetection(!settings.value.aiSceneDetectionEnabled)
        }
    }

    fun toggleAiCompositionGuidance() {
        viewModelScope.launch {
            repository.updateAiCompositionGuidance(!settings.value.aiCompositionGuidanceEnabled)
        }
    }

    fun setTimerOption(option: TimerOption) {
        viewModelScope.launch {
            repository.updateTimerOption(option)
        }
    }

    fun cycleTimerOption() {
        viewModelScope.launch {
            val next = when (settings.value.timerOption) {
                TimerOption.OFF -> TimerOption.TIMER_3S
                TimerOption.TIMER_3S -> TimerOption.TIMER_5S
                TimerOption.TIMER_5S -> TimerOption.TIMER_10S
                TimerOption.TIMER_10S -> TimerOption.OFF
            }
            repository.updateTimerOption(next)
        }
    }

    fun togglePalmGesture() {
        viewModelScope.launch {
            repository.updatePalmGesture(!settings.value.palmGestureEnabled)
        }
    }

    fun toggleAudioTrigger() {
        viewModelScope.launch {
            repository.updateAudioTrigger(!settings.value.audioTriggerEnabled)
        }
    }

    fun toggleFloatingShutter() {
        viewModelScope.launch {
            repository.updateFloatingShutter(!settings.value.floatingShutterEnabled)
        }
    }

    fun toggleWatermark() {
        viewModelScope.launch {
            repository.updateWatermarkEnabled(!settings.value.watermarkEnabled)
        }
    }

    fun setWatermarkCustomText(text: String) {
        viewModelScope.launch {
            repository.updateWatermarkCustomText(text)
        }
    }

    fun toggleWatermarkTimestamp() {
        viewModelScope.launch {
            repository.updateWatermarkIncludeTimestamp(!settings.value.watermarkIncludeTimestamp)
        }
    }

    fun toggleWatermarkExif() {
        viewModelScope.launch {
            repository.updateWatermarkIncludeExif(!settings.value.watermarkIncludeExif)
        }
    }

    fun toggleWatermarkLogo() {
        viewModelScope.launch {
            repository.updateWatermarkIncludeLogo(!settings.value.watermarkIncludeLogo)
        }
    }

    fun setWatermarkPosition(position: com.marven.app.capture.watermark.WatermarkPosition) {
        viewModelScope.launch {
            repository.updateWatermarkPosition(position)
        }
    }

    fun toggleLabSkyEnhancement() {
        viewModelScope.launch {
            repository.updateLabSkyEnhancement(!settings.value.labSkyEnhancement)
        }
    }

    fun toggleLabAstrophotography() {
        viewModelScope.launch {
            repository.updateLabAstrophotography(!settings.value.labAstrophotography)
        }
    }

    fun toggleLabMotionBlur() {
        viewModelScope.launch {
            repository.updateLabMotionBlur(!settings.value.labMotionBlur)
        }
    }

    fun toggleLabSuperResolution() {
        viewModelScope.launch {
            repository.updateLabSuperResolution(!settings.value.labSuperResolution)
        }
    }
}
