package com.marven.app.ui.camera

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.marven.app.camera.FocusState
import com.marven.app.motion.LocalMotionPreference
import com.marven.app.motion.MotionPreference
import com.marven.app.ui.theme.FocusRingColor
import com.marven.app.ui.theme.ProAccentAmber

@Composable
fun FocusIndicator(
    focusState: FocusState,
    position: Offset?,
    exposureIndex: Int = 0,
    exposureRange: IntRange = -4..4,
    onExposureChange: (Int) -> Unit = {},
    modifier: Modifier = Modifier
) {
    if (position == null || focusState == FocusState.Idle) return

    val motion = LocalMotionPreference.current
    val scale = remember { Animatable(1.3f) }

    LaunchedEffect(position) {
        if (motion != MotionPreference.OFF) {
            scale.snapTo(1.3f)
            scale.animateTo(1.0f, tween(if (motion == MotionPreference.FULL) 200 else 80))
        } else {
            scale.snapTo(1.0f)
        }
    }

    val color = when (focusState) {
        FocusState.Success -> FocusRingColor
        FocusState.Failed -> Color.Red
        else -> Color.White
    }

    val ringSize = 72.dp

    Box(modifier = modifier.fillMaxSize()) {
        // 1. Focus Ring
        Canvas(
            modifier = Modifier
                .offset {
                    IntOffset(
                        (position.x - 36.dp.toPx()).toInt(),
                        (position.y - 36.dp.toPx()).toInt()
                    )
                }
                .size(ringSize)
        ) {
            drawCircle(
                color = color,
                radius = (size.minDimension / 2f) * scale.value,
                style = Stroke(width = 2.dp.toPx())
            )
        }

        // 2. Interactive EV Compensation Slider Beside Focus Ring
        val sliderHeight = 100.dp
        val rangeSpan = (exposureRange.last - exposureRange.first).coerceAtLeast(1)
        val normalized = (exposureIndex - exposureRange.first).toFloat() / rangeSpan.toFloat()
        val thumbYOffset = (1f - normalized).coerceIn(0f, 1f)

        Box(
            modifier = Modifier
                .offset {
                    IntOffset(
                        (position.x + 44.dp.toPx()).toInt(),
                        (position.y - 50.dp.toPx()).toInt()
                    )
                }
                .width(36.dp)
                .height(sliderHeight)
                .pointerInput(exposureIndex, exposureRange) {
                    var accumulated = 0f
                    detectVerticalDragGestures(
                        onVerticalDrag = { _, dragAmount ->
                            accumulated -= dragAmount
                            val stepPx = 18f
                            if (kotlin.math.abs(accumulated) >= stepPx) {
                                val steps = (accumulated / stepPx).toInt()
                                val newIndex = (exposureIndex + steps).coerceIn(exposureRange)
                                if (newIndex != exposureIndex) {
                                    onExposureChange(newIndex)
                                    accumulated -= steps * stepPx
                                }
                            }
                        }
                    )
                }
        ) {
            // Track line
            Canvas(modifier = Modifier.fillMaxSize()) {
                val midX = size.width / 2f
                drawLine(
                    color = Color.White.copy(alpha = 0.4f),
                    start = Offset(midX, 8.dp.toPx()),
                    end = Offset(midX, size.height - 8.dp.toPx()),
                    strokeWidth = 2.dp.toPx()
                )
            }

            // Sun thumb indicator
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset {
                        IntOffset(
                            0,
                            (thumbYOffset * (sliderHeight.toPx() - 20.dp.toPx())).toInt()
                        )
                    }
                    .size(20.dp),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.WbSunny,
                    contentDescription = "Exposure Compensation",
                    tint = ProAccentAmber,
                    modifier = Modifier.size(18.dp)
                )
            }

            // EV Text readout
            if (exposureIndex != 0) {
                val evText = if (exposureIndex > 0) "+$exposureIndex" else "$exposureIndex"
                Text(
                    text = "${evText} EV",
                    color = ProAccentAmber,
                    fontSize = 10.sp,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .offset(y = 14.dp)
                )
            }
        }
    }
}