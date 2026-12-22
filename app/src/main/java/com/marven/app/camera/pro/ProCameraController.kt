package com.marven.app.camera.pro

import android.hardware.camera2.CaptureRequest
import android.util.Log
import android.util.Range
import androidx.annotation.OptIn
import androidx.camera.camera2.interop.Camera2CameraControl
import androidx.camera.camera2.interop.CaptureRequestOptions
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.CameraControl
import com.marven.app.camera.CameraCapabilities
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
@OptIn(ExperimentalCamera2Interop::class)
class ProCameraController @Inject constructor(
    private val capabilities: CameraCapabilities
) {
    private val TAG = "ProCameraController"

    private val _proState = MutableStateFlow(ProCameraState())
    val proState: StateFlow<ProCameraState> = _proState.asStateFlow()

    fun updateLensCapabilities(isFront: Boolean) {
        val info = capabilities.getLensInfo(isFront) ?: return
        val current = _proState.value
        val isoR = runCatching { info.isoRange.lower..info.isoRange.upper }.getOrDefault(100..3200)
        val expR = runCatching { info.exposureTimeRange.lower..info.exposureTimeRange.upper }.getOrDefault(125_000L..1_000_000_000L)
        _proState.value = current.copy(
            iso = current.iso.copy(range = isoR),
            shutterSpeed = current.shutterSpeed.copy(range = expR),
            manualFocus = current.manualFocus.copy(maxFocusDistance = info.minFocusDistance),
            isRawSupported = info.supportsRaw
        )
    }

    fun setIso(cameraControl: CameraControl?, iso: Int) {
        val current = _proState.value
        val clamped = iso.coerceIn(current.iso.range)
        _proState.value = current.copy(
            iso = current.iso.copy(isAuto = false, currentIso = clamped)
        )
        applyProSettings(cameraControl)
    }

    fun setIsoAuto(cameraControl: CameraControl?) {
        val current = _proState.value
        _proState.value = current.copy(
            iso = current.iso.copy(isAuto = true)
        )
        applyProSettings(cameraControl)
    }

    fun setShutterSpeed(cameraControl: CameraControl?, exposureNs: Long) {
        val current = _proState.value
        val clamped = exposureNs.coerceIn(current.shutterSpeed.range)
        _proState.value = current.copy(
            shutterSpeed = current.shutterSpeed.copy(isAuto = false, currentExposureNs = clamped)
        )
        applyProSettings(cameraControl)
    }

    fun setShutterSpeedAuto(cameraControl: CameraControl?) {
        val current = _proState.value
        _proState.value = current.copy(
            shutterSpeed = current.shutterSpeed.copy(isAuto = true)
        )
        applyProSettings(cameraControl)
    }

    fun setManualFocusDistance(cameraControl: CameraControl?, distance: Float) {
        val current = _proState.value
        val clamped = distance.coerceIn(0.0f, current.manualFocus.maxFocusDistance)
        _proState.value = current.copy(
            manualFocus = current.manualFocus.copy(isAuto = false, focusDistance = clamped)
        )
        applyProSettings(cameraControl)
    }

    fun setFocusAuto(cameraControl: CameraControl?) {
        val current = _proState.value
        _proState.value = current.copy(
            manualFocus = current.manualFocus.copy(isAuto = true)
        )
        applyProSettings(cameraControl)
    }

    fun setWhiteBalance(cameraControl: CameraControl?, wb: WhiteBalanceMode) {
        _proState.value = _proState.value.copy(whiteBalance = wb)
        applyProSettings(cameraControl)
    }

    fun toggleHistogram() {
        val current = _proState.value
        _proState.value = current.copy(
            overlays = current.overlays.copy(histogramEnabled = !current.overlays.histogramEnabled)
        )
    }

    fun toggleFocusPeaking() {
        val current = _proState.value
        _proState.value = current.copy(
            overlays = current.overlays.copy(focusPeakingEnabled = !current.overlays.focusPeakingEnabled)
        )
    }

    fun toggleZebra() {
        val current = _proState.value
        _proState.value = current.copy(
            overlays = current.overlays.copy(zebraEnabled = !current.overlays.zebraEnabled)
        )
    }

    fun toggleRaw() {
        val current = _proState.value
        if (!current.isRawSupported) return
        _proState.value = current.copy(isRawEnabled = !current.isRawEnabled)
    }

    fun setRawEnabled(enabled: Boolean) {
        _proState.value = _proState.value.copy(isRawEnabled = enabled && _proState.value.isRawSupported)
    }

    fun resetToFullAuto(cameraControl: CameraControl?) {
        val current = _proState.value
        _proState.value = current.copy(
            iso = current.iso.copy(isAuto = true),
            shutterSpeed = current.shutterSpeed.copy(isAuto = true),
            manualFocus = current.manualFocus.copy(isAuto = true),
            whiteBalance = WhiteBalanceMode.AUTO
        )
        applyProSettings(cameraControl)
    }

    fun applyProSettings(cameraControl: CameraControl?) {
        if (cameraControl == null) return
        val state = _proState.value

        try {
            val camera2Control = Camera2CameraControl.from(cameraControl)
            val builder = CaptureRequestOptions.Builder()

            // 1. Exposure / ISO & Shutter
            val isManualExposure = !state.iso.isAuto || !state.shutterSpeed.isAuto
            if (isManualExposure) {
                builder.setCaptureRequestOption(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_OFF)
                if (!state.iso.isAuto) {
                    builder.setCaptureRequestOption(CaptureRequest.SENSOR_SENSITIVITY, state.iso.currentIso)
                }
                if (!state.shutterSpeed.isAuto) {
                    builder.setCaptureRequestOption(CaptureRequest.SENSOR_EXPOSURE_TIME, state.shutterSpeed.currentExposureNs)
                }
            } else {
                builder.setCaptureRequestOption(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_ON)
            }

            // 2. Focus Distance
            if (!state.manualFocus.isAuto) {
                builder.setCaptureRequestOption(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_OFF)
                builder.setCaptureRequestOption(CaptureRequest.LENS_FOCUS_DISTANCE, state.manualFocus.focusDistance)
            } else {
                builder.setCaptureRequestOption(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE)
            }

            // 3. White Balance
            val awbMode = when (state.whiteBalance) {
                WhiteBalanceMode.AUTO -> CaptureRequest.CONTROL_AWB_MODE_AUTO
                WhiteBalanceMode.DAYLIGHT -> CaptureRequest.CONTROL_AWB_MODE_DAYLIGHT
                WhiteBalanceMode.CLOUDY -> CaptureRequest.CONTROL_AWB_MODE_CLOUDY_DAYLIGHT
                WhiteBalanceMode.SHADE -> CaptureRequest.CONTROL_AWB_MODE_SHADE
                WhiteBalanceMode.TUNGSTEN -> CaptureRequest.CONTROL_AWB_MODE_INCANDESCENT
                WhiteBalanceMode.FLUORESCENT -> CaptureRequest.CONTROL_AWB_MODE_FLUORESCENT
            }
            builder.setCaptureRequestOption(CaptureRequest.CONTROL_AWB_MODE, awbMode)

            camera2Control.setCaptureRequestOptions(builder.build())
        } catch (e: Exception) {
            Log.e(TAG, "Failed to apply Pro camera settings via Camera2 interop", e)
        }
    }

    fun clearProOverrides(cameraControl: CameraControl?) {
        if (cameraControl == null) return
        try {
            val camera2Control = Camera2CameraControl.from(cameraControl)
            camera2Control.clearCaptureRequestOptions()
        } catch (e: Exception) {
            Log.e(TAG, "Failed to clear Pro camera overrides", e)
        }
    }
}
