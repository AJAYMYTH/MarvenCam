package com.marven.app.ui.camera

import android.view.ViewGroup
import androidx.camera.view.PreviewView
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.marven.app.camera.CameraController

@Composable
fun CameraPreview(
    cameraController: CameraController,
    currentZoom: Float,
    onFocusTap: (Offset, Float, Float) -> Unit,
    onFocusLock: (Offset, Float, Float) -> Unit = { _, _, _ -> },
    onZoomChange: (Float) -> Unit,
    onDoubleTap: () -> Unit = {},
    onVerticalSwipe: (up: Boolean) -> Unit = {},
    onHorizontalSwipe: (left: Boolean) -> Unit = {},
    modifier: Modifier = Modifier,
    onPreviewReady: ((PreviewView) -> Unit)? = null
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    var previewSize = remember { androidx.compose.ui.geometry.Size.Zero }
    var smoothedZoom by remember(currentZoom) { mutableStateOf(currentZoom) }

    val transformState = rememberTransformableState { zoomChange, _, _ ->
        val rawTarget = smoothedZoom * zoomChange
        // Low-pass filter (alpha = 0.35f) to eliminate pinch-zoom gesture micro-jitter
        smoothedZoom = smoothedZoom + 0.35f * (rawTarget - smoothedZoom)
        onZoomChange(smoothedZoom)
    }

    Box(
        modifier = modifier
            .onSizeChanged { previewSize = it.toSize() }
            .pointerInput(previewSize) {
                detectTapGestures(
                    onTap = { offset -> onFocusTap(offset, previewSize.width, previewSize.height) },
                    onDoubleTap = { onDoubleTap() },
                    onLongPress = { offset -> onFocusLock(offset, previewSize.width, previewSize.height) }
                )
            }
            .pointerInput(Unit) {
                var totalDragX = 0f
                var totalDragY = 0f
                detectDragGestures(
                    onDragStart = { _ ->
                        totalDragX = 0f
                        totalDragY = 0f
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        totalDragX += dragAmount.x
                        totalDragY += dragAmount.y
                    },
                    onDragEnd = {
                        val absX = kotlin.math.abs(totalDragX)
                        val absY = kotlin.math.abs(totalDragY)
                        if (absX > absY && absX > 60f) {
                            onHorizontalSwipe(totalDragX < 0f)
                        } else if (absY > absX && absY > 60f) {
                            onVerticalSwipe(totalDragY < 0f)
                        }
                        totalDragX = 0f
                        totalDragY = 0f
                    },
                    onDragCancel = {
                        totalDragX = 0f
                        totalDragY = 0f
                    }
                )
            }
            .transformable(state = transformState)
    ) {
        AndroidView(
            factory = { ctx ->
                PreviewView(ctx).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    scaleType = PreviewView.ScaleType.FILL_CENTER
                    implementationMode = PreviewView.ImplementationMode.PERFORMANCE
                    onPreviewReady?.invoke(this)
                    cameraController.attachPreviewSurface(surfaceProvider, lifecycleOwner)
                }
            },
            update = { previewView ->
                onPreviewReady?.invoke(previewView)
            },
            modifier = Modifier.fillMaxSize()
        )
    }
}
