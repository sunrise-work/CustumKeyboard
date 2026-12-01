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

/**
 * Сетка клавиш: цифровой ряд, буквенные ряды, нижний ряд с пробелом и Backspace.
 *
 * gesturesEnabled = false отключает свайпы пробела и Backspace. Нужно в режиме
 * переводчика: свайпы работают с полем приложения, а не с буфером переводчика.
 */
@Composable
fun KeyboardGrid(
    state: KeyboardState,
    gestures: KeyboardGestures,
    onText: (String) -> Unit,
    onBackspace: () -> Unit,
    onEnter: () -> Unit,
    onSpace: () -> Unit,
    gesturesEnabled: Boolean = true
) {
    var popupModel by remember { mutableStateOf<KeyModel?>(null) }
    var popupAnchor by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var previewModel by remember { mutableStateOf<KeyModel?>(null) }
    var previewAnchor by remember { mutableStateOf<LayoutCoordinates?>(null) }

    val rows = KeyboardLayouts.rows(state.language, state.mode)
    val bottom = KeyboardLayouts.bottomRow(state.language, state.mode)

    fun handle(model: KeyModel) {
        when (val action = model.action) {
            is KeyAction.Text -> {
                onText(state.applyCase(action.value))
                state.consumeOneShotShift()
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
    }

    val hidePreview: () -> Unit = {
        previewModel = null
        previewAnchor = null
    }

    val showPreview: (KeyModel, LayoutCoordinates) -> Unit = { m, c ->
        if (popupModel == null) {
            previewModel = m
            previewAnchor = c
        }
    }

    val openPopup: (KeyModel, LayoutCoordinates) -> Unit = { m, c ->
        hidePreview()
        popupModel = m
        popupAnchor = c
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(modifier = Modifier.fillMaxWidth().weight(1f)) {
                KeyboardLayouts.digits().forEach { model ->
                    KeyButton(
                        model = model,
                        onTap = { handle(model) },
                        onPreviewStart = showPreview,
                        onPreviewEnd = hidePreview
                    )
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
                            onPreviewEnd = hidePreview
                        )
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth().weight(1f)) {
                bottom.forEach { model ->
                    val isSpace = model.action == KeyAction.Space
                    val isDelete = model.action == KeyAction.Backspace

                    val dragStart: ((Float) -> Unit)? = when {
                        !gesturesEnabled -> null
                        isSpace -> gestures::onSpaceDragStart
                        isDelete -> gestures::onBackspaceDragStart
                        else -> null
                    }
                    val drag: ((Float) -> Unit)? = when {
                        !gesturesEnabled -> null
                        isSpace -> gestures::onSpaceDrag
                        isDelete -> gestures::onBackspaceDrag
                        else -> null
                    }
                    val dragEnd: (() -> Unit)? = when {
                        !gesturesEnabled -> null
                        isSpace -> gestures::onSpaceDragEnd
                        isDelete -> gestures::onBackspaceDragEnd
                        else -> null
                    }

                    KeyButton(
                        model = model,
                        onTap = { handle(model) },
                        onDragStart = dragStart,
                        onDrag = drag,
                        onDragEnd = dragEnd
                    )
                }
            }
        }
    }

    // Бабл-предпросмотр показывается только пока нет открытого меню доп. символов.
    val preview = previewModel
    val pAnchor = previewAnchor
    if (preview != null && pAnchor != null && popupModel == null) {
        KeyPreviewBubble(
            text = state.applyCase(preview.label),
            anchor = pAnchor
        )
    }

    val current = popupModel
    val anchor = popupAnchor
    if (current != null && anchor != null && current.popups.isNotEmpty()) {
        KeyPopup(
            options = current.popups,
            anchor = anchor,
            onSelect = { chosen ->
                onText(state.applyCase(chosen))
                popupModel = null
                popupAnchor = null
            },
            onDismiss = {
                popupModel = null
                popupAnchor = null
            }
        )
    }
}
