package com.privatekeyboard.suggest

import android.os.SystemClock
import android.view.inputmethod.InputConnection
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.privatekeyboard.keyboard.KeyboardState
import com.privatekeyboard.settings.KeyboardSettings

/**
 * Состояние полосы подсказок и автозамены.
 *
 * Режим слова: слева набранное слово как есть, в центре основной вариант,
 * справа второй вариант. Режим знаков: полоса показывает знаки препинания.
 *
 * Автозамена по пробелу срабатывает только когда:
 * - включена настройка autoReplaceEnabled;
 * - слово от 3 букв и его нет в словаре (engine.isKnown);
 * - найдено исправление на одну правку (вставка, удаление, замена или перестановка).
 * Backspace в течение 2 секунд после автозамены возвращает исходное слово.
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
        private const val UNDO_WINDOW_MS = 2000L
        private const val MIN_AUTOREPLACE_LENGTH = 3
    }

    /** Последняя автозамена: что было набрано и на что заменено. */
    private data class AutoReplace(val original: String, val replacement: String, val at: Long)

    private var lastAutoReplace: AutoReplace? = null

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

        items = if (right != null) listOf(word, center, right) else listOf(word, center)
        primaryIndex = 1
    }

    /** Выбор варианта. В режиме знаков вставляется знак, в режиме слова слово заменяется с пробелом. */
    fun pick(index: Int) {
        val ic = connection() ?: return
        val chosen = items.getOrNull(index) ?: return
        lastAutoReplace = null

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

    /** Пробел: автозамена, если она уместна, иначе обычный пробел. Неизвестное слово запоминается. */
    fun commitSpace() {
        val ic = connection() ?: return
        val lang = state.language
        val word = currentWord()
        lastAutoReplace = null

        if (word.isNotEmpty()) {
            val fix = autoReplacementFor(word, lang)
            if (fix != null) {
                val replacement = matchCase(word, fix)
                ic.deleteSurroundingText(word.length, 0)
                ic.commitText("$replacement ", 1)
                lastAutoReplace = AutoReplace(word, replacement, SystemClock.uptimeMillis())
                refresh()
                return
            }
            engine.learn(word, lang)
        }

        ic.commitText(" ", 1)
        refresh()
    }

    /**
     * Отменяет последнюю автозамену, если Backspace нажат в течение 2 секунд
     * и текст перед курсором ещё совпадает с заменой. Возвращает true, если отмена сработала.
     */
    fun undoAutoReplace(): Boolean {
        val ic = connection() ?: return false
        val last = lastAutoReplace ?: return false
        lastAutoReplace = null
        if (SystemClock.uptimeMillis() - last.at > UNDO_WINDOW_MS) return false

        val expected = last.replacement + " "
        val before = ic.getTextBeforeCursor(expected.length, 0)?.toString()
        if (before != expected) return false

        ic.deleteSurroundingText(expected.length, 0)
        ic.commitText(last.original, 1)
        refresh()
        return true
    }

    /** Сбрасывает возможность отмены. Вызывается при любом обычном вводе. */
    fun clearUndo() {
        lastAutoReplace = null
    }

    /**
     * Исправление для автозамены. Только точное исправление на одну правку.
     * Слово, которое уже есть в словаре, не заменяется.
     */
    private fun autoReplacementFor(word: String, lang: com.privatekeyboard.keyboard.KeyboardLanguage): String? {
        if (!KeyboardSettings.autoReplaceEnabled) return null
        if (word.length < MIN_AUTOREPLACE_LENGTH) return null
        if (engine.isKnown(word, lang)) return null
        return engine.correct(word, lang, maxDistance = 1)
    }

    /** Если слово начато с заглавной, подсказка тоже начинается с заглавной. */
    private fun matchCase(typed: String, candidate: String): String =
        if (typed.isNotEmpty() && typed.first().isUpperCase()) {
            candidate.replaceFirstChar { it.uppercaseChar() }
        } else {
            candidate
        }
}
