package com.privatekeyboard.keyboard

import android.view.inputmethod.InputConnection
import com.privatekeyboard.editor.TextEditorController

/**
 * Свайп по пробелу двигает курсор (через TextEditorController, поэтому
 * выделение учитывается). Свайп влево по Backspace удаляет слово.
 */
class KeyboardGestures(
    private val editor: TextEditorController,
    private val connectionProvider: () -> InputConnection?
) {

    companion object {
        const val CURSOR_STEP_PX = 18f
        const val WORD_DELETE_STEP_PX = 32f
        private const val WORD_LOOKBEHIND = 128
    }

    private var spaceAnchorX: Float? = null
    private var deleteAnchorX: Float? = null

    fun onSpaceDragStart(x: Float) {
        spaceAnchorX = x
    }

    fun onSpaceDrag(x: Float) {
        val anchor = spaceAnchorX ?: return
        val steps = ((x - anchor) / CURSOR_STEP_PX).toInt()
        if (steps == 0) return
        editor.moveBy(steps)
        spaceAnchorX = anchor + steps * CURSOR_STEP_PX
    }

    fun onSpaceDragEnd() {
        spaceAnchorX = null
    }

    fun onBackspaceDragStart(x: Float) {
        deleteAnchorX = x
    }

    fun onBackspaceDrag(x: Float) {
        val anchor = deleteAnchorX ?: return
        if (anchor - x >= WORD_DELETE_STEP_PX) {
            deleteWordBeforeCursor()
            deleteAnchorX = x
        }
    }

    fun onBackspaceDragEnd() {
        deleteAnchorX = null
    }

    private fun deleteWordBeforeCursor() {
        val ic = connectionProvider() ?: return
        val selected = ic.getSelectedText(0)
        if (!selected.isNullOrEmpty()) {
            ic.commitText("", 1)
            return
        }
        val before = ic.getTextBeforeCursor(WORD_LOOKBEHIND, 0)?.toString() ?: return
        if (before.isEmpty()) return

        var index = before.length
        while (index > 0 && before[index - 1].isWhitespace()) index--
        while (index > 0 && !before[index - 1].isWhitespace()) index--

        val toDelete = before.length - index
        if (toDelete > 0) ic.deleteSurroundingText(toDelete, 0)
    }
}