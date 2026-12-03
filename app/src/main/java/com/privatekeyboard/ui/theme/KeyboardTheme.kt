package com.privatekeyboard.ui.theme

import android.content.Context
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import com.privatekeyboard.settings.KeyboardSettings

/** Темы клавиатуры. label — название в интерфейсе. */
enum class KeyboardThemeMode(val label: String) {
    LIGHT("Светлая"),
    DARK("Тёмная"),
    AMOLED("AMOLED"),
    MATERIAL_YOU("Material You"),
    YANDEX("Яндекс"),
    NORD("Nord"),
    DRACULA("Dracula"),
    CYBERPUNK("Киберпанк"),
    OLIVE("Оливковая"),
    BURGUNDY("Бордовая"),
    CUSTOM("Своя тема")
}

private val LightColors = lightColorScheme(
    primary = Color(0xFF3D5AFE),
    background = Color(0xFFE6E9EF),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF1C1B1F),
    surfaceVariant = Color(0xFFF2F3F7)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF8C9EFF),
    background = Color(0xFF1E1F22),
    surface = Color(0xFF2B2D31),
    onSurface = Color(0xFFE3E3E3),
    surfaceVariant = Color(0xFF383A40)
)

private val AmoledColors = darkColorScheme(
    primary = Color(0xFF8C9EFF),
    background = Color(0xFF000000),
    surface = Color(0xFF0A0A0A),
    onSurface = Color(0xFFE3E3E3),
    surfaceVariant = Color(0xFF161616)
)

private val YandexColors = lightColorScheme(
    primary = Color(0xFFFFCC00),
    onPrimary = Color(0xFF1C1B1F),
    background = Color(0xFFE4E4E7),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF1C1B1F),
    surfaceVariant = Color(0xFFD2D2D6)
)

private val NordColors = darkColorScheme(
    primary = Color(0xFF88C0D0),
    onPrimary = Color(0xFF2E3440),
    background = Color(0xFF2E3440),
    surface = Color(0xFF3B4252),
    onSurface = Color(0xFFECEFF4),
    surfaceVariant = Color(0xFF434C5E)
)

private val DraculaColors = darkColorScheme(
    primary = Color(0xFFBD93F9),
    onPrimary = Color(0xFF282A36),
    background = Color(0xFF21222C),
    surface = Color(0xFF282A36),
    onSurface = Color(0xFFF8F8F2),
    surfaceVariant = Color(0xFF44475A)
)

private val CyberpunkColors = darkColorScheme(
    primary = Color(0xFFFF2E97),
    onPrimary = Color(0xFFFFFFFF),
    background = Color(0xFF0B0F1F),
    surface = Color(0xFF141B33),
    onSurface = Color(0xFFE0FBFF),
    surfaceVariant = Color(0xFF1E2A4F)
)

private val OliveColors = darkColorScheme(
    primary = Color(0xFFA3B18A),
    onPrimary = Color(0xFF1E2316),
    background = Color(0xFF2B2F22),
    surface = Color(0xFF3A4030),
    onSurface = Color(0xFFEDEFE6),
    surfaceVariant = Color(0xFF4A5240)
)

private val BurgundyColors = darkColorScheme(
    primary = Color(0xFFF28B82),
    onPrimary = Color(0xFF2A1216),
    background = Color(0xFF2A1216),
    surface = Color(0xFF3D1A20),
    onSurface = Color(0xFFF5E6E8),
    surfaceVariant = Color(0xFF512630)
)

/**
 * Тема клавиатуры.
 *
 * В режиме CUSTOM цвета берутся из настроек customBgArgb, customKeyBgArgb,
 * customSpecialKeyBgArgb, customTextArgb и customAccentArgb. Параметр accent
 * оставлен для совместимости с существующими вызовами и не используется.
 */
@Composable
fun KeyboardTheme(
    mode: KeyboardThemeMode = KeyboardThemeMode.LIGHT,
    @Suppress("UNUSED_PARAMETER") accent: Color = Color(0xFF3D5AFE),
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val systemDark = isSystemInDarkTheme()
    val colors: ColorScheme = when (mode) {
        KeyboardThemeMode.LIGHT -> LightColors
        KeyboardThemeMode.DARK -> DarkColors
        KeyboardThemeMode.AMOLED -> AmoledColors
        KeyboardThemeMode.YANDEX -> YandexColors
        KeyboardThemeMode.NORD -> NordColors
        KeyboardThemeMode.DRACULA -> DraculaColors
        KeyboardThemeMode.CYBERPUNK -> CyberpunkColors
        KeyboardThemeMode.OLIVE -> OliveColors
        KeyboardThemeMode.BURGUNDY -> BurgundyColors
        KeyboardThemeMode.CUSTOM -> customScheme()
        KeyboardThemeMode.MATERIAL_YOU -> materialYou(context, systemDark)
    }
    MaterialTheme(colorScheme = colors, content = content)
}

/**
 * Схема своей темы. Соответствие ролей:
 * background — фон клавиатуры, surface — обычные клавиши,
 * surfaceVariant — функциональные клавиши, onSurface — текст и иконки,
 * primary — акцент (Shift, шлейф свайпа, выделение).
 */
private fun customScheme(): ColorScheme {
    val bg = Color(KeyboardSettings.customBgArgb)
    val key = Color(KeyboardSettings.customKeyBgArgb)
    val special = Color(KeyboardSettings.customSpecialKeyBgArgb)
    val text = Color(KeyboardSettings.customTextArgb)
    val accent = Color(KeyboardSettings.customAccentArgb)
    val onAccent = if (accent.luminance() > 0.5f) Color.Black else Color.White
    return lightColorScheme(
        primary = accent,
        onPrimary = onAccent,
        background = bg,
        surface = key,
        surfaceVariant = special,
        onSurface = text,
        onBackground = text
    )
}

/** Material You доступен с Android 12. На старых версиях используется обычная светлая или тёмная тема. */
private fun materialYou(context: Context, dark: Boolean): ColorScheme =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else if (dark) {
        DarkColors
    } else {
        LightColors
    }
