package com.example.speech

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioFormat as AndroidAudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.util.Log
import com.example.nlu.AudioFormat
import com.example.nlu.InferenceConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.sqrt

sealed interface AudioRecordState {
    data object Idle : AudioRecordState
    data object Recording : AudioRecordState
    data class Completed(val wavBytes: ByteArray, val durationMs: Long) : AudioRecordState
    data class Error(val message: String) : AudioRecordState
}

class AudioRecorder(private val context: Context) {

    private val sampleRate = 16000
    private val channelConfig = AndroidAudioFormat.CHANNEL_IN_MONO
    private val audioEncoding = AndroidAudioFormat.ENCODING_PCM_16BIT

    private val _recordState = MutableStateFlow<AudioRecordState>(AudioRecordState.Idle)
    val recordState: StateFlow<AudioRecordState> = _recordState.asStateFlow()

    private val _soundLevel = MutableStateFlow(0f)
    val soundLevel: StateFlow<Float> = _soundLevel.asStateFlow()

    private var audioRecord: AudioRecord? = null
    private var recordingJob: Job? = null
    private var isRecordingActive = false

    val isCurrentlyRecording: Boolean
        get() = isRecordingActive

    @SuppressLint("MissingPermission")
    fun startRecording(coroutineScope: CoroutineScope) {
        if (isRecordingActive) return

        val minBufferSize = AudioRecord.getMinBufferSize(sampleRate, channelConfig, audioEncoding)
        val bufferSize = maxOf(minBufferSize, 2048)

        try {
            audioRecord = AudioRecord(
                MediaRecorder.AudioSource.MIC,
                sampleRate,
                channelConfig,
                audioEncoding,
                bufferSize
            )

            if (audioRecord?.state != AudioRecord.STATE_INITIALIZED) {
                _recordState.value = AudioRecordState.Error("AudioRecord initialization failed. Check mic permission.")
                return
            }

            audioRecord?.startRecording()
            isRecordingActive = true
            _recordState.value = AudioRecordState.Recording

            recordingJob = coroutineScope.launch(Dispatchers.IO) {
                val pcmOutputStream = ByteArrayOutputStream()
                val readBuffer = ShortArray(bufferSize / 2)
                val startTime = System.currentTimeMillis()
                var speechDetected = false
                var lastSpeechTime = System.currentTimeMillis()
                var maxAmplitude = 0.0

                while (isActive && isRecordingActive) {
                    val readCount = audioRecord?.read(readBuffer, 0, readBuffer.size) ?: -1
                    val elapsed = System.currentTimeMillis() - startTime

                    if (readCount > 0) {
                        // Calculate RMS & peak amplitude
                        var sumSquare = 0.0
                        for (i in 0 until readCount) {
                            val sample = readBuffer[i].toInt()
                            sumSquare += sample * sample
                            val absSample = abs(sample).toDouble()
                            if (absSample > maxAmplitude) {
                                maxAmplitude = absSample
                            }
                        }

                        val rms = sqrt(sumSquare / readCount)
                        // Normalize RMS (0 .. 15000 approx) to 0.0 .. 1.0
                        val normalized = (rms / 3000.0).coerceIn(0.05, 1.0).toFloat()
                        _soundLevel.value = normalized

                        // Append PCM bytes
                        val byteBuffer = ByteBuffer.allocate(readCount * 2).order(ByteOrder.LITTLE_ENDIAN)
                        for (i in 0 until readCount) {
                            byteBuffer.putShort(readBuffer[i])
                        }
                        pcmOutputStream.write(byteBuffer.array())

                        // Voice activity detection for silence auto-stop
                        if (rms > 400.0) {
                            speechDetected = true
                            lastSpeechTime = System.currentTimeMillis()
                        } else if (speechDetected) {
                            val silenceDuration = System.currentTimeMillis() - lastSpeechTime
                            if (silenceDuration >= InferenceConfig.SILENCE_DETECTION_THRESHOLD_MS && elapsed > 1500) {
                                Log.d("AudioRecorder", "Silence detected for ${silenceDuration}ms, auto-stopping.")
                                break
                            }
                        }
                    }

                    // 20-second hard cap
                    if (elapsed >= InferenceConfig.MAX_RECORDING_DURATION_MS) {
                        Log.d("AudioRecorder", "Max recording cap reached (20s).")
                        break
                    }
                }

                stopInternal()

                val duration = System.currentTimeMillis() - startTime
                val pcmData = pcmOutputStream.toByteArray()

                if (pcmData.isEmpty() || maxAmplitude < 200.0 || duration < 400) {
                    _recordState.value = AudioRecordState.Error("Didn't hear anything, try again.")
                } else {
                    val wavData = encodePcmToWav(pcmData, sampleRate, 1, 16)
                    _recordState.value = AudioRecordState.Completed(wavData, duration)
                }
            }
        } catch (e: Exception) {
            Log.e("AudioRecorder", "Recording start failed: ${e.message}", e)
            _recordState.value = AudioRecordState.Error("Failed to record audio: ${e.localizedMessage}")
            stopInternal()
        }
    }

