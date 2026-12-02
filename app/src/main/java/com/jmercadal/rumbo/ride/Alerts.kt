package com.jmercadal.rumbo.ride

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/** Avisos con vibración y pitido, para notarlos con el móvil en el bolsillo o en el manillar. */
class Alerts(context: Context) {

    private val vibrator: Vibrator? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Vibrator::class.java)
        }

    private val tone: ToneGenerator? =
        runCatching { ToneGenerator(AudioManager.STREAM_NOTIFICATION, 100) }.getOrNull()

    fun offTrack() {
        vibrate(longArrayOf(0, 450, 200, 450, 200, 450))
        tone?.startTone(ToneGenerator.TONE_PROP_BEEP2, 700)
    }

    fun backOnTrack() {
        vibrate(longArrayOf(0, 150))
        tone?.startTone(ToneGenerator.TONE_PROP_ACK, 250)
    }

    private fun vibrate(pattern: LongArray) {
        runCatching { vibrator?.vibrate(VibrationEffect.createWaveform(pattern, -1)) }
    }
}
