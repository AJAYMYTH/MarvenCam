package com.marven.app.ui.camera.ai

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Landscape
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.marven.app.ai.composition.HorizonState
import com.marven.app.ai.scene.DetectedScene
import com.marven.app.camera.CameraMode
import com.marven.app.motion.LocalMotionPreference
import com.marven.app.motion.MarvenAnimatedVisibility
import com.marven.app.motion.motionAwareTween
import com.marven.app.ui.theme.ProAccentAmber
import java.util.Locale
import kotlin.math.abs

@Composable
fun SceneRecommendationBanner(
    detectedScene: DetectedScene,
    currentMode: CameraMode,
    enabled: Boolean,
    onSwitchMode: (CameraMode) -> Unit,
    modifier: Modifier = Modifier
) {
    var dismissedScene by remember { mutableStateOf<DetectedScene?>(null) }

    // Reset dismissed state if scene transitions to a new non-none scene
    if (detectedScene != dismissedScene && detectedScene != DetectedScene.NONE) {
        dismissedScene = null
    }

    val isVisible = enabled &&
            detectedScene != DetectedScene.NONE &&
            detectedScene != dismissedScene

    MarvenAnimatedVisibility(
        visible = isVisible,
        modifier = modifier
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.92f),
            shadowElevation = 6.dp,
            modifier = Modifier.padding(horizontal = 16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
            ) {
                val icon = getSceneIcon(detectedScene)
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(32.dp)
                        .background(
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                            CircleShape
                        )
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = detectedScene.label,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(18.dp)
                    )
                }

                Spacer(Modifier.width(10.dp))

                Column(modifier = Modifier.weight(1f, fill = false)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = detectedScene.label,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    if (detectedScene.hintText.isNotEmpty()) {
                        Text(
                            text = detectedScene.hintText,
                            style = MaterialTheme.typography.bodySmall,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                val recommendedMode = detectedScene.recommendedMode
                if (recommendedMode != null && recommendedMode != currentMode) {
                    Spacer(Modifier.width(10.dp))
                    Button(
                        onClick = { onSwitchMode(recommendedMode) },
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(
                            horizontal = 12.dp,
                            vertical = 4.dp
                        ),
                        modifier = Modifier.height(32.dp)
                    ) {
                        Text(
                            text = "Switch",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                Spacer(Modifier.width(4.dp))

                IconButton(
                    onClick = { dismissedScene = detectedScene },
                    modifier = Modifier.size(24.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Dismiss",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

private fun getSceneIcon(scene: DetectedScene): ImageVector {
    return when (scene) {
        DetectedScene.LOW_LIGHT -> Icons.Default.NightsStay
        DetectedScene.PORTRAIT -> Icons.Default.Face
        DetectedScene.DOCUMENT -> Icons.Default.Description
        DetectedScene.SUNSET -> Icons.Default.WbSunny
        DetectedScene.FOOD -> Icons.Default.Restaurant
        DetectedScene.LANDSCAPE -> Icons.Default.Landscape
        DetectedScene.NONE -> Icons.Default.AutoAwesome
    }
}

@Composable
fun InteractiveHorizonLevel(
    horizonState: HorizonState,
    enabled: Boolean,
    modifier: Modifier = Modifier
) {
    if (!enabled || !horizonState.isSensorAvailable) return

    val motion = LocalMotionPreference.current

    val animatedRoll by animateFloatAsState(
        targetValue = -horizonState.rollDegrees,
        animationSpec = motionAwareTween(motion, fullDurationMs = 100),
        label = "horizonRoll"
    )

    val isLevel = horizonState.isLevel
    val activeColor = if (isLevel) Color(0xFF4CAF50) else ProAccentAmber

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxWidth()
            .height(100.dp)
    ) {
        // Rotating Horizon Wings
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(60.dp)
                .rotate(animatedRoll)
        ) {
            val centerY = size.height / 2f
            val centerX = size.width / 2f
            val wingLength = 100.dp.toPx()
            val centerGap = 20.dp.toPx()
            val strokeWidth = if (isLevel) 3.dp.toPx() else 1.8.dp.toPx()

            // Left wing
            drawLine(
                color = activeColor,
                start = Offset(centerX - centerGap - wingLength, centerY),
                end = Offset(centerX - centerGap, centerY),
                strokeWidth = strokeWidth,
                cap = StrokeCap.Round
            )

            // Right wing
            drawLine(
                color = activeColor,
                start = Offset(centerX + centerGap, centerY),
                end = Offset(centerX + centerGap + wingLength, centerY),
                strokeWidth = strokeWidth,
                cap = StrokeCap.Round
            )

            if (isLevel) {
                // Vertical alignment notches when level
                val notchHeight = 6.dp.toPx()
                drawLine(
                    color = activeColor,
                    start = Offset(centerX - centerGap - wingLength, centerY - notchHeight),
                    end = Offset(centerX - centerGap - wingLength, centerY + notchHeight),
                    strokeWidth = strokeWidth,
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = activeColor,
                    start = Offset(centerX + centerGap + wingLength, centerY - notchHeight),
                    end = Offset(centerX + centerGap + wingLength, centerY + notchHeight),
                    strokeWidth = strokeWidth,
                    cap = StrokeCap.Round
                )
            }
        }

        // Fixed Center Reticle
        Canvas(modifier = Modifier.size(24.dp)) {
            val center = Offset(size.width / 2f, size.height / 2f)
            if (isLevel) {
                drawCircle(
                    color = activeColor,
                    radius = 4.dp.toPx(),
                    center = center
                )
            } else {
                drawCircle(
                    color = activeColor.copy(alpha = 0.7f),
                    radius = 3.dp.toPx(),
                    center = center
                )
            }
        }

        // Degrees Readout Badge when tilted
        if (!isLevel && abs(horizonState.rollDegrees) > 0.5f) {
            val sign = if (horizonState.rollDegrees > 0) "+" else ""
            val formattedDegrees = "$sign${String.format(Locale.US, "%.1f", horizonState.rollDegrees)}°"
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color.Black.copy(alpha = 0.55f),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 6.dp)
            ) {
                Text(
                    text = formattedDegrees,
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 10.sp,
                    color = ProAccentAmber,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                )
            }
        }
    }
}
