package com.marven.app.camera

import androidx.camera.core.CameraControl
import androidx.camera.core.CameraInfo
import androidx.camera.core.ExposureState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ExposureController @Inject constructor() {
    private val _exposureIndex = MutableStateFlow(0)
    val exposureIndex: StateFlow<Int> = _exposureIndex.asStateFlow()

    private val _exposureRange = MutableStateFlow(-4..4)
    val exposureRange: StateFlow<IntRange> = _exposureRange.asStateFlow()

    fun updateExposureState(cameraInfo: CameraInfo?) {
        val state: ExposureState? = cameraInfo?.exposureState
        if (state != null && state.isExposureCompensationSupported) {
            _exposureRange.value = state.exposureCompensationRange.lower..state.exposureCompensationRange.upper
            _exposureIndex.value = state.exposureCompensationIndex
        }
    }

    fun setExposure(cameraControl: CameraControl?, index: Int) {
        if (cameraControl == null) return
        val clamped = index.coerceIn(_exposureRange.value)
        _exposureIndex.value = clamped
        cameraControl.setExposureCompensationIndex(clamped)
    }

    /**
     * Applies a +0.3 to +0.7 EV compensation bias when the detected face is substantially darker
     * than the scene background (e.g. backlit portrait or strong backlight).
     */
    fun applyBacklitFaceBias(
        cameraControl: CameraControl?,
        faceLuma: Float,
        sceneLuma: Float,
        stepEv: Float = 0.33f
    ): Boolean {
        if (cameraControl == null) return false
        val lumaDifference = sceneLuma - faceLuma
        if (faceLuma < 100f && lumaDifference > 40f) {
            val stepsNeeded = kotlin.math.round(0.5f / stepEv).toInt().coerceIn(1, 2)
            val currentIdx = _exposureIndex.value
            if (currentIdx < stepsNeeded) {
                setExposure(cameraControl, stepsNeeded)
                return true
            }
        }
        return false
    }
}