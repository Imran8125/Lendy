package com.example.speech

import android.content.Context
import android.content.Intent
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
    private val _voiceState = MutableStateFlow<VoiceState>(VoiceState.Idle)
    val voiceState: StateFlow<VoiceState> = _voiceState.asStateFlow()

    private val _soundLevel = MutableStateFlow(0f) // 0.0 to 1.0 for wave animation
    val soundLevel: StateFlow<Float> = _soundLevel.asStateFlow()

    fun isAvailable(): Boolean {
        return SpeechRecognizer.isRecognitionAvailable(context)
    }

    fun startListening() {
        mainHandler.post {
            if (!isAvailable()) {
                _voiceState.value = VoiceState.Error("Speech recognition is not supported on this device. You can tap any sample command below to test.")
                return@post
            }

            stopListeningInternal()

            try {
                speechRecognizer = SpeechRecognizer.createSpeechRecognizer(context).apply {
                    setRecognitionListener(object : RecognitionListener {
                        override fun onReadyForSpeech(params: Bundle?) {
                            _voiceState.value = VoiceState.Listening
                        }

                        override fun onBeginningOfSpeech() {
                            _voiceState.value = VoiceState.Listening
                        }

                        override fun onRmsChanged(rmsdB: Float) {
                            // Normalize -2dB to 10dB into 0.1 .. 1.0 range
                            val normalized = ((rmsdB + 2f) / 12f).coerceIn(0.1f, 1.0f)
                            _soundLevel.value = normalized
                        }

                        override fun onBufferReceived(buffer: ByteArray?) {}

                        override fun onEndOfSpeech() {
                            _soundLevel.value = 0f
                        }

                        override fun onError(error: Int) {
                            _soundLevel.value = 0f
                            val errorMessage = when (error) {
                                SpeechRecognizer.ERROR_AUDIO -> "Audio recording error. Please check your mic."
                                SpeechRecognizer.ERROR_CLIENT -> "Speech recognition client error. Tap mic or a sample command below."
                                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission required."
                                SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Network issue for speech recognition."
                                SpeechRecognizer.ERROR_NO_MATCH -> "Didn't catch that — tap mic to try again."
                                SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Voice recognizer is busy."
                                SpeechRecognizer.ERROR_SERVER -> "Server error occurred."
                                SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech detected. Please speak into the mic."
                                else -> "Voice recognition stopped. Tap to retry."
                            }
                            _voiceState.value = VoiceState.Error(errorMessage)
                        }

                        override fun onResults(results: Bundle?) {
                            _soundLevel.value = 0f
                            val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            val bestMatch = matches?.firstOrNull() ?: ""
                            if (bestMatch.isNotBlank()) {
                                _voiceState.value = VoiceState.Success(bestMatch)
                            } else {
                                _voiceState.value = VoiceState.Error("No words recognized. Please try again.")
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
                _voiceState.value = VoiceState.Listening
            } catch (e: Exception) {
                Log.e("VoiceRecognizer", "Failed to start speech recognition: ${e.message}", e)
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

    fun simulateTranscript(text: String) {
        _voiceState.value = VoiceState.Success(text)
    }

    fun reset() {
        stopListening()
        _voiceState.value = VoiceState.Idle
        _soundLevel.value = 0f
    }
}
