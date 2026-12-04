package com.privatekeyboard.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionOnScreen
import androidx.compose.ui.unit.dp
import com.privatekeyboard.keyboard.KeyAction
import com.privatekeyboard.keyboard.KeyModel
import com.privatekeyboard.keyboard.KeyboardGestures
import com.privatekeyboard.keyboard.KeyboardLayouts
import com.privatekeyboard.keyboard.KeyboardMode
import com.privatekeyboard.keyboard.KeyboardState
import com.privatekeyboard.keyboard.ShiftState
import com.privatekeyboard.settings.KeyboardSettings
import com.privatekeyboard.suggest.LetterKey
import com.privatekeyboard.suggest.SuggestionController
import com.privatekeyboard.suggest.SwipeTrail
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Дополнительные символы для цифр. Открываются долгим нажатием или смахиванием вверх. */
private val DIGIT_HINTS: Map<String, List<String>> = mapOf(
    "1" to listOf("!"),
    "2" to listOf("@"),
    "3" to listOf("#"),
    "4" to listOf("\$"),
    "5" to listOf("%"),
    "6" to listOf("^"),
    "7" to listOf("&"),
    "8" to listOf("*"),
    "9" to listOf("("),
    "0" to listOf(")")
)

/** Состояние жестов сетки: позиции букв на экране, траектория свайпа, затухание шлейфа. */
private class SwipeSession {
    val centers = HashMap<Char, Offset>()
    val path = ArrayList<Offset>()
    var keyWidthPx = 0f
    var fade: Job? = null
}

/** Буквы текущей раскладки, для которых известны позиции на экране. */
private fun letterKeys(rows: List<List<KeyModel>>, session: SwipeSession): List<LetterKey> =
    rows.flatten().mapNotNull { model ->
        val ch = model.label.firstOrNull() ?: return@mapNotNull null
        if (model.action !is KeyAction.Text || !ch.isLetter()) return@mapNotNull null
        session.centers[ch]?.let { LetterKey(ch, it) }
    }

/**
 * Сетка клавиш: цифровой ряд (по настройке), буквенные ряды, нижний ряд.
 *
 * При активном Shift (одиночном или CapsLock) надписи букв на клавишах выводятся
 * заглавными. Символы при нажатии по-прежнему приходят из state.applyCase.
 *
 * Свайп-ввод: сдвиг по букве рисует шлейф поверх сетки. При отпускании
 * лучшее слово вставляется, альтернативы показываются в полосе подсказок.
 * gesturesEnabled = false отключает свайпы (режим переводчика).
 */
