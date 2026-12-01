package com.privatekeyboard.ime

import android.content.ClipboardManager
import android.view.inputmethod.InputConnection
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.privatekeyboard.clipboard.ClipboardHistory
import com.privatekeyboard.editor.TextEditorController
import com.privatekeyboard.keyboard.KeyboardGestures
import com.privatekeyboard.keyboard.KeyboardPanel
import com.privatekeyboard.keyboard.KeyboardState
import com.privatekeyboard.settings.KeyboardSettings
import com.privatekeyboard.toolbar.ToolbarButton
import com.privatekeyboard.toolbar.ToolbarConfig
import com.privatekeyboard.translator.TranslatorController
import com.privatekeyboard.translator.TranslatorInput
import com.privatekeyboard.ui.components.ClipboardPanel
import com.privatekeyboard.ui.components.EditorPanel
import com.privatekeyboard.ui.components.KeyboardGrid
import com.privatekeyboard.ui.components.KeyboardToolbar
import com.privatekeyboard.ui.components.TranslatorPanel
import com.privatekeyboard.ui.theme.KeyboardTheme

/** Высота блока переводчика над сеткой клавиш. */
private val TRANSLATOR_PANEL_HEIGHT: Dp = 240.dp

@Composable
fun KeyboardRoot(
    connectionProvider: () -> InputConnection?,
    clipboardManager: ClipboardManager,
    clipboardHistory: ClipboardHistory,
    toolbarConfig: ToolbarConfig,
    onText: (String) -> Unit,
    onBackspace: () -> Unit,
    onEnter: () -> Unit,
    onSpace: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val state = remember { KeyboardState() }
    val editor = remember { TextEditorController(connectionProvider, clipboardManager) }
    val gestures = remember { KeyboardGestures(editor, connectionProvider) }
    val translator = remember { TranslatorController() }
    val translatorInput = remember { TranslatorInput() }

    DisposableEffect(Unit) {
        onDispose { translator.close() }
    }

    val translatorOpen = state.panel == KeyboardPanel.TRANSLATOR
    val totalHeight: Dp = KeyboardSettings.keyHeightDp.dp +
        if (translatorOpen) TRANSLATOR_PANEL_HEIGHT else 0.dp

    // Пока открыт переводчик, клавиши пишут в его буфер, а не в поле приложения.
    val keyText: (String) -> Unit = { text ->
        if (translatorOpen) translatorInput.append(text) else onText(text)
    }
    val keyBackspace: () -> Unit = {
        if (translatorOpen) translatorInput.backspace() else onBackspace()
    }
    val keyEnter: () -> Unit = {
        if (translatorOpen) translatorInput.append("\n") else onEnter()
    }
    val keySpace: () -> Unit = {
        if (translatorOpen) translatorInput.append(" ") else onSpace()
    }

    KeyboardTheme(mode = KeyboardSettings.themeMode) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(totalHeight),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                KeyboardToolbar(
                    config = toolbarConfig,
                    activePanel = state.panel,
                    onButton = { button ->
                        if (button == ToolbarButton.SETTINGS) {
                            onOpenSettings()
                        } else {
                            state.togglePanel(button.panel)
                        }
                    }
                )

                if (translatorOpen) {
                    TranslatorPanel(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(TRANSLATOR_PANEL_HEIGHT),
                        controller = translator,
                        input = translatorInput,
                        connectionProvider = connectionProvider,
                        onInsertToChat = { text ->
                            onText(text)
                            translatorInput.clear()
                            state.closePanel()
                        },
                        onClose = { state.closePanel() }
                    )
                    Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
                        KeyboardGrid(
                            state = state,
                            gestures = gestures,
                            onText = keyText,
                            onBackspace = keyBackspace,
                            onEnter = keyEnter,
                            onSpace = keySpace,
                            gesturesEnabled = false
                        )
                    }
                } else {
                    Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
                        when (state.panel) {
                            KeyboardPanel.KEYS -> KeyboardGrid(
                                state = state,
                                gestures = gestures,
                                onText = keyText,
                                onBackspace = keyBackspace,
                                onEnter = keyEnter,
                                onSpace = keySpace,
                                gesturesEnabled = true
                            )
                            KeyboardPanel.EDITOR -> EditorPanel(
                                editor = editor,
                                onExit = { state.closePanel() }
                            )
                            KeyboardPanel.CLIPBOARD -> ClipboardPanel(
                                history = clipboardHistory,
                                onInsert = { text ->
                                    onText(text)
                                    state.closePanel()
                                }
                            )
                            // Открывается через Activity настроек, не через панель.
                            KeyboardPanel.TRANSLATOR -> Unit
                            KeyboardPanel.TOOLBAR_CONFIG -> Unit
                        }
                    }
                }
            }
        }
    }
}
