package com.privatekeyboard.ime

import android.content.ClipboardManager
import android.view.inputmethod.InputConnection
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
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
import com.privatekeyboard.settings.decodeWallpaper
import com.privatekeyboard.suggest.SuggestionController
import com.privatekeyboard.toolbar.ToolbarButton
import com.privatekeyboard.toolbar.ToolbarConfig
import com.privatekeyboard.translator.TranslatorController
import com.privatekeyboard.translator.TranslatorInput
import com.privatekeyboard.ui.components.ClipboardPanel
import com.privatekeyboard.ui.components.EDITOR_STRIP_HEIGHT
import com.privatekeyboard.ui.components.EditorPanel
import com.privatekeyboard.ui.components.KeyboardGrid
import com.privatekeyboard.ui.components.KeyboardToolbar
import com.privatekeyboard.ui.components.SUGGESTION_BAR_HEIGHT
import com.privatekeyboard.ui.components.SuggestionBar
import com.privatekeyboard.ui.components.TranslatorPanel
import com.privatekeyboard.ui.theme.KeyboardTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Высота блока переводчика над сеткой клавиш. */
private val TRANSLATOR_PANEL_HEIGHT: Dp = 240.dp

/** Коэффициент высоты клавиш без ряда цифр: клавиатура становится компактнее. */
private const val COMPACT_FACTOR = 0.8f

/**
 * Корень клавиатуры. Сверху вниз: панель инструментов, переводчик (если открыт),
 * полоса редактора (если включена), полоса подсказок, сетка клавиш, отступ снизу.
 *
 * Полоса редактора включается кнопкой карандаша и остаётся на месте, пока её не выключат.
 * Во время работы переводчика полоса скрывается, но её состояние сохраняется.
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

    // Обои перечитываются при каждом изменении wallpaperRevision (установка или сброс).
    val wallpaperRevision = KeyboardSettings.wallpaperRevision
    val wallpaper: ImageBitmap? by produceState<ImageBitmap?>(null, wallpaperRevision) {
        value = withContext(Dispatchers.IO) { decodeWallpaper(context) }
    }

    val translatorOpen = state.panel == KeyboardPanel.TRANSLATOR
    val stripVisible = state.isEditorBarVisible && !translatorOpen
    val barVisible = !translatorOpen &&
        state.panel == KeyboardPanel.KEYS &&
        KeyboardSettings.suggestionsEnabled

    val navBottom: Dp = with(density) { WindowInsets.navigationBars.getBottom(this).toDp() }
    val bottomInset: Dp = navBottom + KeyboardSettings.bottomPaddingDp.dp

    val keysHeight: Dp = if (KeyboardSettings.showNumberRow) {
        KeyboardSettings.keyHeightDp.dp
    } else {
        (KeyboardSettings.keyHeightDp * COMPACT_FACTOR).dp
    }

    val totalHeight: Dp = keysHeight +
        (if (translatorOpen) TRANSLATOR_PANEL_HEIGHT else 0.dp) +
        (if (stripVisible) EDITOR_STRIP_HEIGHT else 0.dp) +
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

    KeyboardTheme(mode = KeyboardSettings.themeMode) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(totalHeight)
                .background(MaterialTheme.colorScheme.background)
        ) {
            wallpaper?.let { bitmap ->
                Image(
                    bitmap = bitmap,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = KeyboardSettings.wallpaperDimPct / 100f))
                )
            }

            Column(modifier = Modifier.fillMaxSize()) {
                KeyboardToolbar(
                    config = toolbarConfig,
                    activePanel = state.panel,
                    editorBarVisible = state.isEditorBarVisible,
                    onButton = { button ->
                        when (button) {
                            ToolbarButton.SETTINGS -> onOpenSettings()
                            ToolbarButton.EDITOR -> state.toggleEditorBar()
                            else -> state.togglePanel(button.panel)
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

                if (stripVisible) {
                    EditorPanel(
                        editor = editor,
                        modifier = Modifier.fillMaxWidth()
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
                            suggestions = suggestions,
                            onText = keyText,
                            onBackspace = keyBackspace,
                            onEnter = keyEnter,
                            onSpace = keySpace,
                            onKeyPressed = keyPressed,
                            gesturesEnabled = false
                        )
                    } else {
                        when (state.panel) {
                            KeyboardPanel.KEYS, KeyboardPanel.EDITOR -> KeyboardGrid(
                                state = state,
                                gestures = gestures,
                                suggestions = suggestions,
                                onText = keyText,
                                onBackspace = keyBackspace,
                                onEnter = keyEnter,
                                onSpace = keySpace,
                                onKeyPressed = keyPressed,
                                gesturesEnabled = true
                            )
                            KeyboardPanel.CLIPBOARD -> ClipboardPanel(
                                history = clipboardHistory,
                                onInsert = { text ->
                                    smartInput.commitText(text)
                                    state.closePanel()
                                }
                            )
                            // Переводчик показывается в верхнем блоке выше.
                            KeyboardPanel.TRANSLATOR -> Unit
                            // Настройки открываются через Activity.
                            KeyboardPanel.TOOLBAR_CONFIG -> Unit
                        }
                    }
                }

                Spacer(modifier = Modifier.height(bottomInset))
            }
        }
    }
}
