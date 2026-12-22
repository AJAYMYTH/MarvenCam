package com.marven.app.ai.audio

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.core.content.ContextCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

enum class VoiceCommand { TAKE_PHOTO, START_RECORDING, STOP_RECORDING, SWITCH_CAMERA }

/** Android SpeechRecognizer-based local command listener; it intentionally never treats noise as a command. */
@Singleton
class SoundTriggerController @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val _isListening = MutableStateFlow(false)
    val isListening: StateFlow<Boolean> = _isListening.asStateFlow()
    private val mainHandler = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null

    var onVoiceCommand: ((VoiceCommand) -> Unit)? = null

    fun startListening(scope: CoroutineScope) {
        if (_isListening.value || !hasPermission() || !SpeechRecognizer.isRecognitionAvailable(context)) return
        mainHandler.post {
            if (_isListening.value) return@post
            recognizer = SpeechRecognizer.createSpeechRecognizer(context).also { speechRecognizer ->
                speechRecognizer.setRecognitionListener(listener)
            }
            _isListening.value = true
            startRecognition()
        }
    }

    fun stopListening() {
        _isListening.value = false
        mainHandler.post {
            recognizer?.cancel()
            recognizer?.destroy()
            recognizer = null
        }
    }

    private fun hasPermission() = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    private fun startRecognition() {
        if (!_isListening.value) return
        recognizer?.startListening(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
        })
    }

    private fun dispatchResults(results: Bundle?) {
        val phrases = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty().map { it.lowercase() }
        when {
            phrases.any { it.contains("take photo") || it.contains("take a photo") || it.contains("capture photo") } -> onVoiceCommand?.invoke(VoiceCommand.TAKE_PHOTO)
            phrases.any { it.contains("start recording") || it.contains("start video") } -> onVoiceCommand?.invoke(VoiceCommand.START_RECORDING)
            phrases.any { it.contains("stop recording") || it.contains("stop video") } -> onVoiceCommand?.invoke(VoiceCommand.STOP_RECORDING)
            phrases.any { it.contains("switch camera") || it.contains("flip camera") } -> onVoiceCommand?.invoke(VoiceCommand.SWITCH_CAMERA)
        }
    }

    private val listener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) = Unit
        override fun onBeginningOfSpeech() = Unit
        override fun onRmsChanged(rmsdB: Float) = Unit
        override fun onBufferReceived(buffer: ByteArray?) = Unit
        override fun onEndOfSpeech() = Unit
        override fun onError(error: Int) { if (_isListening.value) mainHandler.postDelayed(::startRecognition, 400) }
        override fun onResults(results: Bundle?) { dispatchResults(results); if (_isListening.value) mainHandler.postDelayed(::startRecognition, 300) }
        override fun onPartialResults(partialResults: Bundle?) = Unit
        override fun onEvent(eventType: Int, params: Bundle?) = Unit
    }
}
