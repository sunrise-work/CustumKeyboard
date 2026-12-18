package com.privatekeyboard.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.EmojiEmotions
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.privatekeyboard.settings.Haptics
import com.privatekeyboard.settings.KeyStyle
import com.privatekeyboard.settings.KeyboardSettings
import com.privatekeyboard.settings.deleteWallpaper
import com.privatekeyboard.settings.saveWallpaper
import com.privatekeyboard.toolbar.ToolbarButton
import com.privatekeyboard.toolbar.ToolbarConfig
import com.privatekeyboard.ui.components.KeyFace
import com.privatekeyboard.ui.components.SuggestionBar
import com.privatekeyboard.ui.theme.KeyboardThemeMode
import com.privatekeyboard.ui.theme.ThemePalettes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/**
 * Общая палитра для всех ролей своей темы: белые, радуга и тёмные тона.
 * К ней добавляются прежние оттенки из ThemePalettes, повторы убираются.
 */
private val SHARED_PALETTE: List<Int> = listOf(
    // Белые и светло-серые
    0xFFFFFFFF, 0xFFF8F9FA, 0xFFFAF5EE, 0xFFEAECEF, 0xFFD1D5DB,
    // Красный
    0xFFEF4444, 0xFF991B1B,
    // Оранжевый
    0xFFF97316, 0xFFEA580C,
    // Желтый
    0xFFEAB308, 0xFFFACC15,
    // Зеленый
    0xFF22C55E, 0xFF166534,
    // Голубой
    0xFF06B6D4, 0xFF38BDF8,
    // Синий
    0xFF3B82F6, 0xFF1E3A8A,
    // Фиолетовый
    0xFF8B5CF6, 0xFF581C87,
    // Тёмные классические
    0xFF000000, 0xFF18181B, 0xFF27272A
).map { it.toInt() }

/** Палитра роли: новые цвета первыми, затем прежние оттенки. */
private fun paletteFor(previous: List<Int>): List<Int> = (SHARED_PALETTE + previous).distinct()

/** Экран настроек: живое превью сверху, секции с настройками снизу. */
@Composable
fun SettingsScreen(toolbarConfig: ToolbarConfig) {
    val colors = MaterialTheme.colorScheme

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Text(
            text = "Настройки клавиатуры",
            fontSize = 20.sp,
            fontWeight = FontWeight.SemiBold,
            color = colors.onSurface
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Предпросмотр",
            fontSize = 13.sp,
            color = colors.onSurface.copy(alpha = 0.6f)
        )
        Spacer(Modifier.height(4.dp))
        KeyboardPreview(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(colors.background)
                .padding(6.dp)
        )
        Spacer(Modifier.height(8.dp))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
        ) {
            ThemeSection()
            WallpaperSection()
            GeometrySection()
            BehaviorSection()
            SoundSection()
            SnippetsSection()
            LearnedWordsSection()
            ToolbarSection(toolbarConfig)
            Spacer(Modifier.height(24.dp))
        }
    }
}

// ---------- Превью ----------

private data class PreviewKey(
    val label: String,
    val weight: Float = 1f,
    val hint: String? = null,
    val functional: Boolean = false,
    val highlighted: Boolean = false
)

private val PREVIEW_DIGITS = listOf(
    PreviewKey("1", hint = "!"), PreviewKey("2", hint = "@"), PreviewKey("3", hint = "#"),
    PreviewKey("4", hint = "$"), PreviewKey("5", hint = "%"), PreviewKey("6", hint = "^"),
    PreviewKey("7", hint = "&"), PreviewKey("8", hint = "*"), PreviewKey("9", hint = "("),
    PreviewKey("0", hint = ")")
)

private val PREVIEW_LETTERS_1 = listOf("й", "ц", "у", "к", "е", "н", "г", "ш", "щ", "з")
    .map { PreviewKey(it, hint = if (it == "е") "ё" else null) }

private val PREVIEW_LETTERS_2 = listOf("ф", "ы", "в", "а", "п", "р", "о", "л", "д", "ж")
    .map { PreviewKey(it) }

