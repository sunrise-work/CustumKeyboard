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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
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
import com.privatekeyboard.suggest.SnippetsStore
import com.privatekeyboard.suggest.SuggestionController
import com.privatekeyboard.toolbar.ToolbarButton
import com.privatekeyboard.toolbar.ToolbarConfig
import com.privatekeyboard.translator.TranslatorController
import com.privatekeyboard.ui.components.ClipboardPanel
import com.privatekeyboard.ui.components.EDITOR_STRIP_HEIGHT
import com.privatekeyboard.ui.components.EditorPanel
import com.privatekeyboard.ui.components.EmojiPanel
import com.privatekeyboard.ui.components.KeyboardGrid
import com.privatekeyboard.ui.components.KeyboardToolbar
import com.privatekeyboard.ui.components.SUGGESTION_BAR_HEIGHT
import com.privatekeyboard.ui.components.SuggestionBar
import com.privatekeyboard.ui.components.TRANSLATOR_STRIP_HEIGHT
import com.privatekeyboard.ui.components.TranslatorPanel
import com.privatekeyboard.ui.theme.KeyboardTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Коэффициент высоты клавиш без ряда цифр: клавиатура становится компактнее. */
private const val COMPACT_FACTOR = 0.8f

/**
 * Корень клавиатуры. Сверху вниз: панель инструментов, полоса переводчика (если открыт),
 * полоса редактора (если включена), полоса подсказок, основная область, отступ снизу.
 *
 * Основная область — сетка букв, панель эмодзи или панель буфера обмена.
 * Эмодзи открывается кнопкой 😊
