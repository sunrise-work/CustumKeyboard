package com.privatekeyboard.suggest

import android.view.inputmethod.InputConnection
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.privatekeyboard.keyboard.KeyboardState
import com.privatekeyboard.settings.KeyboardSettings

/**
 * Состояние полосы подсказок и автозамены.
 *
 * Лучший вариант всегда в середине полосы (индекс primaryIndex).
 * Автозамена по пробелу применяется к тому же лучшему варианту.
 */
class SuggestionController(
    private val engine: WordEngine,
    private val connection: () -> InputConnection?,
    private val state: KeyboardState
) {

    var items by mutableStateOf<List<String>>(emptyList())
        private set

    var primaryIndex by mutableStateOf(0)
        private set

    /** Слово перед курсором, состоящее из букв. */
    fun currentWord(): String {
        val before = connection()?.getTextBeforeCursor(40, 0)?.toString().orEmpty()
        return before.takeLastWhile { it.isLetter() }
    }

    fun refresh() {
        val word = currentWord()
        if (word.isEmpty() || !KeyboardSettings.suggestionsEnabled) {
            items = emptyList()
            primaryIndex = 0
            return
        }
        val ranked = engine.rank(word, state.language).map { matchCase(word, it) }
        if (ranked.size == 3) {
            items = listOf(ranked[1], ranked[0], ranked[2])
            primaryIndex = 1
        } else {
            items = ranked
            primaryIndex = 0
        }
    }

    /** Заменяет текущее слово выбранной подсказкой и добавляет пробел. */
    fun pick(index: Int) {
        val ic = connection() ?: return
        val chosen = items.getOrNull(index) ?: return
        val word = currentWord()
        ic.deleteSurroundingText(word.length, 0)
        ic.commitText("$chosen ", 1)
        engine.learn(chosen, state.language)
        refresh()
    }

    /** Обрабатывает пробел: автозамена опечатки или обычный пробел, плюс запоминание слова. */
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

    private fun matchCase(typed: String, candidate: String): String =
        if (typed.isNotEmpty() && typed.first().isUpperCase()) {
            candidate.replaceFirstChar { it.uppercaseChar() }
        } else {
            candidate
        }
}
