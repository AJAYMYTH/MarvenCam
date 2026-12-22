package com.marven.app.camera

sealed class CameraMode(val title: String) {
    data object Photo : CameraMode("PHOTO")
    data object Video : CameraMode("VIDEO")
    data object Portrait : CameraMode("PORTRAIT")
    data object Night : CameraMode("NIGHT")
    data object Pro : CameraMode("PRO")
    data object SlowMotion : CameraMode("SLOW-MO")
    data object TimeLapse : CameraMode("TIME-LAPSE")
    data object Document : CameraMode("DOCUMENT")
    data object Panorama : CameraMode("PANORAMA")
    data object LongExposure : CameraMode("LONG EXP")

    companion object {
        val ALL_MODES: List<CameraMode>
            get() = listOf(Photo, Video, Portrait, Night, Pro, SlowMotion, TimeLapse, Document, Panorama, LongExposure)
    }
}

data class ModeAvailability(
    val mode: CameraMode,
    val isHardwareSupported: Boolean,
    val isEnabledByUser: Boolean = true
)