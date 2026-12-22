package com.marven.app.camera.perf

import android.util.Log
import android.util.Size
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

data class AnalysisResolution(val width: Int, val height: Int) {
    fun toSize(): Size = Size(width, height)
    override fun toString(): String = "${width}x${height}"
}

@Singleton
class PerfGovernor(
    val initialTier: DeviceProfile.DeviceTier
) {
    companion object {
        private const val TAG = "PerfGovernor"

        const val DEGRADE_THRESHOLD_MS = 24.0f
        const val RECOVER_THRESHOLD_MS = 12.0f
        const val EMA_ALPHA = 0.15f

        val RESOLUTION_STEPS = listOf(
            AnalysisResolution(160, 120),
            AnalysisResolution(240, 180),
            AnalysisResolution(320, 240),
            AnalysisResolution(480, 360),
            AnalysisResolution(640, 480)
        )
    }

    @Inject
    constructor(deviceProfile: DeviceProfile) : this(deviceProfile.profile.tier)

    data class GovernorState(
        val analysisSkip: Int,                       // Process 1 out of every N frames (1 = every frame)
        val analysisResolution: AnalysisResolution,  // Target resolution for analysis stream
        val smoothingTaps: Int,                      // Taps for bilateral/edge-preserving filter (odd: 1, 3, 5, 7)
        val emaFrameTimeMs: Float,
        val tier: DeviceProfile.DeviceTier
    ) {
        val analysisSize: Size get() = analysisResolution.toSize()
    }

    private val baseTargetSkip: Int
    private val baseTargetResolutionIndex: Int
    private val baseTargetSmoothingTaps: Int

    init {
        when (initialTier) {
            DeviceProfile.DeviceTier.LOW -> {
                baseTargetSkip = 3
                baseTargetResolutionIndex = 2 // 320x240
                baseTargetSmoothingTaps = 3
            }
            DeviceProfile.DeviceTier.MID -> {
                baseTargetSkip = 2
                baseTargetResolutionIndex = 3 // 480x360
                baseTargetSmoothingTaps = 5
            }
            DeviceProfile.DeviceTier.HIGH -> {
                baseTargetSkip = 1
                baseTargetResolutionIndex = 4 // 640x480
                baseTargetSmoothingTaps = 7
            }
        }
    }

    private var currentResolutionIndex: Int = baseTargetResolutionIndex
    private var emaFrameTimeMs: Float = 16.0f

    private val _state = MutableStateFlow(
        GovernorState(
            analysisSkip = baseTargetSkip,
            analysisResolution = RESOLUTION_STEPS[baseTargetResolutionIndex],
            smoothingTaps = baseTargetSmoothingTaps,
            emaFrameTimeMs = emaFrameTimeMs,
            tier = initialTier
        )
    )
    val state: StateFlow<GovernorState> = _state.asStateFlow()

    val analysisSkip: Int get() = _state.value.analysisSkip
    val analysisResolution: AnalysisResolution get() = _state.value.analysisResolution
    val analysisSize: Size get() = _state.value.analysisResolution.toSize()
    val smoothingTaps: Int get() = _state.value.smoothingTaps
    val currentEmaMs: Float get() = emaFrameTimeMs

    /**
     * Reports an analysis frame processing duration in milliseconds.
     * Computes an Exponential Moving Average (EMA).
     * If EMA > 24ms, degrades live preview analysis load.
     * If EMA < 12ms, recovers toward tier optimal baseline.
     */
    fun reportFrameTime(frameTimeMs: Float) {
        if (frameTimeMs <= 0f) return

        emaFrameTimeMs = (EMA_ALPHA * frameTimeMs) + ((1f - EMA_ALPHA) * emaFrameTimeMs)

        val current = _state.value

        if (emaFrameTimeMs > DEGRADE_THRESHOLD_MS) {
            // Degrade: increase skip (up to 5), decrease resolution, decrease taps
            val nextSkip = (current.analysisSkip + 1).coerceAtMost(5)
            if (currentResolutionIndex > 0) {
                currentResolutionIndex--
            }
            val nextTaps = (current.smoothingTaps - 2).coerceAtLeast(1)

            val updated = current.copy(
                analysisSkip = nextSkip,
                analysisResolution = RESOLUTION_STEPS[currentResolutionIndex],
                smoothingTaps = nextTaps,
                emaFrameTimeMs = emaFrameTimeMs
            )
            _state.value = updated
            Log.d(TAG, "Degraded: EMA=${emaFrameTimeMs}ms -> skip=$nextSkip, res=${RESOLUTION_STEPS[currentResolutionIndex]}, taps=$nextTaps")
        } else if (emaFrameTimeMs < RECOVER_THRESHOLD_MS) {
            // Recover: decrease skip (down to base target), increase resolution, increase taps
            val nextSkip = (current.analysisSkip - 1).coerceAtLeast(baseTargetSkip)
            if (currentResolutionIndex < baseTargetResolutionIndex) {
                currentResolutionIndex++
            }
            val nextTaps = (current.smoothingTaps + 2).coerceAtMost(baseTargetSmoothingTaps)

            val updated = current.copy(
                analysisSkip = nextSkip,
                analysisResolution = RESOLUTION_STEPS[currentResolutionIndex],
                smoothingTaps = nextTaps,
                emaFrameTimeMs = emaFrameTimeMs
            )
            _state.value = updated
            Log.d(TAG, "Recovered: EMA=${emaFrameTimeMs}ms -> skip=$nextSkip, res=${RESOLUTION_STEPS[currentResolutionIndex]}, taps=$nextTaps")
        } else {
            _state.value = current.copy(emaFrameTimeMs = emaFrameTimeMs)
        }
    }

    /**
     * Resets state back to starting guess.
     */
    fun reset() {
        currentResolutionIndex = baseTargetResolutionIndex
        emaFrameTimeMs = 16.0f
        _state.value = GovernorState(
            analysisSkip = baseTargetSkip,
            analysisResolution = RESOLUTION_STEPS[baseTargetResolutionIndex],
            smoothingTaps = baseTargetSmoothingTaps,
            emaFrameTimeMs = emaFrameTimeMs,
            tier = initialTier
        )
    }
}
