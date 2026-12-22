package com.marven.app.camera

import androidx.camera.core.CameraControl
import androidx.camera.core.CameraInfo
import androidx.camera.core.CameraSelector
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LensController @Inject constructor() {
    private val _currentLensFacing = MutableStateFlow(CameraSelector.LENS_FACING_BACK)
    val currentLensFacing: StateFlow<Int> = _currentLensFacing.asStateFlow()

    private val _zoomRatio = MutableStateFlow(1.0f)
    val zoomRatio: StateFlow<Float> = _zoomRatio.asStateFlow()

    private val _minZoom = MutableStateFlow(1.0f)
    val minZoom: StateFlow<Float> = _minZoom.asStateFlow()

    private val _maxZoom = MutableStateFlow(10.0f)
    val maxZoom: StateFlow<Float> = _maxZoom.asStateFlow()

    fun updateZoomBounds(cameraInfo: CameraInfo?) {
        val zoomState = cameraInfo?.zoomState?.value ?: return
        _minZoom.value = zoomState.minZoomRatio
        _maxZoom.value = zoomState.maxZoomRatio
        _zoomRatio.value = zoomState.zoomRatio
    }

    fun setZoom(cameraControl: CameraControl?, ratio: Float) {
        if (cameraControl == null) return
        val clamped = ratio.coerceIn(_minZoom.value, _maxZoom.value)
        _zoomRatio.value = clamped
        cameraControl.setZoomRatio(clamped)
    }

    fun toggleLensFacing(): Int {
        val next = if (_currentLensFacing.value == CameraSelector.LENS_FACING_BACK) {
            CameraSelector.LENS_FACING_FRONT
        } else {
            CameraSelector.LENS_FACING_BACK
        }
        _currentLensFacing.value = next
        _zoomRatio.value = 1.0f
        return next
    }
}