package com.marven.app.capture

import android.annotation.SuppressLint
import android.content.Context
import androidx.camera.video.Recording
import androidx.camera.video.VideoRecordEvent
import androidx.core.content.ContextCompat
import com.marven.app.camera.CameraController
import com.marven.app.storage.MediaManager
import com.marven.app.storage.StorageMode
import com.marven.app.storage.StorageSettings
import com.marven.app.storage.db.MediaDao
import com.marven.app.storage.db.MediaEntity
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class VideoCapture @Inject constructor(
    @ApplicationContext private val context: Context,
    private val mediaManager: MediaManager,
    private val mediaDao: MediaDao
) {
    private var activeRecording: Recording? = null

    private val _isRecording = MutableStateFlow(false)
    val isRecording: StateFlow<Boolean> = _isRecording.asStateFlow()

    private val _isPaused = MutableStateFlow(false)
    val isPaused: StateFlow<Boolean> = _isPaused.asStateFlow()

    private val _recordingDurationSeconds = MutableStateFlow(0L)
    val recordingDurationSeconds: StateFlow<Long> = _recordingDurationSeconds.asStateFlow()

    @SuppressLint("MissingPermission")
    fun startRecording(
        cameraController: CameraController,
        storageSettings: StorageSettings,
        hasAudioPermission: Boolean,
        onFinalized: (Boolean) -> Unit
    ) {
        val videoCapture = cameraController.videoCapture ?: return
        val outputOptions = mediaManager.createVideoOutputOptions(storageSettings)

        // Fluent immutable pattern per CameraX skill: reassignment required!
        var pending = videoCapture.output
            .prepareRecording(context, outputOptions)

        if (hasAudioPermission) {
            pending = pending.withAudioEnabled()
        }

        activeRecording = pending.start(ContextCompat.getMainExecutor(context)) { event ->
            when (event) {
                is VideoRecordEvent.Start -> {
                    _isRecording.value = true
                    _isPaused.value = false
                    _recordingDurationSeconds.value = 0L
                }
                is VideoRecordEvent.Pause -> {
                    _isPaused.value = true
                }
                is VideoRecordEvent.Resume -> {
                    _isPaused.value = false
                }
                is VideoRecordEvent.Status -> {
                    _recordingDurationSeconds.value = event.recordingStats.recordedDurationNanos / 1_000_000_000L
                }
                is VideoRecordEvent.Finalize -> {
                    _isRecording.value = false
                    _isPaused.value = false
                    _recordingDurationSeconds.value = 0L
                    activeRecording = null

                    if (!event.hasError()) {
                        val uri = event.outputResults.outputUri
                        if (storageSettings.mode == StorageMode.SEPARATE_GALLERY) {
                            val path = uri.path ?: ""
                            val file = File(path)
                            val entity = MediaEntity(
                                filePath = path,
                                mediaType = "VIDEO",
                                dateTaken = System.currentTimeMillis(),
                                fileSize = file.length(),
                                width = 0,
                                height = 0,
                                durationMs = event.recordingStats.recordedDurationNanos / 1_000_000L
                            )
                            CoroutineScope(Dispatchers.IO).launch {
                                mediaDao.insert(entity)
                            }
                        }
                        onFinalized(true)
                    } else {
                        onFinalized(false)
                    }
                }
            }
        }
    }

    fun pauseRecording() {
        activeRecording?.pause()
        _isPaused.value = true
    }

    fun resumeRecording() {
        activeRecording?.resume()
        _isPaused.value = false
    }

    fun stopRecording() {
        activeRecording?.stop()
        activeRecording = null
        _isRecording.value = false
        _isPaused.value = false
    }
}