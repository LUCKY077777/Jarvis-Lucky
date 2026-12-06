package com.lucky.jarvis.voice

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.MediaRecorder
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Coordinated single-microphone audio capture pipeline at 16kHz Mono PCM_16BIT.
 * Never persists raw audio to disk. Computes real-time RMS level and waveform bars
 * for the HUD orb and feeds offline KWS/ASR consumers.
 */
@Singleton
class JarvisAudioRecorder @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    companion object {
        const val SAMPLE_RATE_HZ = 16000
        const val WAVEFORM_BAR_COUNT = 24
    }

    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    private val _audioLevel = MutableStateFlow(0f)
    val audioLevel: StateFlow<Float> = _audioLevel.asStateFlow()

    private val _waveformBars = MutableStateFlow(List(WAVEFORM_BAR_COUNT) { 0.08f })
    val waveformBars: StateFlow<List<Float>> = _waveformBars.asStateFlow()

    private val _isRecording = MutableStateFlow(false)
    val isRecording: StateFlow<Boolean> = _isRecording.asStateFlow()

    @Volatile
    private var activeRecorder: AudioRecord? = null

    fun isPhoneCallOrMicBusy(): Boolean {
        val mode = audioManager.mode
        return mode == AudioManager.MODE_IN_CALL || mode == AudioManager.MODE_IN_COMMUNICATION
    }

    @SuppressLint("MissingPermission")
    suspend fun streamPcmAudio(
        shouldPauseCapture: () -> Boolean,
        onAudioFrame: suspend (buffer: ShortArray, readCount: Int, rmsNormalized: Float) -> Unit,
    ) = withContext(Dispatchers.IO) {
        val minBuf = AudioRecord.getMinBufferSize(
            SAMPLE_RATE_HZ,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        ).coerceAtLeast(4096)

        val recorder = createRecorder(minBuf) ?: return@withContext
        activeRecorder = recorder
        val buffer = ShortArray(2048)

        try {
            recorder.startRecording()
            _isRecording.value = true

            while (currentCoroutineContext().isActive && recorder.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                val read = recorder.read(buffer, 0, buffer.size)
                if (read > 0) {
                    if (shouldPauseCapture() || isPhoneCallOrMicBusy()) {
                        _audioLevel.value = 0f
                        _waveformBars.value = List(WAVEFORM_BAR_COUNT) { 0.06f }
                        continue
                    }

                    val rmsNorm = computeNormalizedRms(buffer, read)
                    _audioLevel.value = rmsNorm
                    _waveformBars.value = computeWaveformBars(buffer, read)
                    onAudioFrame(buffer, read, rmsNorm)
                } else if (read < 0) {
                    break
                }
            }
        } finally {
            _isRecording.value = false
            _audioLevel.value = 0f
            _waveformBars.value = List(WAVEFORM_BAR_COUNT) { 0.06f }
            runCatching {
                if (recorder.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                    recorder.stop()
                }
                recorder.release()
            }
            if (activeRecorder === recorder) {
                activeRecorder = null
            }
        }
    }

    fun releaseActiveRecorder() {
        val recorder = activeRecorder
        activeRecorder = null
        _isRecording.value = false
        _audioLevel.value = 0f
        if (recorder != null) {
            runCatching {
                if (recorder.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                    recorder.stop()
                }
                recorder.release()
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun createRecorder(bufferSize: Int): AudioRecord? {
        val sources = listOf(
            MediaRecorder.AudioSource.VOICE_RECOGNITION,
            MediaRecorder.AudioSource.MIC,
        )
        for (source in sources) {
            val candidate = runCatching {
                AudioRecord(
                    source,
                    SAMPLE_RATE_HZ,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    bufferSize * 2,
                )
            }.getOrNull()
            if (candidate != null && candidate.state == AudioRecord.STATE_INITIALIZED) {
                return candidate
            }
            candidate?.release()
        }
        return null
    }

    private fun computeNormalizedRms(samples: ShortArray, count: Int): Float {
        var sumSq = 0.0
        for (i in 0 until count) {
            val v = samples[i].toDouble()
            sumSq += v * v
        }
        val rms = sqrt(sumSq / count.coerceAtLeast(1))
        // Map typical speech RMS (200..6500) to 0..1 smoothly
        return ((rms - 120.0) / 5500.0).toFloat().coerceIn(0f, 1f)
    }

    private fun computeWaveformBars(samples: ShortArray, count: Int): List<Float> {
        val step = (count / WAVEFORM_BAR_COUNT).coerceAtLeast(1)
        return List(WAVEFORM_BAR_COUNT) { barIdx ->
            val start = barIdx * step
            val end = (start + step).coerceAtMost(count)
            var peak = 0
            for (i in start until end) {
                val a = abs(samples[i].toInt())
                if (a > peak) peak = a
            }
            (peak / 8000f).coerceIn(0.06f, 1f)
        }
    }
}
