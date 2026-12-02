package com.privatekeyboard.settings

import android.content.Context
import android.media.AudioManager
import android.os.VibrationEffect
import android.os.Vibrator

/** Виброотклик и звук нажатия. Оба параметра задаются в настройках. */
object Haptics {

    fun tick(context: Context) {
        val app = context.applicationContext

        val ms = KeyboardSettings.vibrationMs
        if (ms > 0) {
            app.getSystemService(Vibrator::class.java)?.vibrate(
                VibrationEffect.createOneShot(ms.toLong(), VibrationEffect.DEFAULT_AMPLITUDE)
            )
        }

        if (KeyboardSettings.keySound) {
            app.getSystemService(AudioManager::class.java)
                ?.playSoundEffect(AudioManager.FX_KEYPRESS_STANDARD)
        }
    }
}
