package com.privatekeyboard.ui.theme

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
import androidx.compose.ui.platform.LocalContext

enum class KeyboardThemeMode { LIGHT, DARK, AMOLED, MATERIAL_YOU, CUSTOM }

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

/**
 * Тема клавиатуры. В режиме CUSTOM акцент берётся из accent,
 * остальные цвета — светлая схема.
 */
@Composable
fun KeyboardTheme(
    mode: KeyboardThemeMode = KeyboardThemeMode.LIGHT,
    accent: Color = Color(0xFF3D5AFE),
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val colors: ColorScheme = when (mode) {
        KeyboardThemeMode.LIGHT -> LightColors
        KeyboardThemeMode.DARK -> DarkColors
        KeyboardThemeMode.AMOLED -> AmoledColors
        KeyboardThemeMode.CUSTOM -> LightColors.copy(primary = accent, onPrimary = Color.White)
        KeyboardThemeMode.MATERIAL_YOU -> {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (isSystemInDarkTheme()) dynamicDarkColorScheme(context)
                else dynamicLightColorScheme(context)
            } else {
                if (isSystemInDarkTheme()) DarkColors else LightColors
            }
        }
    }
    MaterialTheme(colorScheme = colors, content = content)
}
