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
import com.privatekeyboard.ui.components.ClipboardPanel
import com.privatekeyboard.ui.components.EditorPanel
import com.privatekeyboard.ui.components.KeyboardGrid
import com.privatekeyboard.ui.components.KeyboardToolbar
import com.privatekeyboard.ui.components.TranslatorPanel
import com.privatekeyboard.ui.theme.KeyboardTheme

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

    DisposableEffect(Unit) {
        onDispose { translator.close() }
    }

    KeyboardTheme(mode = KeyboardSettings.themeMode) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(KeyboardSettings.keyHeightDp.dp),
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

                Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
                    when (state.panel) {
                        KeyboardPanel.KEYS -> KeyboardGrid(
                            state = state,
                            gestures = gestures,
                            onText = onText,
                            onBackspace = onBackspace,
                            onEnter = onEnter,
                            onSpace = onSpace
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
                        KeyboardPanel.TRANSLATOR -> TranslatorPanel(
                            controller = translator,
                            connectionProvider = connectionProvider,
                            onInsert = { text ->
                                onText(text)
                                state.closePanel()
                            }
                        )
                        KeyboardPanel.TOOLBAR_CONFIG -> state.closePanel()
                    }
                }
            }
        }
    }
}