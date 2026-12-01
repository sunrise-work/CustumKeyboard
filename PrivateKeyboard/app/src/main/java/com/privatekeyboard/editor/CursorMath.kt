package com.privatekeyboard.editor

/**
 * Чистые функции навигации по тексту. Все позиции относительны к строке text.
 */
object CursorMath {

    fun left(text: String, pos: Int): Int = (pos - 1).coerceIn(0, text.length)

    fun right(text: String, pos: Int): Int = (pos + 1).coerceIn(0, text.length)

    fun lineStart(text: String, pos: Int): Int {
        val p = pos.coerceIn(0, text.length)
        return text.lastIndexOf('\n', p - 1) + 1
    }

    fun lineEnd(text: String, pos: Int): Int {
        val p = pos.coerceIn(0, text.length)
        val nl = text.indexOf('\n', p)
        return if (nl == -1) text.length else nl
    }

    /** Переход на предыдущую строку с сохранением колонки, насколько позволяет длина строки. */
    fun up(text: String, pos: Int): Int {
        val p = pos.coerceIn(0, text.length)
        val start = lineStart(text, p)
        if (start == 0) return 0
        val column = p - start
        val prevEnd = start - 1
        val prevStart = lineStart(text, prevEnd)
        return prevStart + minOf(column, prevEnd - prevStart)
    }

    /** Переход на следующую строку с сохранением колонки. */
    fun down(text: String, pos: Int): Int {
        val p = pos.coerceIn(0, text.length)
        val start = lineStart(text, p)
        val column = p - start
        val nl = text.indexOf('\n', p)
        if (nl == -1) return text.length
        val nextStart = nl + 1
        val nextEnd = lineEnd(text, nextStart)
        return nextStart + minOf(column, nextEnd - nextStart)
    }
}