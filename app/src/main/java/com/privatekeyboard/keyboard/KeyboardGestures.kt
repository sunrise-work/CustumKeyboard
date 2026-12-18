package com.privatekeyboard.keyboard

import android.view.inputmethod.InputConnection
import com.privatekeyboard.editor.TextEditorController

/**
 * Жесты пробела и Backspace.
 *
 * Пробел: горизонтальный сдвиг двигает курсор пропорционально пройденному расстоянию.
 * Backspace: сдвиг влево выделяет целые слова перед курсором. Обратный сдвиг
 * снимает выделение. Удаление выполняется при отпускании, отмена возвращает текст.
 */
class KeyboardGestures(
    private val editor: TextEditorController,
    private val connectionProvider: () -> InputConnection?
) {

    companion object {
        /** Пикселей на один символ курсора. */
        const val CURSOR_STEP_PX = 18f

        /** Пикселей на одно слово при свайпе Backspace. */
        const val WORD_STEP_PX = 32f

        /** Сколько символов назад смотрим, чтобы найти границы слов. */
        private const val WORD_LOOKBEHIND = 128
    }

    private var spaceAnchorX: Float? = null

    /** Начало жеста Backspace. */
    private var deleteAnchorX: Float? = null

    /** Сколько слов сейчас выделено жестом (ещё не удалено). */
    private var selectedWords = 0

    /** Длина выделенного фрагмента в символах перед курсором. */
    private var selectedLength = 0

    // ---------- Пробел: курсор ----------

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

    /** Отпускание после свайпа не вставляет пробел: это обрабатывает KeyButton (drag не вызывает onTap). */
    fun onSpaceDragEnd() {
        spaceAnchorX = null
    }

    // ---------- Backspace: свайп-удаление слов ----------

    fun onBackspaceDragStart(x: Float) {
        deleteAnchorX = x
        selectedWords = 0
        selectedLength = 0
    }

    /**
     * Сдвиг влево выделяет ещё одно слово, сдвиг вправо снимает последнее.
     * Выделение делается через setSelection, текст пока не удаляется.
     */
    fun onBackspaceDrag(x: Float) {
        val anchor = deleteAnchorX ?: return
        val delta = anchor - x
        val wanted = (delta / WORD_STEP_PX).toInt().coerceAtLeast(0)
        if (wanted == selectedWords) return
        val ic = connectionProvider() ?: return

        val before = ic.getTextBeforeCursor(WORD_LOOKBEHIND, 0)?.toString().orEmpty()
        val (words, length) = wordsSpan(before, wanted)
        selectedWords = wanted
        selectedLength = length

        val cursor = ic.getTextBeforeCursor(Int.MAX_VALUE, 0)?.length ?: return
        ic.setSelection(cursor - length, cursor)
        if (length == 0) ic.setSelection(cursor, cursor)
    }

    /** Окончательное удаление выделенных слов при отпускании. */
    fun onBackspaceDragEnd() {
        val ic = connectionProvider()
        if (ic != null && selectedLength > 0) {
            ic.commitText("", 1)
        }
        deleteAnchorX = null
        selectedWords = 0
        selectedLength = 0
    }

    /**
     * Отмена жеста (ACTION_CANCEL): снимаем выделение, текст не трогаем.
     * Вызывать из KeyButton при отмене жеста, если он доступен.
     */
    fun onBackspaceDragCancel() {
        val ic = connectionProvider()
        if (ic != null && selectedLength > 0) {
            val cursor = ic.getTextBeforeCursor(Int.MAX_VALUE, 0)?.length ?: 0
            ic.setSelection(cursor, cursor)
        }
        deleteAnchorX = null
        selectedWords = 0
        selectedLength = 0
    }

    /**
     * Возвращает длину фрагмента перед курсором, содержащего [count] слов,
     * включая пробелы между ними. Выделение начинается с конца слова перед курсором.
     */
    private fun wordsSpan(before: String, count: Int): Pair<Int, Int> {
        if (count <= 0 || before.isEmpty()) return 0 to 0
        var index = before.length
        var words = 0
        while (words < count) {
            while (index > 0 && before[index - 1].isWhitespace()) index--
            if (index == 0) break
            while (index > 0 && !before[index - 1].isWhitespace()) index--
            words++
        }
        return words to (before.length - index)
    }
}
