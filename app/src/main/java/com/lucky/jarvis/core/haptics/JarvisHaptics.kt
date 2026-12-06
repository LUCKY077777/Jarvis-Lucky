package com.lucky.jarvis.core.haptics

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class JarvisHaptics @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private fun vibrator(): Vibrator? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            vm?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }

    fun pulseWakeWord(enabled: Boolean) {
        if (!enabled) return
        vibratePattern(longArrayOf(0L, 28L, 45L, 38L), intArrayOf(0, 140, 0, 210))
    }

    fun pulseSuccess(enabled: Boolean) {
        if (!enabled) return
        vibratePattern(longArrayOf(0L, 25L), intArrayOf(0, 130))
    }

    fun pulseStep(enabled: Boolean) {
        if (!enabled) return
        vibratePattern(longArrayOf(0L, 16L), intArrayOf(0, 90))
    }

    private fun vibratePattern(timings: LongArray, amplitudes: IntArray) {
        runCatching {
            val vib = vibrator() ?: return
            if (!vib.hasVibrator()) return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vib.vibrate(VibrationEffect.createWaveform(timings, amplitudes, -1))
            } else {
                @Suppress("DEPRECATION")
                vib.vibrate(timings, -1)
            }
        }
    }
}
