package com.privatekeyboard.settings

import android.content.Context
import android.os.VibrationEffect
import android.os.Vibrator

/** Короткий виброотклик на нажатие. Длительность задаётся в настройках, 0 — выключено. */
object Haptics {

    fun tick(context: Context) {
        val ms = KeyboardSettings.vibrationMs
        if (ms <= 0) return
        val vibrator = context.getSystemService(Vibrator::class.java) ?: return
        vibrator.vibrate(VibrationEffect.createOneShot(ms.toLong(), VibrationEffect.DEFAULT_AMPLITUDE))
    }
}