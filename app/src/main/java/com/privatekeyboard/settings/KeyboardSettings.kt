package com.privatekeyboard.settings

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.privatekeyboard.ui.theme.KeyboardThemeMode

/**
 * Настройки клавиатуры. Хранятся в SharedPreferences приложения.
 * Поля — Compose State, поэтому клавиатура перерисовывается сразу после изменения.
 * Клавиатура и экран настроек работают в одном процессе и видят одни и те же значения.
 */
object KeyboardSettings {

    private const val PREFS = "keyboard_settings"
    private const val K_THEME = "theme"
    private const val K_HEIGHT = "key_height"
    private const val K_RADIUS = "corner_radius"
    private const val K_FONT = "font_size"
    private const val K_VIBRATION = "vibration_ms"

    const val HEIGHT_MIN = 200
    const val HEIGHT_MAX = 400
    const val RADIUS_MIN = 0
    const val RADIUS_MAX = 24
    const val FONT_MIN = 12
    const val FONT_MAX = 26
    const val VIBRATION_MIN = 0
    const val VIBRATION_MAX = 60

    private var prefs: SharedPreferences? = null

    var themeMode by mutableStateOf(KeyboardThemeMode.LIGHT)
        private set

    var keyHeightDp by mutableStateOf(300)
        private set

    var cornerRadiusDp by mutableStateOf(8)
        private set

    var fontSizeSp by mutableStateOf(18)
        private set

    var vibrationMs by mutableStateOf(15)
        private set

    fun init(context: Context) {
        if (prefs != null) return
        val p = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs = p
        themeMode = runCatching {
            KeyboardThemeMode.valueOf(p.getString(K_THEME, KeyboardThemeMode.LIGHT.name)!!)
        }.getOrDefault(KeyboardThemeMode.LIGHT)
        keyHeightDp = p.getInt(K_HEIGHT, 300).coerceIn(HEIGHT_MIN, HEIGHT_MAX)
        cornerRadiusDp = p.getInt(K_RADIUS, 8).coerceIn(RADIUS_MIN, RADIUS_MAX)
        fontSizeSp = p.getInt(K_FONT, 18).coerceIn(FONT_MIN, FONT_MAX)
        vibrationMs = p.getInt(K_VIBRATION, 15).coerceIn(VIBRATION_MIN, VIBRATION_MAX)
    }

    fun setTheme(mode: KeyboardThemeMode) {
        themeMode = mode
        write { putString(K_THEME, mode.name) }
    }

    fun setKeyHeight(dp: Int) {
        keyHeightDp = dp.coerceIn(HEIGHT_MIN, HEIGHT_MAX)
        write { putInt(K_HEIGHT, keyHeightDp) }
    }

    fun setCornerRadius(dp: Int) {
        cornerRadiusDp = dp.coerceIn(RADIUS_MIN, RADIUS_MAX)
        write { putInt(K_RADIUS, cornerRadiusDp) }
    }

    fun setFontSize(sp: Int) {
        fontSizeSp = sp.coerceIn(FONT_MIN, FONT_MAX)
        write { putInt(K_FONT, fontSizeSp) }
    }

    fun setVibrationMs(ms: Int) {
        vibrationMs = ms.coerceIn(VIBRATION_MIN, VIBRATION_MAX)
        write { putInt(K_VIBRATION, vibrationMs) }
    }

    private fun write(block: SharedPreferences.Editor.() -> Unit) {
        val editor = prefs?.edit() ?: return
        editor.block()
        editor.apply()
    }
}
