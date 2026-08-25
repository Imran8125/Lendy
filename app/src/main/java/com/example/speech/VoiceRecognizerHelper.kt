package com.example.speech

import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

/**
 * UI states during capture per DESIGN.md §5.1 & IMPLEMENTATION.md §3.2
 * IDLE -> LISTENING -> PROCESSING -> RESULT_READY -> ERROR
 */
sealed interface VoiceCaptureState {
    data object Idle : VoiceCaptureState
    data object Listening : VoiceCaptureState
    data class Processing(val statusText: String = "Understanding...") : VoiceCaptureState
    data class ResultReady(val transcript: String) : VoiceCaptureState
    data class Error(val message: String, val isRateLimit: Boolean = false) : VoiceCaptureState
}

// Retain VoiceState for existing UI compatibility
sealed interface VoiceState {
    data object Idle : VoiceState
    data object Listening : VoiceState
    data class Transcribing(val partialText: String) : VoiceState
    data class Success(val transcript: String) : VoiceState
    data class Error(val message: String) : VoiceState
}

class VoiceRecognizerHelper(private val context: Context) {

    private val mainHandler = Handler(Looper.getMainLooper())
    private var speechRecognizer: SpeechRecognizer? = null
    
    private val _voiceCaptureState = MutableStateFlow<VoiceCaptureState>(VoiceCaptureState.Idle)
    val voiceCaptureState: StateFlow<VoiceCaptureState> = _voiceCaptureState.asStateFlow()

    private val _voiceState = MutableStateFlow<VoiceState>(VoiceState.Idle)
    val voiceState: StateFlow<VoiceState> = _voiceState.asStateFlow()

    private val _soundLevel = MutableStateFlow(0f) // 0.0 to 1.0 for wave animation
    val soundLevel: StateFlow<Float> = _soundLevel.asStateFlow()

    fun isNetworkAvailable(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    fun isAvailable(): Boolean {
        return SpeechRecognizer.isRecognitionAvailable(context)
    }

    fun startListening() {
        mainHandler.post {
            stopListeningInternal()
            _voiceCaptureState.value = VoiceCaptureState.Listening
            _voiceState.value = VoiceState.Listening

            if (!isAvailable()) {
                _voiceCaptureState.value = VoiceCaptureState.Error("Speech recognition is not available on this device. You can use sample voice commands below.")
                _voiceState.value = VoiceState.Error("Speech recognition is not available on this device. You can use sample voice commands below.")
                return@post
            }

            try {
                speechRecognizer = SpeechRecognizer.createSpeechRecognizer(context).apply {
                    setRecognitionListener(object : RecognitionListener {
                        override fun onReadyForSpeech(params: Bundle?) {
                            _voiceCaptureState.value = VoiceCaptureState.Listening
                            _voiceState.value = VoiceState.Listening
                        }

                        override fun onBeginningOfSpeech() {
                            _voiceCaptureState.value = VoiceCaptureState.Listening
                            _voiceState.value = VoiceState.Listening
                        }

                        override fun onRmsChanged(rmsdB: Float) {
                            val normalized = ((rmsdB + 2f) / 12f).coerceIn(0.1f, 1.0f)
                            _soundLevel.value = normalized
                        }

                        override fun onBufferReceived(buffer: ByteArray?) {}

                        override fun onEndOfSpeech() {
                            _soundLevel.value = 0f
                            _voiceCaptureState.value = VoiceCaptureState.Processing("Understanding...")
                        }

                        override fun onError(error: Int) {
                            _soundLevel.value = 0f
                            val errorMessage = when (error) {
                                SpeechRecognizer.ERROR_AUDIO -> "Audio recording error. Please check your mic."
                                SpeechRecognizer.ERROR_CLIENT -> "Speech recognition client error. Tap mic to retry."
                                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission required."
                                SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Network issue. Check your connection."
                                SpeechRecognizer.ERROR_NO_MATCH -> "Didn't catch that — tap to try again."
                                SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Voice recognizer is busy."
                                SpeechRecognizer.ERROR_SERVER -> "Server error occurred."
                                SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Didn't hear anything, try again."
                                else -> "Voice recognition stopped. Tap to try again."
                            }
                            _voiceCaptureState.value = VoiceCaptureState.Error(errorMessage)
                            _voiceState.value = VoiceState.Error(errorMessage)
                        }

                        override fun onResults(results: Bundle?) {
                            _soundLevel.value = 0f
                            val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            val bestMatch = matches?.firstOrNull() ?: ""
                            if (bestMatch.isNotBlank()) {
                                _voiceCaptureState.value = VoiceCaptureState.ResultReady(bestMatch)
                                _voiceState.value = VoiceState.Success(bestMatch)
                            } else {
                                _voiceCaptureState.value = VoiceCaptureState.Error("Didn't hear anything, try again.")
                                _voiceState.value = VoiceState.Error("Didn't hear anything, try again.")
                            }
                        }

                        override fun onPartialResults(partialResults: Bundle?) {
                            val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            val text = matches?.firstOrNull() ?: ""
                            if (text.isNotBlank()) {
                                _voiceState.value = VoiceState.Transcribing(text)
                            }
                        }

                        override fun onEvent(eventType: Int, params: Bundle?) {}
                    })
                }

                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
                    putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                    putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
                }

                speechRecognizer?.startListening(intent)
            } catch (e: Exception) {
                Log.e("VoiceRecognizer", "Failed to start speech recognition: ${e.message}", e)
                _voiceCaptureState.value = VoiceCaptureState.Error("Voice input unavailable: ${e.localizedMessage}")
                _voiceState.value = VoiceState.Error("Voice input unavailable: ${e.localizedMessage}")
            }
        }
    }

    private fun stopListeningInternal() {
        try {
            speechRecognizer?.stopListening()
            speechRecognizer?.destroy()
        } catch (e: Exception) {
            // Ignore teardown exception
        } finally {
            speechRecognizer = null
            _soundLevel.value = 0f
        }
    }

    fun stopListening() {
        mainHandler.post {
            stopListeningInternal()
        }
    }

    fun setProcessing(text: String = "Understanding...") {
        _voiceCaptureState.value = VoiceCaptureState.Processing(text)
    }

    fun setError(message: String, isRateLimit: Boolean = false) {
        _voiceCaptureState.value = VoiceCaptureState.Error(message, isRateLimit)
        _voiceState.value = VoiceState.Error(message)
    }

    fun simulateTranscript(text: String) {
        _voiceCaptureState.value = VoiceCaptureState.ResultReady(text)
        _voiceState.value = VoiceState.Success(text)
    }

    fun reset() {
        stopListening()
        _voiceCaptureState.value = VoiceCaptureState.Idle
        _voiceState.value = VoiceState.Idle
        _soundLevel.value = 0f
    }
}
