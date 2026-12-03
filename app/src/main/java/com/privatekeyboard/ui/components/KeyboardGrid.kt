package com.privatekeyboard.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.LayoutCoordinates
import com.privatekeyboard.keyboard.KeyAction
import com.privatekeyboard.keyboard.KeyModel
import com.privatekeyboard.keyboard.KeyboardGestures
import com.privatekeyboard.keyboard.KeyboardLayouts
import com.privatekeyboard.keyboard.KeyboardMode
import com.privatekeyboard.keyboard.KeyboardState
import com.privatekeyboard.keyboard.ShiftState
import com.privatekeyboard.settings.KeyboardSettings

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

/**
 * Сетка клавиш: цифровой ряд (по настройке), буквенные ряды, нижний ряд.
 *
 * gesturesEnabled = false отключает свайпы пробела и Backspace (режим переводчика).
 * onKeyPressed вызывается на каждое нажатие для вибрации и звука.
 */
@Composable
fun KeyboardGrid(
    state: KeyboardState,
    gestures: KeyboardGestures,
    onText: (String) -> Unit,
    onBackspace: () -> Unit,
    onEnter: () -> Unit,
    onSpace: () -> Unit,
    onKeyPressed: () -> Unit,
    gesturesEnabled: Boolean = true
) {
    val holdSlide = remember { HoldSlideSession() }
    var popupModel by remember { mutableStateOf<KeyModel?>(null) }
    var popupAnchor by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var previewModel by remember { mutableStateOf<KeyModel?>(null) }
    var previewAnchor by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var flickText by remember { mutableStateOf<String?>(null) }
    var flickAnchor by remember { mutableStateOf<LayoutCoordinates?>(null) }

    val rows = KeyboardLayouts.rows(state.language, state.mode)
    val bottom = KeyboardLayouts.bottomRow(state.language, state.mode)
    val digits = KeyboardLayouts.digits().map { it.copy(popups = DIGIT_HINTS[it.label].orEmpty()) }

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
     * - Палец сдвинули и он над вариантом: вставляем вариант, меню закрываем.
     * - Палец сдвинули за пределы меню: отмена, меню закрываем.
     * - Палец не двигали: меню остаётся, его можно выбрать тапом.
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

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            if (KeyboardSettings.showNumberRow) {
                Row(modifier = Modifier.fillMaxWidth().weight(1f)) {
                    digits.forEach { model ->
                        KeyButton(
                            model = model,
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
                            isActive = model.action == KeyAction.Shift && state.shift != ShiftState.OFF,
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

            Row(modifier = Modifier.fillMaxWidth().weight(1f)) {
                bottom.forEach { model ->
                    val isSpace = model.action == KeyAction.Space
                    val isDelete = model.action == KeyAction.Backspace
                    val swipeEnabled = gesturesEnabled && (isSpace || isDelete)

                    KeyButton(
                        model = model,
                        onTap = { handle(model) },
                        onPreviewStart = showPreview,
                        onPreviewEnd = hidePreview,
                        onFlickChange = onFlickChange,
                        onFlickCommit = onFlickCommit,
                        onDragStart = when {
                            !swipeEnabled -> null
                            isSpace -> gestures::onSpaceDragStart
                            else -> gestures::onBackspaceDragStart
                        },
                        onDrag = when {
                            !swipeEnabled -> null
                            isSpace -> gestures::onSpaceDrag
                            else -> gestures::onBackspaceDrag
                        },
                        onDragEnd = when {
                            !swipeEnabled -> null
                            isSpace -> gestures::onSpaceDragEnd
                            else -> gestures::onBackspaceDragEnd
                        }
                    )
                }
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
