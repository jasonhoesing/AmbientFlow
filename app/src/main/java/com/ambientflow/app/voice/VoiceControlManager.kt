package com.ambientflow.app.voice

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.Locale

data class VoiceUiState(
    val isListening: Boolean = false,
    val partialTranscript: String = "",
    val errorMessage: String? = null,
    val isAvailable: Boolean = true
)

/**
 * Direct on-device / system speech recognition controller for AmbientFlow.
 * Coordinates automatic audio ducking while the microphone listens so voice commands
 * are recognized accurately even while loud white noise or blizzard wind is active.
 */
class VoiceControlManager(
    private val context: Context,
    private val onDuckAudio: (Boolean) -> Unit,
    private val onCommandRecognized: (String) -> Unit
) {
    private val _voiceState = MutableStateFlow(VoiceUiState())
    val voiceState: StateFlow<VoiceUiState> = _voiceState.asStateFlow()

    private var recognizer: SpeechRecognizer? = null

    fun checkAvailability(): Boolean {
        val standard = SpeechRecognizer.isRecognitionAvailable(context)
        val onDevice = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            SpeechRecognizer.isOnDeviceRecognitionAvailable(context)
        } else {
            false
        }
        val available = standard || onDevice
        _voiceState.update { it.copy(isAvailable = available) }
        return available
    }

    fun startListening() {
        if (_voiceState.value.isListening) {
            stopListening()
            return
        }

        if (!checkAvailability()) {
            _voiceState.update {
                it.copy(
                    isListening = false,
                    errorMessage = "Speech recognition service not available on this device"
                )
            }
            return
        }

        destroyRecognizer()

        val sr = createBestRecognizer()
        if (sr == null) {
            _voiceState.update {
                it.copy(isListening = false, errorMessage = "Unable to initialize speech recognizer")
            }
            return
        }
        recognizer = sr

        sr.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                _voiceState.update {
                    it.copy(isListening = true, partialTranscript = "", errorMessage = null)
                }
            }

            override fun onBeginningOfSpeech() {}

            override fun onRmsChanged(rmsdB: Float) {}

            override fun onBufferReceived(buffer: ByteArray?) {}

            override fun onEndOfSpeech() {
                _voiceState.update { it.copy(isListening = false) }
                onDuckAudio(false)
            }

            override fun onError(error: Int) {
                onDuckAudio(false)
                val msg = when (error) {
                    SpeechRecognizer.ERROR_AUDIO -> "Microphone audio error"
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission required"
                    SpeechRecognizer.ERROR_NO_MATCH -> "No voice command heard — try again"
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Listening timed out"
                    SpeechRecognizer.ERROR_NETWORK,
                    SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Speech service network error"
                    SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Voice recognizer busy — retry"
                    else -> "Voice recognition interrupted"
                }
                _voiceState.update {
                    it.copy(isListening = false, partialTranscript = "", errorMessage = msg)
                }
            }

            override fun onResults(results: Bundle?) {
                onDuckAudio(false)
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val best = matches?.firstOrNull()?.trim().orEmpty()
                _voiceState.update {
                    it.copy(isListening = false, partialTranscript = best, errorMessage = null)
                }
                if (best.isNotEmpty()) {
                    onCommandRecognized(best)
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val partial = partialResults
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    .orEmpty()
                if (partial.isNotEmpty()) {
                    _voiceState.update { it.copy(partialTranscript = partial) }
                }
            }

            override fun onEvent(eventType: Int, params: Bundle?) {}
        })

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
            )
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault().toLanguageTag())
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
        }

        // Temporarily lower ambient noise while listening so speech recognition hears cleanly
        onDuckAudio(true)
        _voiceState.update { it.copy(isListening = true, partialTranscript = "", errorMessage = null) }
        try {
            sr.startListening(intent)
        } catch (_: Throwable) {
            onDuckAudio(false)
            destroyRecognizer()
            _voiceState.update {
                it.copy(
                    isListening = false,
                    partialTranscript = "",
                    errorMessage = "Speech recognition unavailable on this device"
                )
            }
        }
    }

    fun stopListening() {
        onDuckAudio(false)
        try {
            recognizer?.stopListening()
            recognizer?.cancel()
        } catch (_: Throwable) {
        }
        _voiceState.update { it.copy(isListening = false) }
    }

    fun clearError() {
        _voiceState.update { it.copy(errorMessage = null) }
    }

    fun release() {
        onDuckAudio(false)
        destroyRecognizer()
    }

    private fun createBestRecognizer(): SpeechRecognizer? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                SpeechRecognizer.isOnDeviceRecognitionAvailable(context)
            ) {
                SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
            } else {
                SpeechRecognizer.createSpeechRecognizer(context)
            }
        } catch (_: Throwable) {
            try {
                SpeechRecognizer.createSpeechRecognizer(context)
            } catch (_: Throwable) {
                null
            }
        }
    }

    private fun destroyRecognizer() {
        try {
            recognizer?.destroy()
        } catch (_: Throwable) {
        }
        recognizer = null
    }
}
