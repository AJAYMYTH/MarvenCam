package com.marven.app.motion

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.Crossfade
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp

@Composable
fun MarvenAnimatedVisibility(
    visible: Boolean,
    modifier: Modifier = Modifier,
    label: String = "MarvenAnimatedVisibility",
    content: @Composable AnimatedVisibilityScope.() -> Unit
) {
    val motion = LocalMotionPreference.current
    val enterTransition = when (motion) {
        MotionPreference.FULL -> fadeIn(tween(250)) + scaleIn(tween(250), initialScale = 0.92f)
        MotionPreference.REDUCED -> fadeIn(tween(80))
        MotionPreference.OFF -> EnterTransition.None
    }
    val exitTransition = when (motion) {
        MotionPreference.FULL -> fadeOut(tween(200)) + scaleOut(tween(200), targetScale = 0.92f)
        MotionPreference.REDUCED -> fadeOut(tween(80))
        MotionPreference.OFF -> ExitTransition.None
    }

    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = enterTransition,
        exit = exitTransition,
        label = label,
        content = content
    )
}

/**
 * TRD 6.3 alias — can be used interchangeably with [MarvenAnimatedVisibility].
 */
@Composable
fun mythAnimatedVisibility(
    visible: Boolean,
    modifier: Modifier = Modifier,
    label: String = "mythAnimatedVisibility",
    content: @Composable AnimatedVisibilityScope.() -> Unit
) = MarvenAnimatedVisibility(visible, modifier, label, content)

fun <T> motionAwareTween(
    motion: MotionPreference,
    fullDurationMs: Int,
    easing: Easing = FastOutSlowInEasing
): AnimationSpec<T> = when (motion) {
    MotionPreference.FULL -> tween(fullDurationMs, easing = easing)
    MotionPreference.REDUCED -> tween(
        (fullDurationMs * 0.35f).toInt().coerceAtLeast(40),
        easing = LinearEasing
    )
    MotionPreference.OFF -> snap()
}

/**
 * Returns a motion-preference-aware spring spec.
 * At FULL, uses the provided spring parameters.
 * At REDUCED, uses a stiffer/faster spring.
 * At OFF, returns snap() for instant transitions.
 */
fun <T> motionAwareSpring(
    motion: MotionPreference,
    dampingRatio: Float = Spring.DampingRatioMediumBouncy,
    stiffness: Float = Spring.StiffnessMedium
): FiniteAnimationSpec<T> = when (motion) {
    MotionPreference.FULL -> spring(
        dampingRatio = dampingRatio,
        stiffness = stiffness
    )
    MotionPreference.REDUCED -> spring(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessHigh
    )
    MotionPreference.OFF -> snap()
}

@Composable
fun <T> MarvenCrossfade(
    targetState: T,
    modifier: Modifier = Modifier,
    label: String = "MarvenCrossfade",
    content: @Composable (T) -> Unit
) {
    val motion = LocalMotionPreference.current
    val duration = when (motion) {
        MotionPreference.FULL -> 250
        MotionPreference.REDUCED -> 80
        MotionPreference.OFF -> 0
    }

    Crossfade(
        targetState = targetState,
        modifier = modifier,
        animationSpec = if (duration > 0) tween(duration) else snap(),
        label = label,
        content = content
    )
}