    fun stopRecording() {
        if (!isRecordingActive) return
        isRecordingActive = false
    }

    private fun stopInternal() {
        isRecordingActive = false
        _soundLevel.value = 0f
        try {
            audioRecord?.stop()
            audioRecord?.release()
        } catch (e: Exception) {
            // ignore
        } finally {
            audioRecord = null
        }
    }

    fun reset() {
        stopRecording()
        recordingJob?.cancel()
        _recordState.value = AudioRecordState.Idle
        _soundLevel.value = 0f
    }

    /**
     * Converts raw 16-bit PCM bytes to standard 44-byte header WAV audio
     */
    private fun encodePcmToWav(
        pcmBytes: ByteArray,
        sampleRate: Int,
        channels: Int,
        bitsPerSample: Int
    ): ByteArray {
        val totalAudioLen = pcmBytes.size.toLong()
        val totalDataLen = totalAudioLen + 36
        val byteRate = (sampleRate * channels * bitsPerSample / 8).toLong()

        val header = ByteArray(44)
        // RIFF/WAVE header
        header[0] = 'R'.code.toByte()
        header[1] = 'I'.code.toByte()
        header[2] = 'F'.code.toByte()
        header[3] = 'F'.code.toByte()
        header[4] = (totalDataLen and 0xffL).toByte()
        header[5] = ((totalDataLen shr 8) and 0xffL).toByte()
        header[6] = ((totalDataLen shr 16) and 0xffL).toByte()
        header[7] = ((totalDataLen shr 24) and 0xffL).toByte()
        // WAVE
        header[8] = 'W'.code.toByte()
        header[9] = 'A'.code.toByte()
        header[10] = 'V'.code.toByte()
        header[11] = 'E'.code.toByte()
        // 'fmt ' chunk
        header[12] = 'f'.code.toByte()
        header[13] = 'm'.code.toByte()
        header[14] = 't'.code.toByte()
        header[15] = ' '.code.toByte()
        header[16] = 16 // 4 bytes: size of 'fmt ' chunk
        header[17] = 0
        header[18] = 0
        header[19] = 0
        header[20] = 1 // format = 1 (PCM)
        header[21] = 0
        header[22] = channels.toByte()
        header[23] = 0
        header[24] = (sampleRate.toLong() and 0xffL).toByte()
        header[25] = ((sampleRate.toLong() shr 8) and 0xffL).toByte()
        header[26] = ((sampleRate.toLong() shr 16) and 0xffL).toByte()
        header[27] = ((sampleRate.toLong() shr 24) and 0xffL).toByte()
        header[28] = (byteRate and 0xffL).toByte()
        header[29] = ((byteRate shr 8) and 0xffL).toByte()
        header[30] = ((byteRate shr 16) and 0xffL).toByte()
        header[31] = ((byteRate shr 24) and 0xffL).toByte()
        header[32] = (channels * bitsPerSample / 8).toByte() // block align
        header[33] = 0
        header[34] = bitsPerSample.toByte() // bits per sample
        header[35] = 0
        // 'data' chunk
        header[36] = 'd'.code.toByte()
        header[37] = 'a'.code.toByte()
        header[38] = 't'.code.toByte()
        header[39] = 'a'.code.toByte()
        header[40] = (totalAudioLen and 0xffL).toByte()
        header[41] = ((totalAudioLen shr 8) and 0xffL).toByte()
        header[42] = ((totalAudioLen shr 16) and 0xffL).toByte()
        header[43] = ((totalAudioLen shr 24) and 0xffL).toByte()

        val wavStream = ByteArrayOutputStream(44 + pcmBytes.size)
        wavStream.write(header)
        wavStream.write(pcmBytes)
        return wavStream.toByteArray()
    }
}