@Composable
fun KeyboardGrid(
    state: KeyboardState,
    gestures: KeyboardGestures,
    suggestions: SuggestionController,
    onText: (String) -> Unit,
    onBackspace: () -> Unit,
    onEnter: () -> Unit,
    onSpace: () -> Unit,
    onKeyPressed: () -> Unit,
    gesturesEnabled: Boolean = true,
    onOpenEmoji: () -> Unit = {}
) {
    val holdSlide = remember { HoldSlideSession() }
    val session = remember { SwipeSession() }
    val trail = remember { SwipeTrail(maxPoints = 60) }
    val scope = rememberCoroutineScope()
    val accent = MaterialTheme.colorScheme.primary
    var gridOrigin by remember { mutableStateOf(Offset.Zero) }

    var popupModel by remember { mutableStateOf<KeyModel?>(null) }
    var popupAnchor by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var previewModel by remember { mutableStateOf<KeyModel?>(null) }
    var previewAnchor by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var flickText by remember { mutableStateOf<String?>(null) }
    var flickAnchor by remember { mutableStateOf<LayoutCoordinates?>(null) }

    val rows = KeyboardLayouts.rows(state.language, state.mode)
    val bottom = KeyboardLayouts.bottomRow(state.language, state.mode)
    val digits = KeyboardLayouts.digits().map { it.copy(popups = DIGIT_HINTS[it.label].orEmpty()) }
    val swipeEnabled = gesturesEnabled &&
        KeyboardSettings.swipeTypingEnabled &&
        state.mode == KeyboardMode.LETTERS
    val upperCase = state.shift != ShiftState.OFF

    /** Надпись клавиши с учётом регистра. Только для букв; знаки и цифры не меняются. */
    fun captionOf(model: KeyModel): String {
        val label = model.label
        return if (upperCase && model.action is KeyAction.Text && label.length == 1 && label[0].isLetter()) {
            label.uppercase()
        } else {
            label
        }
    }

    fun handle(model: KeyModel) {
        when (val action = model.action) {
            is KeyAction.Text -> {
                val value = state.applyCase(action.value)
                state.consumeOneShotShift()
                onText(value)
            }
            KeyAction.Shift -> state.onShiftPressed()
            KeyAction.Backspace -> onBackspace()
            KeyAction.Enter -> onEnter()
            KeyAction.Space -> onSpace()
            KeyAction.SwitchToSymbols -> state.switchMode(KeyboardMode.SYMBOLS)
            KeyAction.SwitchToLetters -> state.switchMode(KeyboardMode.LETTERS)
            KeyAction.SwitchLanguage -> state.toggleLanguage()
            KeyAction.Emoji -> onOpenEmoji()
            KeyAction.Spacer -> Unit
        }
        onKeyPressed()
    }

    val hidePreview: () -> Unit = {
        previewModel = null
        previewAnchor = null
    }

    val showPreview: (KeyModel, LayoutCoordinates) -> Unit = { model, coords ->
        if (popupModel == null) {
            previewModel = model
            previewAnchor = coords
        }
    }

    val closePopup: () -> Unit = {
        holdSlide.close()
        popupModel = null
        popupAnchor = null
    }

    val commitChoice: (String) -> Unit = { value ->
        val text = state.applyCase(value)
        state.consumeOneShotShift()
        onText(text)
        onKeyPressed()
    }

    val openPopup: (KeyModel, LayoutCoordinates) -> Unit = { model, coords ->
        hidePreview()
        popupModel = model
        popupAnchor = coords
        holdSlide.open(model.popups)
    }

    /**
     * Палец отпущен после удержания.
     * - Палец сдвинули и он над вариантом: вариант вставляется, меню закрывается.
     * - Палец сдвинули за пределы меню: отмена.
     * - Палец не двигали: меню остаётся, выбор тапом.
     */
    val onHoldRelease: () -> Unit = {
        val chosen = holdSlide.selectedOnRelease()
        when {
            chosen != null -> {
                closePopup()
                commitChoice(chosen)
            }
            holdSlide.moved -> closePopup()
            else -> Unit
        }
    }

    val onFlickChange: (KeyModel, LayoutCoordinates, Boolean) -> Unit = { model, coords, active ->
        if (active) {
            flickText = model.popups.firstOrNull()
            flickAnchor = coords
        } else {
            flickText = null
            flickAnchor = null
        }
    }

    val onFlickCommit: (String) -> Unit = { value -> commitChoice(value) }

    /** Запоминает центр буквенной клавиши на экране и ширину клавиши. */
    fun registerKey(model: KeyModel, coords: LayoutCoordinates) {
        val ch = model.label.firstOrNull() ?: return
        if (model.action !is KeyAction.Text || !ch.isLetter()) return
        val size = coords.size
        session.centers[ch] = coords.positionOnScreen() + Offset(size.width / 2f, size.height / 2f)
        session.keyWidthPx = size.width.toFloat()
    }

    val onSwipeStart: (Offset) -> Unit = { point ->
        session.fade?.cancel()
        trail.clear()
        session.path.clear()
        session.path.add(point)
        trail.add(point)
    }

    val onSwipeMove: (Offset) -> Unit = { point ->
        session.path.add(point)
        trail.add(point)
    }

    val onSwipeEnd: () -> Unit = {
        val result = suggestions.swipe.match(
            path = session.path.toList(),
            keys = letterKeys(rows, session),
            keyDiameterPx = session.keyWidthPx,
            lang = state.language
        )
        val committed = suggestions.commitSwipe(result, capitalize = state.shift != ShiftState.OFF)
        if (committed) {
            state.consumeOneShotShift()
            onKeyPressed()
        }
        session.path.clear()
        session.fade?.cancel()
        session.fade = scope.launch {
            while (trail.points.isNotEmpty()) {
                delay(24)
                repeat(2) {
                    if (trail.points.isNotEmpty()) trail.points.removeAt(0)
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned { gridOrigin = it.positionOnScreen() }
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            if (KeyboardSettings.showNumberRow) {
                Row(modifier = Modifier.fillMaxWidth().weight(1f)) {
                    digits.forEach { model ->
                        KeyButton(
                            model = model,
                            caption = model.label,
                            onTap = { handle(model) },
                            onLongPress = openPopup,
                            onPreviewStart = showPreview,
                            onPreviewEnd = hidePreview,
                            onFlickChange = onFlickChange,
                            onFlickCommit = onFlickCommit,
                            holdSlide = holdSlide,
                            onHoldRelease = onHoldRelease
                        )
                    }
                }
            }

            rows.forEach { row ->
                Row(modifier = Modifier.fillMaxWidth().weight(1f)) {
                    row.forEach { model ->
                        KeyButton(
                            model = model,
                            caption = captionOf(model),
                            isActive = model.action == KeyAction.Shift && state.shift != ShiftState.OFF,
                            onTap = { handle(model) },
                            onLongPress = openPopup,
                            onPreviewStart = showPreview,
                            onPreviewEnd = hidePreview,
                            onFlickChange = onFlickChange,
                            onFlickCommit = onFlickCommit,
                            holdSlide = holdSlide,
                            onHoldRelease = onHoldRelease,
                            onPositioned = { coords -> registerKey(model, coords) },
                            onSwipeStart = if (swipeEnabled) onSwipeStart else null,
                            onSwipeMove = if (swipeEnabled) onSwipeMove else null,
                            onSwipeEnd = if (swipeEnabled) onSwipeEnd else null
                        )
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth().weight(1f)) {
                bottom.forEach { model ->
                    val isSpace = model.action == KeyAction.Space
                    val isDelete = model.action == KeyAction.Backspace
                    val swipeOnBottom = gesturesEnabled && (isSpace || isDelete)

                    KeyButton(
                        model = model,
                        caption = model.label,
                        onTap = { handle(model) },
                        onPreviewStart = showPreview,
                        onPreviewEnd = hidePreview,
                        onFlickChange = onFlickChange,
                        onFlickCommit = onFlickCommit,
                        onDragStart = when {
                            !swipeOnBottom -> null
                            isSpace -> gestures::onSpaceDragStart
                            else -> gestures::onBackspaceDragStart
                        },
                        onDrag = when {
                            !swipeOnBottom -> null
                            isSpace -> gestures::onSpaceDrag
                            else -> gestures::onBackspaceDrag
                        },
                        onDragEnd = when {
                            !swipeOnBottom -> null
                            isSpace -> gestures::onSpaceDragEnd
                            else -> gestures::onBackspaceDragEnd
                        }
                    )
                }
            }
        }

        // Шлейф свайп-ввода поверх клавиш. Не перехватывает касания.
        Canvas(modifier = Modifier.fillMaxSize()) {
            val points = trail.points
            if (points.size < 2) return@Canvas
            val origin = gridOrigin
            val total = points.size.toFloat()
            for (i in 1 until points.size) {
                val t = i / total
                drawLine(
                    color = accent.copy(alpha = 0.15f + 0.55f * t),
                    start = points[i - 1] - origin,
                    end = points[i] - origin,
                    strokeWidth = (2.dp + 6.dp * t).toPx(),
                    cap = StrokeCap.Round
                )
            }
        }
    }

    // Бабл: сначала смахивание (доп. символ), затем обычный предпросмотр.
    // Пока открыто меню доп. символов, бабл не показывается.
    val flick = flickText
    val flickPos = flickAnchor
    val preview = previewModel
    val previewPos = previewAnchor
    if (popupModel == null) {
        if (flick != null && flickPos != null) {
            KeyPreviewBubble(text = flick, anchor = flickPos)
        } else if (preview != null && previewPos != null) {
            KeyPreviewBubble(
                text = state.applyCase(preview.label),
                anchor = previewPos
            )
        }
    }

    val current = popupModel
    val anchor = popupAnchor
    if (current != null && anchor != null && holdSlide.isOpen) {
        KeyPopup(
            options = current.popups,
            anchor = anchor,
            session = holdSlide,
            onSelect = { chosen ->
                closePopup()
                commitChoice(chosen)
            },
            onDismiss = closePopup
        )
    }
}
