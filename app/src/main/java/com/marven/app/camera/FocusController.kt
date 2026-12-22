package com.marven.app.camera

import androidx.camera.core.CameraControl
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.MeteringPointFactory
import androidx.camera.core.SurfaceOrientedMeteringPointFactory
import androidx.compose.ui.geometry.Offset
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

sealed class FocusState {
    data object Idle : FocusState()
    data object Focusing : FocusState()
    data object Success : FocusState()
    data object Failed : FocusState()
    data object Locked : FocusState()
}

@Singleton
class FocusController @Inject constructor() {
    private val _focusState = MutableStateFlow<FocusState>(FocusState.Idle)
    val focusState: StateFlow<FocusState> = _focusState.asStateFlow()

    private val _focusPosition = MutableStateFlow<Offset?>(null)
    val focusPosition: StateFlow<Offset?> = _focusPosition.asStateFlow()

    private var resetJob: Job? = null

    fun triggerFocus(
        cameraControl: CameraControl?,
        point: Offset,
        viewWidth: Float,
        viewHeight: Float,
        scope: CoroutineScope
    ) {
        if (cameraControl == null || viewWidth <= 0f || viewHeight <= 0f) return

        _focusPosition.value = point
        _focusState.value = FocusState.Focusing

        val factory: MeteringPointFactory = SurfaceOrientedMeteringPointFactory(viewWidth, viewHeight)
        val meteringPoint = factory.createPoint(point.x, point.y)
        val action = FocusMeteringAction.Builder(meteringPoint, FocusMeteringAction.FLAG_AF or FocusMeteringAction.FLAG_AE)
            .setAutoCancelDuration(3, TimeUnit.SECONDS)
            .build()

        val future = cameraControl.startFocusAndMetering(action)
        future.addListener({
            try {
                val result = future.get()
                _focusState.value = if (result.isFocusSuccessful) FocusState.Success else FocusState.Failed
            } catch (e: Exception) {
                _focusState.value = FocusState.Failed
            }
        }, { it.run() })

        resetJob?.cancel()
        resetJob = scope.launch {
            delay(2500)
            _focusPosition.value = null
            _focusState.value = FocusState.Idle
        }
    }

    /** Long-press AF/AE lock. It remains active until the next tap-to-focus. */
    fun lockFocus(
        cameraControl: CameraControl?,
        point: Offset,
        viewWidth: Float,
        viewHeight: Float
    ) {
        if (cameraControl == null || viewWidth <= 0f || viewHeight <= 0f) return
        resetJob?.cancel()
        _focusPosition.value = point
        _focusState.value = FocusState.Focusing
        val factory: MeteringPointFactory = SurfaceOrientedMeteringPointFactory(viewWidth, viewHeight)
        val action = FocusMeteringAction.Builder(
            factory.createPoint(point.x, point.y),
            FocusMeteringAction.FLAG_AF or FocusMeteringAction.FLAG_AE
        ).disableAutoCancel().build()
        val future = cameraControl.startFocusAndMetering(action)
        future.addListener({
            _focusState.value = runCatching { if (future.get().isFocusSuccessful) FocusState.Locked else FocusState.Failed }
                .getOrDefault(FocusState.Failed)
        }, { it.run() })
    }

    /**
     * Face-metered AE/AWB: focuses and meters exposure and white balance on the detected face
     * without overriding user tap-focus.
     */
    fun triggerFaceMetering(
        cameraControl: CameraControl?,
        faceBounds: com.marven.app.camera.skin.NormalizedRect,
        viewWidth: Float,
        viewHeight: Float
    ) {
        if (cameraControl == null || viewWidth <= 0f || viewHeight <= 0f) return
        // Do not override an active manual or locked user focus point
        if (_focusState.value == FocusState.Locked || _focusState.value == FocusState.Focusing) return

        val centerX = (faceBounds.left + faceBounds.right) / 2.0f * viewWidth
        val centerY = (faceBounds.top + faceBounds.bottom) / 2.0f * viewHeight

        val factory: MeteringPointFactory = SurfaceOrientedMeteringPointFactory(viewWidth, viewHeight)
        val meteringPoint = factory.createPoint(centerX, centerY)
        val action = FocusMeteringAction.Builder(
            meteringPoint,
            FocusMeteringAction.FLAG_AE or FocusMeteringAction.FLAG_AWB or FocusMeteringAction.FLAG_AF
        )
            .setAutoCancelDuration(4, TimeUnit.SECONDS)
            .build()

        cameraControl.startFocusAndMetering(action)
    }
}
