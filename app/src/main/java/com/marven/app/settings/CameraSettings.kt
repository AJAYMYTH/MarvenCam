package com.marven.app.settings

import com.marven.app.storage.StorageMode

enum class QualityPreset(val label: String, val jpegQuality: Int) {
    HIGH("High (100% Quality)", 100),
    MEDIUM("Medium (88% Balanced)", 88),
    LOW("Low (72% Speed)", 72)
}

enum class VideoResolution(val label: String) {
    UHD_4K("4K UHD"),
    FHD_1080P("1080p FHD"),
    HD_720P("720p HD")
}

enum class AspectRatioOption(val label: String) {
    RATIO_4_3("4:3"),
    RATIO_16_9("16:9"),
    RATIO_1_1("1:1")
}

enum class TimerOption(val seconds: Int, val label: String) {
    OFF(0, "Off"),
    TIMER_3S(3, "3s"),
    TIMER_5S(5, "5s"),
    TIMER_10S(10, "10s")
}

enum class GridType(val label: String) {
    RULE_OF_THIRDS("Rule of Thirds"),
    GOLDEN_RATIO("Golden Ratio (Phi)"),
    DIAGONAL("Diagonals")
}

data class CameraSettings(
    val photoQuality: QualityPreset = QualityPreset.HIGH,
    val videoResolution: VideoResolution = VideoResolution.FHD_1080P,
    val videoFps: Int = 30,
    val aspectRatio: AspectRatioOption = AspectRatioOption.RATIO_4_3,
    val gridEnabled: Boolean = false,
    val gridType: GridType = GridType.RULE_OF_THIRDS,
    val levelEnabled: Boolean = false,
    val shutterSound: Boolean = true,
    val locationTag: Boolean = false,
    val mirrorFrontCamera: Boolean = true,
    val hdrAuto: Boolean = true,
    val stabilizationEnabled: Boolean = true,
    val storageMode: StorageMode = StorageMode.EXISTING_GALLERY,
    val storageFolderName: String = "MarvenCam",
    val showInSystemGallery: Boolean = true,
    val aiSceneDetectionEnabled: Boolean = true,
    val aiCompositionGuidanceEnabled: Boolean = true,
    val timerOption: TimerOption = TimerOption.OFF,
    val palmGestureEnabled: Boolean = true,
    val audioTriggerEnabled: Boolean = false,
    val floatingShutterEnabled: Boolean = false,
    val watermarkEnabled: Boolean = false,
    val watermarkCustomText: String = "",
    val watermarkIncludeTimestamp: Boolean = true,
    val watermarkIncludeExif: Boolean = true,
    val watermarkIncludeLogo: Boolean = false,
    val watermarkPosition: com.marven.app.capture.watermark.WatermarkPosition = com.marven.app.capture.watermark.WatermarkPosition.BOTTOM_LEFT,
    val labSkyEnhancement: Boolean = false,
    val labAstrophotography: Boolean = false,
    val labMotionBlur: Boolean = false,
    val labSuperResolution: Boolean = false
)
