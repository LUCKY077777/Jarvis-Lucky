package com.lucky.jarvis.voice

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Build
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.sync.Mutex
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
    private val captureMutex = Mutex()

    private val _audioLevel = MutableStateFlow(0f)
    val audioLevel: StateFlow<Float> = _audioLevel.asStateFlow()

    private val _waveformBars = MutableStateFlow(List(WAVEFORM_BAR_COUNT) { 0.08f })
    val waveformBars: StateFlow<List<Float>> = _waveformBars.asStateFlow()

    private val _isRecording = MutableStateFlow(false)
    val isRecording: StateFlow<Boolean> = _isRecording.asStateFlow()

    private val _hasExternalHeadset = MutableStateFlow(false)
    val hasExternalHeadset: StateFlow<Boolean> = _hasExternalHeadset.asStateFlow()

    @Volatile
    private var activeRecorder: AudioRecord? = null

    @Volatile
    private var lastVoiceSamples: ShortArray = ShortArray(0)

    @Volatile
    private var lastVoiceSampleCount: Int = 0

    private var activeFocusRequest: AudioFocusRequest? = null

    fun isPhoneCallOrMicBusy(): Boolean {
        val mode = audioManager.mode
        return mode == AudioManager.MODE_IN_CALL ||
            mode == AudioManager.MODE_IN_COMMUNICATION ||
            mode == AudioManager.MODE_RINGTONE
    }

    fun refreshAudioRouteStatus(): Boolean {
        val devices = audioManager.getDevices(AudioManager.GET_DEVICES_INPUTS)
        val hasHeadset = devices.any {
            it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                it.type == AudioDeviceInfo.TYPE_USB_HEADSET ||
                it.type == AudioDeviceInfo.TYPE_BLE_HEADSET
        }
        _hasExternalHeadset.value = hasHeadset
        return hasHeadset
    }

    fun getLastCapturedSpeechChunk(): Pair<ShortArray, Int> = lastVoiceSamples to lastVoiceSampleCount

    @SuppressLint("MissingPermission")
    suspend fun streamPcmAudio(
        shouldPauseCapture: () -> Boolean,
        onAudioFrame: suspend (buffer: ShortArray, readCount: Int, rmsNormalized: Float) -> Unit,
    ) = withContext(Dispatchers.IO) {
        if (!captureMutex.tryLock()) {
            // Single microphone owner: release stale capture before acquiring
            releaseActiveRecorder()
            captureMutex.lock()
        }
        try {
            refreshAudioRouteStatus()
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
                        if (rmsNorm > 0.12f) {
                            lastVoiceSamples = buffer.copyOf(read)
                            lastVoiceSampleCount = read
                        }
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
        } finally {
            if (captureMutex.isLocked) {
                captureMutex.unlock()
            }
        }
    }

    fun requestTransientVoiceFocus(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANT)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                .setAcceptsDelayedFocusGain(false)
                .build()
            activeFocusRequest = req
            audioManager.requestAudioFocus(req) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        } else {
            @Suppress("DEPRECATION")
            audioManager.requestAudioFocus(
                null,
                AudioManager.STREAM_MUSIC,
                AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK,
            ) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        }
    }

    fun abandonVoiceFocus() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            activeFocusRequest?.let { runCatching { audioManager.abandonAudioFocusRequest(it) } }
            activeFocusRequest = null
        } else {
            @Suppress("DEPRECATION")
            runCatching { audioManager.abandonAudioFocus(null) }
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
