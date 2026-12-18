package com.example.sensors

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/**
 * Provides subtle haptic ticks and optional optical audio chime when the horizon locks level.
 */
class FeedbackHelper(context: Context) {
    private val vibrator: Vibrator? = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
            vm.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        }
    }.getOrNull()

    private val toneGenerator: ToneGenerator? = runCatching {
        ToneGenerator(AudioManager.STREAM_NOTIFICATION, 35)
    }.getOrNull()

    fun triggerLevelLock(soundEnabled: Boolean, hapticEnabled: Boolean) {
        if (hapticEnabled) {
            runCatching {
                vibrator?.let { v ->
                    if (v.hasVibrator()) {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                            v.vibrate(
                                VibrationEffect.createOneShot(
                                    28L,
                                    VibrationEffect.DEFAULT_AMPLITUDE
                                )
                            )
                        } else {
                            @Suppress("DEPRECATION")
                            v.vibrate(28L)
                        }
                    }
                }
            }
        }
        if (soundEnabled) {
            runCatching {
                toneGenerator?.startTone(ToneGenerator.TONE_PROP_ACK, 85)
            }
        }
    }

    fun triggerShutterTick(hapticEnabled: Boolean) {
        if (!hapticEnabled) return
        runCatching {
            vibrator?.let { v ->
                if (v.hasVibrator()) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        v.vibrate(VibrationEffect.createOneShot(18L, 120))
                    } else {
                        @Suppress("DEPRECATION")
                        v.vibrate(18L)
                    }
                }
            }
        }
    }

    fun release() {
        runCatching { toneGenerator?.release() }
    }
}
