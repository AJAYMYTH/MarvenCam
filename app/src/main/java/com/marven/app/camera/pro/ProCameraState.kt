package com.marven.app.camera.pro

data class IsoState(
    val isAuto: Boolean = true,
    val currentIso: Int = 100,
    val range: IntRange = 100..3200
)

data class ShutterSpeedState(
    val isAuto: Boolean = true,
    val currentExposureNs: Long = 10_000_000L, // 1/100s default
    val range: LongRange = 125_000L..1_000_000_000L // 1/8000s to 1s
) {
    val displayString: String
        get() {
            if (isAuto) return "Auto"
            val seconds = currentExposureNs / 1_000_000_000.0
            return if (seconds >= 1.0) {
                String.format("%.1fs", seconds)
            } else {
                val denom = (1.0 / seconds).toInt()
                "1/${denom}s"
            }
        }
}

data class ManualFocusState(
    val isAuto: Boolean = true,
    val focusDistance: Float = 0.0f, // 0.0 = infinity, max = closest
    val maxFocusDistance: Float = 10.0f
)

enum class WhiteBalanceMode(val label: String) {
    AUTO("Auto"),
    DAYLIGHT("Daylight (5500K)"),
    CLOUDY("Cloudy (6500K)"),
    SHADE("Shade (7500K)"),
    TUNGSTEN("Incandescent (3200K)"),
    FLUORESCENT("Fluorescent (4000K)")
}

data class ProOverlaysState(
    val histogramEnabled: Boolean = true,
    val focusPeakingEnabled: Boolean = false,
    val zebraEnabled: Boolean = false
)

data class ProCameraState(
    val iso: IsoState = IsoState(),
    val shutterSpeed: ShutterSpeedState = ShutterSpeedState(),
    val manualFocus: ManualFocusState = ManualFocusState(),
    val whiteBalance: WhiteBalanceMode = WhiteBalanceMode.AUTO,
    val overlays: ProOverlaysState = ProOverlaysState(),
    val isRawEnabled: Boolean = false,
    val isRawSupported: Boolean = false
)
