package com.privatekeyboard.ime

import android.content.ClipboardManager
import android.view.inputmethod.InputConnection
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.privatekeyboard.clipboard.ClipboardHistory
import com.privatekeyboard.editor.TextEditorController
import com.privatekeyboard.keyboard.KeyboardGestures
import com.privatekeyboard.keyboard.KeyboardPanel
import com.privatekeyboard.keyboard.KeyboardState
import com.privatekeyboard.keyboard.SmartInput
import com.privatekeyboard.settings.Haptics
import com.privatekeyboard.settings.KeyboardSettings
import com.privatekeyboard.suggest.SuggestionController
import com.privatekeyboard.toolbar.ToolbarButton
import com.privatekeyboard.toolbar.ToolbarConfig
import com.privatekeyboard.translator.TranslatorController
import com.privatekeyboard.translator.TranslatorInput
import com.privatekeyboard.ui.components.ClipboardPanel
import com.privatekeyboard.ui.components.EditorPanel
import com.privatekeyboard.ui.components.KeyboardGrid
import com.privatekeyboard.ui.components.KeyboardToolbar
import com.privatekeyboard.ui.components.SUGGESTION_BAR_HEIGHT
import com.privatekeyboard.ui.components.SuggestionBar
import com.privatekeyboard.ui.components.TranslatorPanel
import com.privatekeyboard.ui.theme.KeyboardTheme

/** Высота блока переводчика над сеткой клавиш. */
private val TRANSLATOR_PANEL_HEIGHT: Dp = 240.dp

/**
 * Корень клавиатуры. Компоновка сверху вниз: панель инструментов (44 dp),
 * переводчик (только когда открыт), полоса подсказок (36 dp), сетка клавиш,
 * отступ снизу.
 *
 * Высота окна считается явно: keyHeightDp + полоса + переводчик + отступ снизу.
 * Сетка занимает остаток через weight, поэтому пустых зазоров не остаётся.
 *
 * Отступ снизу = высота навигационной панели из WindowInsets + bottomPaddingDp.
 * Если в IME-окне системные insets недоступны, остаётся только bottomPaddingDp.
 */
@Composable
fun KeyboardRoot(
    state: KeyboardState,
    smartInput: SmartInput,
    suggestions: SuggestionController,
    connectionProvider: () -> InputConnection?,
    clipboardManager: ClipboardManager,
    clipboardHistory: ClipboardHistory,
    toolbarConfig: ToolbarConfig,
    onOpenSettings: () -> Unit
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val editor = remember { TextEditorController(connectionProvider, clipboardManager) }
    val gestures = remember { KeyboardGestures(editor, connectionProvider) }
    val translator = remember { TranslatorController() }
    val translatorInput = remember { TranslatorInput() }

    DisposableEffect(Unit) {
        onDispose { translator.close() }
    }

    val translatorOpen = state.panel == KeyboardPanel.TRANSLATOR
    val barVisible = !translatorOpen &&
        state.panel == KeyboardPanel.KEYS &&
        KeyboardSettings.suggestionsEnabled

    val navBottom: Dp = with(density) { WindowInsets.navigationBars.getBottom(this).toDp() }
    val bottomInset: Dp = navBottom + KeyboardSettings.bottomPaddingDp.dp

    val totalHeight: Dp = KeyboardSettings.keyHeightDp.dp +
        (if (translatorOpen) TRANSLATOR_PANEL_HEIGHT else 0.dp) +
        (if (barVisible) SUGGESTION_BAR_HEIGHT else 0.dp) +
        bottomInset

    // Пока открыт переводчик, клавиши пишут в его буфер, а не в поле приложения.
    val keyText: (String) -> Unit = { text ->
        if (translatorOpen) translatorInput.append(text) else smartInput.commitText(text)
    }
    val keyBackspace: () -> Unit = {
        if (translatorOpen) translatorInput.backspace() else smartInput.backspace()
    }
    val keyEnter: () -> Unit = {
        if (translatorOpen) translatorInput.append("\n") else smartInput.enter()
    }
    val keySpace: () -> Unit = {
        if (translatorOpen) translatorInput.append(" ") else smartInput.space()
    }
    val keyPressed: () -> Unit = { Haptics.tick(context) }

    KeyboardTheme(
        mode = KeyboardSettings.themeMode,
        accent = Color(KeyboardSettings.accentArgb)
    ) {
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
                            smartInput.commitText(text)
                            translatorInput.clear()
                            state.closePanel()
                        },
                        onClose = { state.closePanel() }
                    )
                }

                if (barVisible) {
                    SuggestionBar(
                        items = suggestions.items,
                        primaryIndex = suggestions.primaryIndex,
                        punctuation = suggestions.punctuationMode,
                        onPick = { index ->
                            suggestions.pick(index)
                            smartInput.syncAfterChange()
                        }
                    )
                }

                Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
                    if (translatorOpen) {
                        KeyboardGrid(
                            state = state,
                            gestures = gestures,
                            onText = keyText,
                            onBackspace = keyBackspace,
                            onEnter = keyEnter,
                            onSpace = keySpace,
                            onKeyPressed = keyPressed,
                            gesturesEnabled = false
                        )
                    } else {
                        when (state.panel) {
                            KeyboardPanel.KEYS -> KeyboardGrid(
                                state = state,
                                gestures = gestures,
                                onText = keyText,
                                onBackspace = keyBackspace,
                                onEnter = keyEnter,
                                onSpace = keySpace,
                                onKeyPressed = keyPressed,
                                gesturesEnabled = true
                            )
                            KeyboardPanel.EDITOR -> EditorPanel(
                                editor = editor,
                                onExit = { state.closePanel() }
                            )
                            KeyboardPanel.CLIPBOARD -> ClipboardPanel(
                                history = clipboardHistory,
                                onInsert = { text ->
                                    smartInput.commitText(text)
                                    state.closePanel()
                                }
                            )
                            // Переводчик открывается через верхний блок выше.
                            KeyboardPanel.TRANSLATOR -> Unit
                            // Настройки открываются через Activity, не через панель.
                            KeyboardPanel.TOOLBAR_CONFIG -> Unit
                        }
                    }
                }

                Spacer(modifier = Modifier.height(bottomInset))
            }
        }
    }
}
