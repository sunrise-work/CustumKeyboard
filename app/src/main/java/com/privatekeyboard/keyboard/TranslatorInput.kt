package com.privatekeyboard.translator

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Собственный буфер ввода переводчика. Клавиши клавиатуры пишут сюда,
 * пока открыта панель переводчика, а не в поле приложения.
 */
class TranslatorInput {

    companion object {
        const val MAX_CHARS = 1500
    }

    var text by mutableStateOf("")
        private set

    fun append(chunk: String) {
        val room = MAX_CHARS - text.length
        if (room <= 0) return
        text += chunk.take(room)
    }

    /** Удаляет последний символ. Суррогатные пары (эмодзи) удаляются целиком. */
    fun backspace() {
        if (text.isEmpty()) return
        val cut = if (text.length >= 2 &&
            text.last().isLowSurrogate() &&
            text[text.length - 2].isHighSurrogate()
        ) 2 else 1
        text = text.dropLast(cut)
    }

    fun clear() {
        text = ""
    }

    fun replaceAll(value: String) {
        text = value.take(MAX_CHARS)
    }
}
