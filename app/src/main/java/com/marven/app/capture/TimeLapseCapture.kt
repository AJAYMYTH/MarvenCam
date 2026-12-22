package com.marven.app.capture

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.camera.core.ImageCapture
import com.marven.app.settings.AspectRatioOption
import com.marven.app.storage.StorageSettings
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

enum class TimeLapseInterval(val seconds: Float, val label: String, val speedMultiplier: Int) {
    HALF_SECOND(0.5f, "0.5s (Traffic)", 15),
    ONE_SECOND(1.0f, "1s (Sunsets)", 30),
    TWO_SECONDS(2.0f, "2s (Clouds)", 60),
    FIVE_SECONDS(5.0f, "5s (Shadows)", 150),
    TEN_SECONDS(10.0f, "10s (Flowers)", 300),
    THIRTY_SECONDS(30.0f, "30s (Constellations)", 900)
}

data class TimeLapseSessionState(
    val isRecording: Boolean = false,
    val selectedInterval: TimeLapseInterval = TimeLapseInterval.ONE_SECOND,
    val capturedFrames: Int = 0,
    val elapsedRecordingSeconds: Long = 0L,
    val resultantVideoSeconds: Long = 0L // at 30 fps
)

@Singleton
class TimeLapseCapture @Inject constructor(
    @ApplicationContext private val context: Context,
    private val photoCapture: PhotoCapture
) {
    private val TAG = "TimeLapseCapture"

    private val _sessionState = MutableStateFlow(TimeLapseSessionState())
    val sessionState: StateFlow<TimeLapseSessionState> = _sessionState.asStateFlow()

    private var recordingJob: Job? = null
    private var timerJob: Job? = null

    fun setInterval(interval: TimeLapseInterval) {
        if (_sessionState.value.isRecording) return
        _sessionState.value = _sessionState.value.copy(selectedInterval = interval)
    }

    fun startRecording(
        imageCapture: ImageCapture,
        storageSettings: StorageSettings,
        aspectRatio: AspectRatioOption,
        scope: CoroutineScope,
        onFrameCaptured: ((Uri) -> Unit)? = null
    ) {
        if (_sessionState.value.isRecording) return

        val interval = _sessionState.value.selectedInterval
        _sessionState.value = _sessionState.value.copy(
            isRecording = true,
            capturedFrames = 0,
            elapsedRecordingSeconds = 0L,
            resultantVideoSeconds = 0L
        )

        val startTime = System.currentTimeMillis()

        // Wall clock timer job
        timerJob = scope.launch(Dispatchers.Default) {
            while (isActive && _sessionState.value.isRecording) {
                val elapsed = (System.currentTimeMillis() - startTime) / 1000L
                val frames = _sessionState.value.capturedFrames
                _sessionState.value = _sessionState.value.copy(
                    elapsedRecordingSeconds = elapsed,
                    resultantVideoSeconds = frames / 30L
                )
                delay(500)
            }
        }

        // Interval capture job
        recordingJob = scope.launch(Dispatchers.IO) {
            val intervalMs = (interval.seconds * 1000).toLong()

            while (isActive && _sessionState.value.isRecording) {
                try {
                    val savedUri = photoCapture.takePhoto(imageCapture, storageSettings, aspectRatio)
                    val newCount = _sessionState.value.capturedFrames + 1
                    _sessionState.value = _sessionState.value.copy(
                        capturedFrames = newCount,
                        resultantVideoSeconds = newCount / 30L
                    )
                    onFrameCaptured?.invoke(savedUri)
                } catch (e: Exception) {
                    Log.e(TAG, "Error during time lapse capture frame", e)
                }
                delay(intervalMs)
            }
        }
    }

    fun stopRecording() {
        recordingJob?.cancel()
        timerJob?.cancel()
        recordingJob = null
        timerJob = null

        _sessionState.value = _sessionState.value.copy(isRecording = false)
        Log.d(TAG, "Time lapse session stopped. Total frames: ${_sessionState.value.capturedFrames}")
    }
}
