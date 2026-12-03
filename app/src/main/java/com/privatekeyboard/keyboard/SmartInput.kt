package com.privatekeyboard.keyboard

import android.os.SystemClock
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import com.privatekeyboard.settings.KeyboardSettings
import com.privatekeyboard.suggest.SuggestionController

/**
 * Все операции ввода в поле приложения. Здесь же правила умного ввода:
 * заглавная буква после конца предложения и точка по двойному пробелу.
 */
class SmartInput(
    private val connection: () -> InputConnection?,
    private val editorInfo: () -> EditorInfo?,
    private val state: KeyboardState,
    private val suggestions: SuggestionController
) {

    companion object {
        private const val DOUBLE_SPACE_MS = 600L
        private val SENTENCE_END = Regex("[.!?…]\\s+$")
    }

    private var lastSpaceAt = 0L

    fun commitText(text: String) {
        if (text.length == 1 && !text[0].isLetterOrDigit() && text[0] != ' ') {
            suggestions.wordFinished()
        }
        suggestions.clearUndo()
        connection()?.commitText(text, 1)
        lastSpaceAt = 0L
        syncAfterChange()
    }
    }

    /**
     * Backspace. Сначала проверяется отмена автозамены: если она возможна,
     * удаляется замена и возвращается исходное слово. Иначе удаляется символ или выделение.
     */
    fun backspace() {
        val ic = connection() ?: return
        lastSpaceAt = 0L
        if (suggestions.undoAutoReplace()) {
            syncAfterChange()
            return
        }
        val selected = ic.getSelectedText(0)
        if (!selected.isNullOrEmpty()) {
            ic.commitText("", 1)
        } else {
            ic.deleteSurroundingText(1, 0)
        }
        suggestions.clearUndo()
        syncAfterChange()
    }

    fun enter() {
        val ic = connection() ?: return
        suggestions.clearUndo()
        val action = editorInfo()?.imeOptions?.and(EditorInfo.IME_MASK_ACTION)
        if (action != null &&
            action != EditorInfo.IME_ACTION_NONE &&
            action != EditorInfo.IME_ACTION_UNSPECIFIED
        ) {
            ic.performEditorAction(action)
        } else {
            ic.commitText("\n", 1)
        }
        lastSpaceAt = 0L
        syncAfterChange()
    }

    fun space() {
        val ic = connection() ?: return
        val now = SystemClock.uptimeMillis()
        val before = ic.getTextBeforeCursor(2, 0)?.toString().orEmpty()
        val isDoubleSpace = KeyboardSettings.doubleSpacePeriod &&
            before.length == 2 &&
            before[1] == ' ' &&
            before[0].isLetterOrDigit() &&
            now - lastSpaceAt < DOUBLE_SPACE_MS

        if (isDoubleSpace) {
            suggestions.clearUndo()
            ic.deleteSurroundingText(1, 0)
            ic.commitText(". ", 1)
            lastSpaceAt = 0L
        } else {
            suggestions.commitSpace()
            lastSpaceAt = now
        }
        syncAfterChange()
    }

    /** Обновляет подсказки и, если включено, состояние Shift. Вызывается после любого изменения текста. */
    fun syncAfterChange() {
        suggestions.refresh()
        if (KeyboardSettings.autoCapitalize) {
            state.setAutoShift(needsCapital())
        }
    }

    /** true, если курсор стоит в начале поля или после конца предложения. */
    fun needsCapital(): Boolean {
        val before = connection()?.getTextBeforeCursor(3, 0)?.toString() ?: return false
        if (before.isEmpty()) return true
        if (before.last() == '\n') return true
        return SENTENCE_END.containsMatchIn(before)
    }
}
