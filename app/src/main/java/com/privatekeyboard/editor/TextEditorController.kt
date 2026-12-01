package com.privatekeyboard.editor

import android.content.ClipData
import android.content.ClipboardManager
import android.view.inputmethod.ExtractedTextRequest
import android.view.inputmethod.InputConnection
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.privatekeyboard.clipboard.currentText
import kotlin.math.max
import kotlin.math.min

enum class EditorMove { LEFT, RIGHT, UP, DOWN, LINE_START, LINE_END }

/**
 * Управление курсором и выделением через InputConnection.
 *
 * Текст читается окном вокруг курсора (getExtractedText). Это работает в
 * большинстве приложений; в тех, что не отдают extracted text, стрелки
 * ничего не делают, но ввод и буфер продолжают работать.
 * Ограничение: за пределами окна WINDOW_CHARS навигация по вертикали
 * упирается в границу окна.
 */
class TextEditorController(
    private val connectionProvider: () -> InputConnection?,
    private val clipboard: ClipboardManager
) {

    companion object {
        private const val WINDOW_CHARS = 8000
    }

    /** true, когда стрелки расширяют выделение от anchor до focus. */
    var selecting by mutableStateOf(false)
        private set

    private var anchor = 0
    private var focus = 0

    private class Snapshot(val text: String, val base: Int, val start: Int, val end: Int)

    private fun snapshot(): Snapshot? {
        val ic = connectionProvider() ?: return null
        val request = ExtractedTextRequest().apply {
            hintMaxChars = WINDOW_CHARS
            hintMaxLines = 0
        }
        val et = ic.getExtractedText(request, 0) ?: return null
        val text = et.text?.toString() ?: return null
        if (et.selectionStart < 0 || et.selectionEnd < 0) return null
        val s = et.startOffset + min(et.selectionStart, et.selectionEnd)
        val e = et.startOffset + max(et.selectionStart, et.selectionEnd)
        return Snapshot(text, et.startOffset, s, e)
    }

    /** Если пользователь сам поменял выделение (тапом в поле), режим сбрасывается. */
    private fun syncSelection(s: Snapshot) {
        if (!selecting) return
        if (s.start != min(anchor, focus) || s.end != max(anchor, focus)) {
            selecting = false
        }
    }

    fun move(move: EditorMove) {
        val s = snapshot() ?: return
        syncSelection(s)
        val base = if (selecting) focus else s.end
        val rel = (base - s.base).coerceIn(0, s.text.length)
        val newRel = when (move) {
            EditorMove.LEFT -> CursorMath.left(s.text, rel)
            EditorMove.RIGHT -> CursorMath.right(s.text, rel)
            EditorMove.UP -> CursorMath.up(s.text, rel)
            EditorMove.DOWN -> CursorMath.down(s.text, rel)
            EditorMove.LINE_START -> CursorMath.lineStart(s.text, rel)
            EditorMove.LINE_END -> CursorMath.lineEnd(s.text, rel)
        }
        place(s.base + newRel)
    }

    /** Сдвиг на steps символов. Используется свайпом по пробелу. */
    fun moveBy(steps: Int) {
        if (steps == 0) return
        val s = snapshot() ?: return
        syncSelection(s)
        val base = if (selecting) focus else s.end
        val rel = (base - s.base + steps).coerceIn(0, s.text.length)
        place(s.base + rel)
    }

    /** Включает или выключает режим выделения. При включении берёт текущее выделение или курсор. */
    fun toggleSelecting() {
        if (selecting) {
            selecting = false
            return
        }
        val s = snapshot() ?: return
        anchor = s.start
        focus = s.end
        selecting = true
    }

    fun selectAll() {
        connectionProvider()?.performContextMenuAction(android.R.id.selectAll)
        selecting = false
    }

    /** Копирует выделение в системный буфер. Возвращает false, если выделения нет. */
    fun copy(): Boolean {
        val ic = connectionProvider() ?: return false
        val selected = ic.getSelectedText(0)?.toString().orEmpty()
        if (selected.isEmpty()) return false
        clipboard.setPrimaryClip(ClipData.newPlainText("text", selected))
        return true
    }

    fun cut() {
        val ic = connectionProvider() ?: return
        if (!copy()) return
        ic.commitText("", 1)
        selecting = false
    }

    fun paste() {
        val text = clipboard.currentText() ?: return
        connectionProvider()?.commitText(text, 1)
        selecting = false
    }

    private fun place(pos: Int) {
        val ic = connectionProvider() ?: return
        focus = pos
        if (selecting) {
            ic.setSelection(min(anchor, focus), max(anchor, focus))
        } else {
            ic.setSelection(pos, pos)
        }
    }
}