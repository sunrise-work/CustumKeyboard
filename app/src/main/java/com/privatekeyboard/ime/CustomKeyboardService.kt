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
import com.privatekeyboard.settings.Haptics
import com.privatekeyboard.settings.KeyboardSettings
import com.privatekeyboard.settings.SettingsActivity
import com.privatekeyboard.toolbar.ToolbarConfig

class CustomKeyboardService : InputMethodService() {

    private var lifecycleOwner: ComposeLifecycleOwner? = null
    private var composeView: ComposeView? = null

    private lateinit var clipboardManager: ClipboardManager
    private lateinit var clipboardHistory: ClipboardHistory
    private lateinit var toolbarConfig: ToolbarConfig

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

        val view = ComposeView(this).apply {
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
                    connectionProvider = { currentInputConnection },
                    clipboardManager = clipboardManager,
                    clipboardHistory = clipboardHistory,
                    toolbarConfig = toolbarConfig,
                    onText = { text ->
                        currentInputConnection?.commitText(text, 1)
                        tick()
                    },
                    onBackspace = {
                        sendBackspace()
                        tick()
                    },
                    onEnter = {
                        sendEnter()
                        tick()
                    },
                    onSpace = {
                        currentInputConnection?.commitText(" ", 1)
                        tick()
                    },
                    onOpenSettings = { openSettings() }
                )
            }
        }
        composeView = view
        return view
    }

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        toolbarConfig.reload()
        lifecycleOwner?.onResume()
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        super.onFinishInputView(finishingInput)
        lifecycleOwner?.onPause()
    }

    override fun onDestroy() {
        clipboardManager.removePrimaryClipChangedListener(clipListener)
        composeView = null
        lifecycleOwner?.onDestroy()
        lifecycleOwner = null
        super.onDestroy()
    }

    private fun tick() {
        Haptics.tick(this)
    }

    private fun openSettings() {
        requestHideSelf(0)
        startActivity(
            Intent(this, SettingsActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }

    private fun sendBackspace() {
        val ic: InputConnection = currentInputConnection ?: return
        val selected = ic.getSelectedText(0)
        if (!selected.isNullOrEmpty()) {
            ic.commitText("", 1)
        } else {
            ic.deleteSurroundingText(1, 0)
        }
    }

    private fun sendEnter() {
        val ic: InputConnection = currentInputConnection ?: return
        val action = currentInputEditorInfo?.imeOptions?.and(EditorInfo.IME_MASK_ACTION)
        if (action != null && action != EditorInfo.IME_ACTION_NONE &&
            action != EditorInfo.IME_ACTION_UNSPECIFIED
        ) {
            ic.performEditorAction(action)
        } else {
            ic.commitText("\n", 1)
        }
    }
}
