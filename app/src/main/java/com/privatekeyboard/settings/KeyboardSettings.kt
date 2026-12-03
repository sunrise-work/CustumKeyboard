package com.privatekeyboard.settings

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.privatekeyboard.ui.theme.KeyboardThemeMode
import kotlin.reflect.KProperty

enum class KeyStyle { CARD, FLAT }

/**
 * Настройка с состоянием Compose и записью в SharedPreferences.
 * Изменение сразу перерисовывает все экраны, которые читают значение.
 */
internal class Pref<T>(
    private val key: String,
    private val default: T,
    private val read: (SharedPreferences, String, T) -> T,
    private val write: (SharedPreferences.Editor, String, T) -> Unit,
    private val coerce: (T) -> T
) {
    private var store: SharedPreferences? = null
    private var value by mutableStateOf(default)

    fun attach(prefs: SharedPreferences) {
        store = prefs
        value = coerce(read(prefs, key, default))
    }

    operator fun getValue(thisRef: Any?, property: KProperty<*>): T = value

    operator fun setValue(thisRef: Any?, property: KProperty<*>, newValue: T) {
        value = coerce(newValue)
        val editor = store?.edit() ?: return
        write(editor, key, value)
        editor.apply()
    }
}

private fun intPref(key: String, default: Int, min: Int, max: Int): Pref<Int> = Pref(
    key = key,
    default = default,
    read = { p, k, d -> p.getInt(k, d) },
    write = { e, k, v -> e.putInt(k, v) },
    coerce = { it.coerceIn(min, max) }
)

private fun boolPref(key: String, default: Boolean): Pref<Boolean> = Pref(
    key = key,
    default = default,
    read = { p, k, d -> p.getBoolean(k, d) },
    write = { e, k, v -> e.putBoolean(k, v) },
    coerce = { it }
)

private inline fun <reified E : Enum<E>> enumPref(key: String, default: E): Pref<E> = Pref(
    key = key,
    default = default,
    read = { p, k, d -> runCatching { enumValueOf<E>(p.getString(k, d.name).orEmpty()) }.getOrDefault(d) },
    write = { e, k, v -> e.putString(k, v.name) },
    coerce = { it }
)

/** Все настройки клавиатуры. Экран настроек и клавиатура читают одни и те же значения. */
object KeyboardSettings {

    private const val PREFS = "keyboard_settings"

    private val registry = mutableListOf<Pref<*>>()
    private var attached = false

    private fun <T> reg(pref: Pref<T>): Pref<T> {
        registry += pref
        return pref
    }

    // Внешний вид и геометрия
    var themeMode: KeyboardThemeMode by reg(enumPref("theme", KeyboardThemeMode.LIGHT))
    var accentArgb: Int by reg(intPref("accent", 0xFF3D5AFE.toInt(), Int.MIN_VALUE, Int.MAX_VALUE))
    var keyStyle: KeyStyle by reg(enumPref("key_style", KeyStyle.CARD))
    var keyHeightDp: Int by reg(intPref("key_height", 300, 200, 400))
    var keyGapH: Int by reg(intPref("gap_h", 3, 0, 8))
    var keyGapV: Int by reg(intPref("gap_v", 3, 0, 8))
    var cornerRadiusDp: Int by reg(intPref("corner_radius", 8, 0, 24))
    var fontSizeSp: Int by reg(intPref("font_size", 18, 12, 26))
    var showKeyHints: Boolean by reg(boolPref("show_hints", true))
    var bottomPaddingDp: Int by reg(intPref("bottom_padding", 12, 0, 40))
    /** Постоянный верхний ряд цифр над буквами. */
    var showNumberRow: Boolean by reg(boolPref("show_number_row", true))
    /** Прозрачность клавиш в процентах: 20..100. */
    var keyOpacityPct: Int by reg(intPref("key_opacity", 100, 20, 100))
    /** Затемнение обоев в процентах: 0..90. */
    var wallpaperDimPct: Int by reg(intPref("wallpaper_dim", 40, 0, 90))
    /** Меняется при каждой установке или сбросе обоев, чтобы клавиатура перечитала файл. */
    var wallpaperRevision: Int by reg(intPref("wallpaper_rev", 0, 0, Int.MAX_VALUE))

    // Ввод и поведение
    var previewEnabled: Boolean by reg(boolPref("preview", true))
    var suggestionsEnabled: Boolean by reg(boolPref("suggestions", true))
    /** Автозамена опечаток по пробелу. */
    var autoReplaceEnabled: Boolean by reg(boolPref("autocorrect", true))
    /** Алиас для совместимости с SettingsScreen. */
    var autoCorrect: Boolean
        get() = autoReplaceEnabled
        set(value) {
            autoReplaceEnabled = value
        }
    var autoCapitalize: Boolean by reg(boolPref("autocapitalize", true))
    var doubleSpacePeriod: Boolean by reg(boolPref("double_space_period", true))
    var longPressMs: Int by reg(intPref("long_press_ms", 250, 150, 500))
    var swipeTypingEnabled: Boolean by reg(boolPref("swipe_typing", true))

    // Звук и вибрация
    var vibrationMs: Int by reg(intPref("vibration_ms", 15, 0, 60))
    var keySound: Boolean by reg(boolPref("key_sound", false))

    fun init(context: Context) {
        if (attached) return
        attached = true
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        registry.forEach { it.attach(prefs) }
    }
}
