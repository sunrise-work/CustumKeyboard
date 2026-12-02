package com.privatekeyboard.ime

import android.content.ClipboardManager
import android.content.Intent
import android.inputmethodservice.InputMethodService
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.privatekeyboard.clipboard.ClipboardHistory
import com.privatekeyboard.clipboard.currentText
import com.privatekeyboard.keyboard.KeyboardState
import com.privatekeyboard.keyboard.SmartInput
import com.privatekeyboard.settings.KeyboardSettings
import com.privatekeyboard.settings.SettingsActivity
import com.privatekeyboard.suggest.SuggestionController
import com.privatekeyboard.suggest.WordEngine
import com.privatekeyboard.toolbar.ToolbarConfig

class CustomKeyboardService : InputMethodService() {

    private var lifecycleOwner: ComposeLifecycleOwner? = null

    private lateinit var clipboardManager: ClipboardManager
    private lateinit var clipboardHistory: ClipboardHistory
    private lateinit var toolbarConfig: ToolbarConfig
    private lateinit var keyboardState: KeyboardState
    private lateinit var suggestions: SuggestionController
    private lateinit var smartInput: SmartInput

    private val clipListener = ClipboardManager.OnPrimaryClipChangedListener {
        clipboardManager.currentText()?.let { clipboardHistory.add(it) }
    }

    override fun onCreate() {
        super.onCreate()
        KeyboardSettings.init(this)
        lifecycleOwner = ComposeLifecycleOwner().also { it.onCreate() }

        clipboardManager = getSystemService(ClipboardManager::class.java)
        clipboardHistory = ClipboardHistory(this)
        toolbarConfig = ToolbarConfig(this)

        val engine = WordEngine(this)
        keyboardState = KeyboardState()
        val connection: () -> InputConnection? = { currentInputConnection }
        suggestions = SuggestionController(engine, connection, keyboardState)
        smartInput = SmartInput(
            connection = connection,
            editorInfo = { currentInputEditorInfo },
            state = keyboardState,
            suggestions = suggestions
        )

        clipboardManager.addPrimaryClipChangedListener(clipListener)
    }

    override fun onEvaluateFullscreenMode(): Boolean {
        return false
    }

    override fun onCreateInputView(): View {
        val owner = requireNotNull(lifecycleOwner) { "LifecycleOwner не инициализирован" }

        window?.window?.decorView?.let { decor ->
            decor.setViewTreeLifecycleOwner(owner)
            decor.setViewTreeViewModelStoreOwner(owner)
            decor.setViewTreeSavedStateRegistryOwner(owner)
        }

        return ComposeView(this).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setViewTreeLifecycleOwner(owner)
            setViewTreeViewModelStoreOwner(owner)
            setViewTreeSavedStateRegistryOwner(owner)
            setContent {
                KeyboardRoot(
                    state = keyboardState,
                    smartInput = smartInput,
                    suggestions = suggestions,
                    connectionProvider = { currentInputConnection },
                    clipboardManager = clipboardManager,
                    clipboardHistory = clipboardHistory,
                    toolbarConfig = toolbarConfig,
                    onOpenSettings = { openSettings() }
                )
            }
        }
    }

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        toolbarConfig.reload()
        keyboardState.closePanel()
        smartInput.syncAfterChange()
        lifecycleOwner?.onResume()
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        super.onFinishInputView(finishingInput)
        lifecycleOwner?.onPause()
    }

    override fun onUpdateSelection(
        oldSelStart: Int,
        oldSelEnd: Int,
        newSelStart: Int,
        newSelEnd: Int,
        candidatesStart: Int,
        candidatesEnd: Int
    ) {
        super.onUpdateSelection(
            oldSelStart, oldSelEnd, newSelStart, newSelEnd, candidatesStart, candidatesEnd
        )
        if (::suggestions.isInitialized) suggestions.refresh()
    }

    override fun onDestroy() {
        clipboardManager.removePrimaryClipChangedListener(clipListener)
        lifecycleOwner?.onDestroy()
        lifecycleOwner = null
        super.onDestroy()
    }

    private fun openSettings() {
        requestHideSelf(0)
        startActivity(
            Intent(this, SettingsActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }
}