private val PREVIEW_LETTERS_3 = listOf(
    PreviewKey("⇧", weight = 1.5f, functional = true),
    PreviewKey("я"), PreviewKey("ч"), PreviewKey("с"), PreviewKey("м"),
    PreviewKey("и"), PreviewKey("т"), PreviewKey("ь"),
    PreviewKey("⌫", weight = 1.5f, functional = true)
)

private val PREVIEW_BOTTOM = listOf(
    PreviewKey("?123", weight = 1.5f, functional = true),
    PreviewKey("RU", functional = true),
    PreviewKey(","),
    PreviewKey("Пробел", weight = 4f),
    PreviewKey(".", hint = "…"),
    PreviewKey("⏎", weight = 1.5f, highlighted = true)
)

@Composable
private fun KeyboardPreview(modifier: Modifier = Modifier) {
    val rowHeight: Dp = (KeyboardSettings.keyHeightDp * 0.15f).dp
    Column(modifier = modifier) {
        PreviewToolbar()
        if (KeyboardSettings.suggestionsEnabled) {
            SuggestionBar(
                items = listOf("прив", "привет", "приветик"),
                primaryIndex = 1,
                onPick = {}
            )
        }
        if (KeyboardSettings.showNumberRow) {
            PreviewRow(rowHeight, PREVIEW_DIGITS)
        }
        PreviewRow(rowHeight, PREVIEW_LETTERS_1)
        PreviewRow(rowHeight, PREVIEW_LETTERS_2)
        PreviewRow(rowHeight, PREVIEW_LETTERS_3)
        PreviewRow(rowHeight, PREVIEW_BOTTOM)
    }
}

