package com.lucky.jarvis.core.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

@Singleton
class ActivationSoundPlayer @Inject constructor() {

    suspend fun playWakeChime() = playToneSequence(
        frequencies = listOf(784.0, 1174.66),
        noteDurationMs = 75,
    )

    suspend fun playSuccessChime() = playToneSequence(
        frequencies = listOf(880.0, 1318.5),
        noteDurationMs = 60,
    )

    suspend fun playErrorChime() = playToneSequence(
        frequencies = listOf(420.0, 310.0),
        noteDurationMs = 95,
    )

    private suspend fun playToneSequence(
        frequencies: List<Double>,
        noteDurationMs: Int,
    ) = withContext(Dispatchers.Default) {
        runCatching {
            val sampleRate = 22050
            val samplesPerNote = (sampleRate * noteDurationMs) / 1000
            val totalSamples = samplesPerNote * frequencies.size
            val pcm = ShortArray(totalSamples)

            frequencies.forEachIndexed { noteIdx, freq ->
                val offset = noteIdx * samplesPerNote
                for (i in 0 until samplesPerNote) {
                    val t = i.toDouble() / sampleRate
                    val progress = i.toDouble() / samplesPerNote
                    val envelope = sin(PI * progress) * exp(-1.6 * progress)
                    val sample = (sin(2.0 * PI * freq * t) + 0.25 * sin(4.0 * PI * freq * t)) * envelope
                    pcm[offset + i] = (sample * Short.MAX_VALUE * 0.28).toInt()
                        .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                        .toShort()
                }
            }

            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(pcm.size * 2)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()

            track.write(pcm, 0, pcm.size)
            track.play()
            kotlinx.coroutines.delay((noteDurationMs * frequencies.size + 40).toLong())
            track.stop()
            track.release()
        }
    }
}
