package com.lucky.jarvis.voice

import com.lucky.jarvis.data.database.SpeakerProfileDao
import com.lucky.jarvis.data.database.SpeakerProfileEntity
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs

/**
 * Optional, opt-in local acoustic speaker calibration profile.
 * Strictly advisory only (helps confidence tuning when user explicitly enrolls).
 * NEVER used as authentication, lock bypass, or security authorization.
 */
@Singleton
class VoiceProfileManager @Inject constructor(
    private val speakerProfileDao: SpeakerProfileDao,
) {
    val profiles: Flow<List<SpeakerProfileEntity>> = speakerProfileDao.observeAll()

    data class AcousticFeatures(
        val rms: Float,
        val zeroCrossingRate: Float,
        val spectralTilt: Float,
    )

    fun extractFeatures(samples: ShortArray, count: Int): AcousticFeatures {
        val n = count.coerceAtMost(samples.size).coerceAtLeast(1)
        var sumSq = 0.0
        var zeroCrossings = 0
        var lowBand = 0.0
        var highBand = 0.0

        for (i in 0 until n) {
            val cur = samples[i].toDouble()
            sumSq += cur * cur
            if (i > 0) {
                val prev = samples[i - 1].toDouble()
                if ((cur >= 0 && prev < 0) || (cur < 0 && prev >= 0)) zeroCrossings++
                val diff = abs(cur - prev)
                highBand += diff
                lowBand += abs(cur + prev) * 0.5
            }
        }
        val rms = (kotlin.math.sqrt(sumSq / n) / 32768.0).toFloat()
        val zcr = zeroCrossings.toFloat() / n.toFloat()
        val tilt = (lowBand / (highBand + 1.0)).toFloat().coerceIn(0f, 10f)
        return AcousticFeatures(rms, zcr, tilt)
    }

    suspend fun enrollSample(
        displayName: String,
        features: AcousticFeatures,
    ): SpeakerProfileEntity {
        val existing = speakerProfileDao.getPrimaryProfile()
        val updated = if (existing == null) {
            SpeakerProfileEntity(
                profileId = "primary_speaker",
                displayName = displayName.ifBlank { "Primary User" },
                sampleCount = 1,
                centroidRms = features.rms,
                zeroCrossingMean = features.zeroCrossingRate,
                spectralTilt = features.spectralTilt,
            )
        } else {
            val c = existing.sampleCount
            val next = c + 1
            existing.copy(
                displayName = displayName.ifBlank { existing.displayName },
                sampleCount = next,
                centroidRms = ((existing.centroidRms * c) + features.rms) / next,
                zeroCrossingMean = ((existing.zeroCrossingMean * c) + features.zeroCrossingRate) / next,
                spectralTilt = ((existing.spectralTilt * c) + features.spectralTilt) / next,
                enrolledAt = System.currentTimeMillis(),
            )
        }
        speakerProfileDao.upsert(updated)
        return updated
    }

    suspend fun advisorySimilarityScore(features: AcousticFeatures): Float {
        val profile = speakerProfileDao.getPrimaryProfile() ?: return 0.5f
        val zcrDelta = abs(features.zeroCrossingRate - profile.zeroCrossingMean)
        val tiltDelta = abs(features.spectralTilt - profile.spectralTilt) / 5f
        return (1f - (zcrDelta * 2f + tiltDelta * 0.4f)).coerceIn(0f, 1f)
    }

    suspend fun deleteProfile() {
        speakerProfileDao.clearAll()
    }
}