@Composable
private fun PreviewToolbar() {
    val colors = MaterialTheme.colorScheme
    val icons = listOf(
        Icons.Rounded.ContentPaste,
        Icons.Rounded.Edit,
        Icons.Rounded.Translate,
        Icons.Rounded.Settings
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(40.dp)
            .padding(horizontal = 4.dp, vertical = 4.dp)
    ) {
        icons.forEachIndexed { index, icon ->
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxSize()
                    .padding(2.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (index == 0) colors.primary else colors.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (index == 0) colors.onPrimary else colors.onSurface,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun PreviewRow(height: Dp, keys: List<PreviewKey>) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(height)
    ) {
        keys.forEach { key -> PreviewKeyCell(key) }
    }
}

@Composable
private fun RowScope.PreviewKeyCell(key: PreviewKey) {
    val colors = MaterialTheme.colorScheme
    val background = when {
        key.highlighted -> colors.primary
        key.functional -> colors.surfaceVariant
        else -> colors.surface
    }
    val textColor = if (key.highlighted) colors.onPrimary else colors.onSurface
    val hint = if (KeyboardSettings.showKeyHints) key.hint else null

    Box(
        modifier = Modifier
            .weight(key.weight)
            .fillMaxHeight()
            .padding(horizontal = KeyboardSettings.keyGapH.dp, vertical = KeyboardSettings.keyGapV.dp)
    ) {
        KeyFace(
            label = key.label,
            hint = hint,
            background = background,
            textColor = textColor,
            style = KeyboardSettings.keyStyle,
            radiusDp = KeyboardSettings.cornerRadiusDp,
            fontSp = KeyboardSettings.fontSizeSp,
            modifier = Modifier.fillMaxSize()
        )
    }
}

// ---------- Секции ----------

@Composable
private fun SectionCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 12.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(colors.surface)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = title,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            color = colors.onSurface
        )
        content()
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ThemeSection() {
    val colors = MaterialTheme.colorScheme
    SectionCard("Оформление") {
        Text(
            text = "Тема",
            fontSize = 13.sp,
            color = colors.onSurface.copy(alpha = 0.7f)
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            KeyboardThemeMode.entries.forEach { mode ->
                FilterChip(
                    selected = KeyboardSettings.themeMode == mode,
                    onClick = { KeyboardSettings.themeMode = mode },
                    label = { Text(mode.label) }
                )
            }
        }

        if (KeyboardSettings.themeMode == KeyboardThemeMode.CUSTOM) {
            CustomThemeBuilder()
        }

        Text(
            text = "Стиль клавиш",
            fontSize = 13.sp,
            color = colors.onSurface.copy(alpha = 0.7f)
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FilterChip(
                selected = KeyboardSettings.keyStyle == KeyStyle.CARD,
                onClick = { KeyboardSettings.keyStyle = KeyStyle.CARD },
                label = { Text("Карточки с тенью") }
            )
            FilterChip(
                selected = KeyboardSettings.keyStyle == KeyStyle.FLAT,
                onClick = { KeyboardSettings.keyStyle = KeyStyle.FLAT },
                label = { Text("Плоский контур") }
            )
        }
    }
}

/** Конструктор своей темы: пять ролей цветов, у каждой общая расширенная палитра. */
@Composable
private fun CustomThemeBuilder() {
    val colors = MaterialTheme.colorScheme
    Text(
        text = "Цвета своей темы. Превью выше обновляется сразу.",
        fontSize = 12.sp,
        color = colors.onSurface.copy(alpha = 0.6f)
    )
    PaletteRow(
        title = "Фон клавиатуры",
        selected = KeyboardSettings.customBgArgb,
        options = paletteFor(ThemePalettes.background),
        onPick = { KeyboardSettings.customBgArgb = it }
    )
    PaletteRow(
        title = "Обычные клавиши",
        selected = KeyboardSettings.customKeyBgArgb,
        options = paletteFor(ThemePalettes.keyBackground),
        onPick = { KeyboardSettings.customKeyBgArgb = it }
    )
    PaletteRow(
        title = "Системные клавиши",
        selected = KeyboardSettings.customSpecialKeyBgArgb,
        options = paletteFor(ThemePalettes.specialKeyBackground),
        onPick = { KeyboardSettings.customSpecialKeyBgArgb = it }
    )
    PaletteRow(
        title = "Текст и иконки",
        selected = KeyboardSettings.customTextArgb,
        options = paletteFor(ThemePalettes.text),
        onPick = { KeyboardSettings.customTextArgb = it }
    )
    PaletteRow(
        title = "Акцент (Shift, шлейф свайпа)",
        selected = KeyboardSettings.customAccentArgb,
        options = paletteFor(ThemePalettes.accent),
        onPick = { KeyboardSettings.customAccentArgb = it }
    )
}

/**
 * Одна строка палитры: название, HEX выбранного цвета и кружки.
 * Кружки переносятся на новые строки через FlowRow. Выбранный кружок обведён рамкой акцента.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PaletteRow(
    title: String,
    selected: Int,
    options: List<Int>,
    onPick: (Int) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = title,
                modifier = Modifier.weight(1f),
                fontSize = 13.sp,
                color = colors.onSurface
            )
            Text(
                text = ThemePalettes.hex(selected),
                fontSize = 12.sp,
                color = colors.onSurface.copy(alpha = 0.7f)
            )
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            options.forEach { argb ->
                val isSelected = argb == selected
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(Color(argb))
                        .border(
                            width = if (isSelected) 3.dp else 1.dp,
                            color = if (isSelected) colors.primary else colors.outline.copy(alpha = 0.4f),
                            shape = CircleShape
                        )
                        .clickable { onPick(argb) }
                )
            }
        }
    }
}

@Composable
private fun WallpaperSection() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val colors = MaterialTheme.colorScheme

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            scope.launch {
                val saved = withContext(Dispatchers.IO) { saveWallpaper(context, uri) }
                if (saved) KeyboardSettings.wallpaperRevision += 1
            }
        }
    }

    SectionCard("Обои клавиатуры") {
        Text(
            text = "Фото копируется в память приложения и остаётся после перезагрузки.",
            fontSize = 12.sp,
            color = colors.onSurface.copy(alpha = 0.6f)
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { picker.launch("image/*") }) {
                Text("Выбрать обои из галереи")
            }
            OutlinedButton(onClick = {
                scope.launch {
                    withContext(Dispatchers.IO) { deleteWallpaper(context) }
                    KeyboardSettings.wallpaperRevision += 1
                }
            }) {
                Text("Удалить обои")
            }
        }

        SliderRow(
            title = "Затемнение обоев",
            valueText = "${KeyboardSettings.wallpaperDimPct}%",
            value = KeyboardSettings.wallpaperDimPct.toFloat(),
            range = 0f..90f,
            steps = 17
        ) { KeyboardSettings.wallpaperDimPct = ((it / 5f).roundToInt()) * 5 }

        SliderRow(
            title = "Прозрачность клавиш",
            valueText = "${KeyboardSettings.keyOpacityPct}%",
            value = KeyboardSettings.keyOpacityPct.toFloat(),
            range = 20f..100f,
            steps = 15
        ) { KeyboardSettings.keyOpacityPct = ((it / 5f).roundToInt()) * 5 }
    }
}

@Composable
private fun GeometrySection() {
    SectionCard("Размеры и отступы") {
        SliderRow(
            title = "Высота клавиатуры",
            valueText = "${KeyboardSettings.keyHeightDp} dp",
            value = KeyboardSettings.keyHeightDp.toFloat(),
            range = 200f..400f,
            steps = 19
        ) { KeyboardSettings.keyHeightDp = ((it / 10f).roundToInt()) * 10 }

        SwitchRow(
            title = "Постоянный ряд цифр над буквами",
            checked = KeyboardSettings.showNumberRow,
            onChange = { KeyboardSettings.showNumberRow = it }
        )

        SliderRow(
            title = "Скругление углов",
            valueText = "${KeyboardSettings.cornerRadiusDp} dp",
            value = KeyboardSettings.cornerRadiusDp.toFloat(),
            range = 0f..24f,
            steps = 23
        ) { KeyboardSettings.cornerRadiusDp = it.roundToInt() }

        SliderRow(
            title = "Размер шрифта",
            valueText = "${KeyboardSettings.fontSizeSp} sp",
            value = KeyboardSettings.fontSizeSp.toFloat(),
            range = 12f..26f,
            steps = 13
        ) { KeyboardSettings.fontSizeSp = it.roundToInt() }

        SliderRow(
            title = "Горизонтальный отступ",
            valueText = "${KeyboardSettings.keyGapH} dp",
            value = KeyboardSettings.keyGapH.toFloat(),
            range = 0f..8f,
            steps = 7
        ) { KeyboardSettings.keyGapH = it.roundToInt() }

        SliderRow(
            title = "Вертикальный отступ",
            valueText = "${KeyboardSettings.keyGapV} dp",
            value = KeyboardSettings.keyGapV.toFloat(),
            range = 0f..8f,
            steps = 7
        ) { KeyboardSettings.keyGapV = it.roundToInt() }

        SliderRow(
            title = "Отступ снизу",
            valueText = "${KeyboardSettings.bottomPaddingDp} dp",
            value = KeyboardSettings.bottomPaddingDp.toFloat(),
            range = 0f..40f,
            steps = 39
        ) { KeyboardSettings.bottomPaddingDp = it.roundToInt() }

        SwitchRow(
            title = "Подсказки доп. символов на клавишах",
            checked = KeyboardSettings.showKeyHints,
            onChange = { KeyboardSettings.showKeyHints = it }
        )
    }
}

@Composable
private fun BehaviorSection() {
    SectionCard("Ввод и поведение") {
        SwitchRow(
            title = "Всплывающий предпросмотр нажатий",
            checked = KeyboardSettings.previewEnabled,
            onChange = { KeyboardSettings.previewEnabled = it }
        )
        SwitchRow(
            title = "Панель подсказок слов",
            checked = KeyboardSettings.suggestionsEnabled,
            onChange = { KeyboardSettings.suggestionsEnabled = it }
        )
        SwitchRow(
            title = "Свайп-ввод слов (провести по буквам)",
            checked = KeyboardSettings.swipeTypingEnabled,
            onChange = { KeyboardSettings.swipeTypingEnabled = it }
        )
        SwitchRow(
            title = "Автозамена опечаток",
            checked = KeyboardSettings.autoReplaceEnabled,
            onChange = { KeyboardSettings.autoReplaceEnabled = it }
        )
        SwitchRow(
            title = "Автозаглавные буквы",
            checked = KeyboardSettings.autoCapitalize,
            onChange = { KeyboardSettings.autoCapitalize = it }
        )
        SwitchRow(
            title = "Точка по двойному пробелу",
            checked = KeyboardSettings.doubleSpacePeriod,
            onChange = { KeyboardSettings.doubleSpacePeriod = it }
        )
        SliderRow(
            title = "Задержка долгого нажатия",
            valueText = "${KeyboardSettings.longPressMs} мс",
            value = KeyboardSettings.longPressMs.toFloat(),
            range = 150f..500f,
            steps = 34
        ) { KeyboardSettings.longPressMs = ((it / 10f).roundToInt()) * 10 }

        SliderRow(
            title = "Начальная скорость удаления",
            valueText = "${KeyboardSettings.backspaceStartMs} мс",
            value = KeyboardSettings.backspaceStartMs.toFloat(),
            range = 40f..400f,
            steps = 35
        ) { raw ->
            val start = ((raw / 10f).roundToInt()) * 10
            KeyboardSettings.backspaceStartMs = start
            // Стартовый интервал не может быть короче потолка скорости.
            if (KeyboardSettings.backspaceMaxMs > start) KeyboardSettings.backspaceMaxMs = start
        }

        SliderRow(
            title = "Максимальная скорость удаления",
            valueText = "${KeyboardSettings.backspaceMaxMs} мс",
            value = KeyboardSettings.backspaceMaxMs.toFloat(),
            range = 10f..200f,
            steps = 18
        ) { raw ->
            val max = ((raw / 10f).roundToInt()) * 10
            // Потолок не может быть медленнее стартовой скорости.
            KeyboardSettings.backspaceMaxMs = max.coerceAtMost(KeyboardSettings.backspaceStartMs)
        }
    }
}

@Composable
private fun SoundSection() {
    val context = LocalContext.current
    SectionCard("Звук и вибрация") {
        SliderRow(
            title = "Длительность вибрации",
            valueText = if (KeyboardSettings.vibrationMs == 0) "выключено" else "${KeyboardSettings.vibrationMs} мс",
            value = KeyboardSettings.vibrationMs.toFloat(),
            range = 0f..60f,
            steps = 59
        ) { KeyboardSettings.vibrationMs = it.roundToInt() }

        SwitchRow(
            title = "Звук нажатия клавиш",
            checked = KeyboardSettings.keySound,
            onChange = { KeyboardSettings.keySound = it }
        )

        OutlinedButton(onClick = { Haptics.tick(context) }) {
            Text("Проверить отклик")
        }
    }
}

@Composable
private fun ToolbarSection(config: ToolbarConfig) {
    val colors = MaterialTheme.colorScheme
    SectionCard("Панель инструментов") {
        Text(
            text = "Порядок и видимость кнопок",
            fontSize = 13.sp,
            color = colors.onSurface.copy(alpha = 0.7f)
        )
        config.order.forEachIndexed { index, button ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(colors.surfaceVariant)
                    .padding(horizontal = 8.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = button.settingsIcon(),
                    contentDescription = null,
                    tint = colors.onSurface,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = button.title,
                    modifier = Modifier.weight(1f),
                    fontSize = 14.sp,
                    color = colors.onSurface
                )
                TextButton(
                    onClick = { config.moveUp(button) },
                    enabled = index > 0
                ) { Text("▲") }
                TextButton(
                    onClick = { config.moveDown(button) },
                    enabled = index < config.order.lastIndex
                ) { Text("▼") }
                Switch(
                    checked = button !in config.hidden,
                    enabled = button != ToolbarButton.SETTINGS,
                    onCheckedChange = { config.toggleVisible(button) }
                )
            }
        }
    }
}

// ---------- Элементы ----------

@Composable
private fun SliderRow(
    title: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    steps: Int,
    onChange: (Float) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = title,
                modifier = Modifier.weight(1f),
                fontSize = 14.sp,
                color = colors.onSurface
            )
            Text(
                text = valueText,
                fontSize = 13.sp,
                color = colors.onSurface.copy(alpha = 0.7f)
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

@Composable
private fun SwitchRow(
    title: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            modifier = Modifier.weight(1f),
            fontSize = 14.sp,
            color = MaterialTheme.colorScheme.onSurface
        )
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

private fun ToolbarButton.settingsIcon(): ImageVector = when (this) {
    ToolbarButton.CLIPBOARD -> Icons.Rounded.ContentPaste
    ToolbarButton.EDITOR -> Icons.Rounded.Edit
    ToolbarButton.TRANSLATOR -> Icons.Rounded.Translate
    ToolbarButton.EMOJI -> Icons.Rounded.EmojiEmotions
    ToolbarButton.SETTINGS -> Icons.Rounded.Settings
}
