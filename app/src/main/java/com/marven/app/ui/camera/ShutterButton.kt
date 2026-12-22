package com.marven.app.ui.camera

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.marven.app.camera.CameraMode
import com.marven.app.motion.LocalMotionPreference
import com.marven.app.motion.motionAwareSpring
import com.marven.app.ui.theme.RecordingRed

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.material3.Text
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ShutterButton(
    currentMode: CameraMode,
    isRecording: Boolean,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    burstCount: Int = 0,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val motion = LocalMotionPreference.current

    val isVideoMode = currentMode is CameraMode.Video ||
            currentMode is CameraMode.SlowMotion ||
            currentMode is CameraMode.TimeLapse

    val outerSize = 82.dp
    val innerSize = 68.dp

    val cornerRadius by animateDpAsState(
        targetValue = if (isVideoMode && isRecording) 10.dp else 34.dp,
        animationSpec = motionAwareSpring(
            motion = motion,
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "shutterCorner"
    )

    val innerScale by animateFloatAsState(
        targetValue = if (isPressed) 0.88f else if (isVideoMode && isRecording) 0.72f else 1.0f,
        animationSpec = motionAwareSpring(
            motion = motion,
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "shutterInnerScale"
    )

    val outerScale by animateFloatAsState(
        targetValue = if (isPressed) 0.94f else 1.0f,
        animationSpec = motionAwareSpring(
            motion = motion,
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "shutterOuterScale"
    )

    val innerColor = if (isVideoMode) RecordingRed else Color.White

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(outerSize)
            .scale(outerScale)
            .border(BorderStroke(4.dp, Color.White), CircleShape)
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
                onLongClick = onLongClick
            )
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(innerSize)
                .scale(innerScale)
                .clip(RoundedCornerShape(cornerRadius))
                .background(innerColor)
        ) {
            if (burstCount > 0) {
                Text(
                    text = "$burstCount",
                    color = Color.Black,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}