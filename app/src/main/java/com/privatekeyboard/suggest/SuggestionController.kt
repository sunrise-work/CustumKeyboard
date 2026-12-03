package com.privatekeyboard.suggest

import android.view.inputmethod.InputConnection
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.privatekeyboard.keyboard.KeyboardState
import com.privatekeyboard.settings.KeyboardSettings

/**
 * Состояние полосы подсказок.
 *
 * Режим слова: слева набранное слово как есть, в центре основной вариант
 * (он же применяется по пробелу при автозамене), справа второй вариант.
 * Режим знаков: когда слово не вводится, полоса показывает знаки препинания.
 */
class SuggestionController(
    private val engine: WordEngine,
    private val connection: () -> InputConnection?,
    private val state: KeyboardState
) {

    companion object {
        /** Знаки, которые показываются, когда слово не вводится. */
        val PUNCTUATION: List<String> = listOf(",", ".", "!", "?", ":", ";")
        private const val CONTEXT_CHARS = 64
    }

    var items by mutableStateOf<List<String>>(emptyList())
        private set

    var primaryIndex by mutableStateOf(-1)
        private set

    var punctuationMode by mutableStateOf(true)
        private set

    /** Слово перед курсором из букв (включая кириллицу и ё). */
    fun currentWord(): String {
        val before = connection()?.getTextBeforeCursor(CONTEXT_CHARS, 0)?.toString().orEmpty()
        return before.takeLastWhile { it.isLetter() }
    }

    fun refresh() {
        if (!KeyboardSettings.suggestionsEnabled) {
            items = emptyList()
            primaryIndex = -1
            return
        }

        val word = currentWord()
        if (word.isEmpty()) {
            punctuationMode = true
            items = PUNCTUATION
            primaryIndex = -1
            return
        }

        punctuationMode = false
        val candidates = engine.candidates(word, state.language).map { matchCase(word, it) }
        val center = candidates.firstOrNull() ?: word
        val right = candidates.getOrNull(1)

        items = if (right != null) {
            listOf(word, center, right)
        } else {
            listOf(word, center)
        }
        primaryIndex = 1
    }

    /**
     * Выбор варианта. В режиме знаков вставляется знак. В режиме слова
     * набранное слово заменяется выбранным, добавляется пробел.
     */
    fun pick(index: Int) {
        val ic = connection() ?: return
        val chosen = items.getOrNull(index) ?: return

        if (punctuationMode) {
            ic.commitText(chosen, 1)
            refresh()
            return
        }

        val word = currentWord()
        if (word.isEmpty()) return
        ic.deleteSurroundingText(word.length, 0)
        ic.commitText("$chosen ", 1)
        engine.learn(chosen, state.language)
        refresh()
    }

    /** Пробел: автозамена опечатки (если включена) или обычный пробел, плюс запоминание слова. */
    fun commitSpace() {
        val ic = connection() ?: return
        val lang = state.language
        val word = currentWord()

        if (word.isNotEmpty()) {
            if (KeyboardSettings.autoCorrect &&
                word.length >= 3 &&
                !engine.isKnown(word, lang)
            ) {
                val fix = engine.correct(word, lang)
                if (fix != null) {
                    ic.deleteSurroundingText(word.length, 0)
                    ic.commitText(matchCase(word, fix) + " ", 1)
                    refresh()
                    return
                }
            }
            engine.learn(word, lang)
        }

        ic.commitText(" ", 1)
        refresh()
    }

    /** Если слово начато с заглавной, подсказка тоже начинается с заглавной. */
    private fun matchCase(typed: String, candidate: String): String =
        if (typed.isNotEmpty() && typed.first().isUpperCase()) {
            candidate.replaceFirstChar { it.uppercaseChar() }
        } else {
            candidate
        }
}
