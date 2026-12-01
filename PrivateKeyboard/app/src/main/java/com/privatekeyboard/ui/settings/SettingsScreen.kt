package com.privatekeyboard.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.privatekeyboard.settings.Haptics
import com.privatekeyboard.settings.KeyboardSettings
import com.privatekeyboard.toolbar.ToolbarConfig
import com.privatekeyboard.ui.components.ToolbarConfigPanel
import com.privatekeyboard.ui.theme.KeyboardThemeMode
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(toolbarConfig: ToolbarConfig) {
    var tab by remember { mutableStateOf(0) }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Text(
            text = "Настройки клавиатуры",
            fontSize = 20.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = tab == 0,
                onClick = { tab = 0 },
                label = { Text("Оформление") }
            )
            FilterChip(
                selected = tab == 1,
                onClick = { tab = 1 },
                label = { Text("Панель инструментов") }
            )
        }
        Spacer(Modifier.height(12.dp))
        Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
            if (tab == 0) {
                AppearanceSettings()
            } else {
                ToolbarConfigPanel(toolbarConfig)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AppearanceSettings() {
    val context = LocalContext.current

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        SectionTitle("Тема")
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            KeyboardThemeMode.entries.forEach { mode ->
                FilterChip(
                    selected = KeyboardSettings.themeMode == mode,
                    onClick = { KeyboardSettings.setTheme(mode) },
                    label = { Text(themeTitle(mode)) }
                )
            }
        }

        SectionTitle("Размеры")
        SliderSetting(
            title = "Высота клавиатуры",
            valueText = "${KeyboardSettings.keyHeightDp} dp",
            value = KeyboardSettings.keyHeightDp.toFloat(),
            range = KeyboardSettings.HEIGHT_MIN.toFloat()..KeyboardSettings.HEIGHT_MAX.toFloat(),
            steps = (KeyboardSettings.HEIGHT_MAX - KeyboardSettings.HEIGHT_MIN) / 10 - 1,
            onChange = { KeyboardSettings.setKeyHeight(it.roundToInt()) }
        )
        SliderSetting(
            title = "Скругление углов",
            valueText = "${KeyboardSettings.cornerRadiusDp} dp",
            value = KeyboardSettings.cornerRadiusDp.toFloat(),
            range = KeyboardSettings.RADIUS_MIN.toFloat()..KeyboardSettings.RADIUS_MAX.toFloat(),
            steps = KeyboardSettings.RADIUS_MAX - KeyboardSettings.RADIUS_MIN - 1,
            onChange = { KeyboardSettings.setCornerRadius(it.roundToInt()) }
        )
        SliderSetting(
            title = "Размер шрифта",
            valueText = "${KeyboardSettings.fontSizeSp} sp",
            value = KeyboardSettings.fontSizeSp.toFloat(),
            range = KeyboardSettings.FONT_MIN.toFloat()..KeyboardSettings.FONT_MAX.toFloat(),
            steps = KeyboardSettings.FONT_MAX - KeyboardSettings.FONT_MIN - 1,
            onChange = { KeyboardSettings.setFontSize(it.roundToInt()) }
        )

        SectionTitle("Виброотклик")
        val ms = KeyboardSettings.vibrationMs
        SliderSetting(
            title = "Длительность",
            valueText = if (ms == 0) "выключено" else "$ms мс",
            value = ms.toFloat(),
            range = KeyboardSettings.VIBRATION_MIN.toFloat()..KeyboardSettings.VIBRATION_MAX.toFloat(),
            steps = KeyboardSettings.VIBRATION_MAX - KeyboardSettings.VIBRATION_MIN - 1,
            onChange = { KeyboardSettings.setVibrationMs(it.roundToInt()) }
        )
        OutlinedButton(onClick = { Haptics.tick(context) }) {
            Text("Проверить вибрацию")
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        modifier = Modifier.padding(top = 12.dp),
        fontSize = 15.sp,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurface
    )
}

@Composable
private fun SliderSetting(
    title: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    steps: Int,
    onChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Row {
            Text(
                text = title,
                modifier = Modifier.weight(1f),
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = valueText,
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
            )
        }
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = range,
            steps = steps
        )
    }
}

private fun themeTitle(mode: KeyboardThemeMode): String = when (mode) {
    KeyboardThemeMode.LIGHT -> "Светлая"
    KeyboardThemeMode.DARK -> "Тёмная"
    KeyboardThemeMode.AMOLED -> "AMOLED"
    KeyboardThemeMode.MATERIAL_YOU -> "Material You"
}