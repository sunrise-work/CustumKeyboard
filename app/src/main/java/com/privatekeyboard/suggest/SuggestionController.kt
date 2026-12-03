package com.privatekeyboard.suggest

import android.os.SystemClock
import android.view.inputmethod.InputConnection
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.privatekeyboard.keyboard.KeyboardLanguage
import com.privatekeyboard.keyboard.KeyboardState
import com.privatekeyboard.settings.KeyboardSettings

/**
 * Состояние полосы подсказок, автозамены и вставки свайп-ввода.
 *
 * Режим слова: слева набранное слово, в центре основной вариант, справа второй.
 * Режим знаков: полоса показывает знаки препинания.
 * Режим свайпа: после вставки слова свайпом полоса показывает альтернативы, пока
 * вставленный текст стоит перед курсором.
 */
class SuggestionController(
    private val engine: WordEngine,
    private val connection: () -> InputConnection?,
    private val state: KeyboardState
) {

    companion object {
        val PUNCTUATION: List<String> = listOf(",", ".", "!", "?", ":", ";")
        private const val CONTEXT_CHARS = 64
        private const val UNDO_WINDOW_MS = 2000L
        private const val MIN_AUTOREPLACE_LENGTH = 3
    }

    /** Движок свайп-ввода использует тот же словарь, что и подсказки. */
    val swipe = SwipeTypingEngine(engine)

    private data class AutoReplace(val original: String, val replacement: String, val at: Long)

    private var lastAutoReplace: AutoReplace? = null

    /** Точный текст, вставленный свайпом, включая пробелы по краям. */
    private var swipeInserted: String? = null
    private var swipeBest: String? = null
    private var swipeAlternatives: List<String> = emptyList()
    private var swipeCapitalized = false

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

        if (activeSwipeText() != null) {
            showSwipeItems()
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

    /**
     * Вставляет слово, распознанное свайпом. Возвращает false, если подходящего слова нет.
     * capitalize — учитывает Shift и автозаглавную букву.
     */
    fun commitSwipe(result: SwipeResult, capitalize: Boolean): Boolean {
        val ic = connection() ?: return false
        val best = result.best ?: return false
        lastAutoReplace = null

        val word = if (capitalize) best.replaceFirstChar { it.uppercaseChar() } else best
        val before = ic.getTextBeforeCursor(1, 0)?.toString().orEmpty()
        val lead = if (before.isNotEmpty() && !before.last().isWhitespace()) " " else ""
        val inserted = "$lead$word "

        ic.commitText(inserted, 1)
        engine.learn(best, state.language)

        swipeInserted = inserted
        swipeBest = best
        swipeAlternatives = result.alternatives
        swipeCapitalized = capitalize
        showSwipeItems()
        return true
    }

    /** Выбор варианта. В режиме знаков вставляется знак, после свайпа слово заменяется, иначе набранное слово заменяется выбранным. */
    fun pick(index: Int) {
        val ic = connection() ?: return
        val chosen = items.getOrNull(index) ?: return
        lastAutoReplace = null

        val inserted = activeSwipeText()
        if (inserted != null) {
            val lead = if (inserted.startsWith(" ")) " " else ""
            ic.deleteSurroundingText(inserted.length, 0)
            ic.commitText("$lead$chosen ", 1)
            clearSwipe()
            engine.learn(chosen, state.language)
            refresh()
            return
        }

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
        clearSwipe()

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

    /** Сбрасывает отмену автозамены и состояние свайпа. Вызывается при любом обычном вводе. */
    fun clearUndo() {
        lastAutoReplace = null
        clearSwipe()
    }

    /** Текст последней вставки свайпом, если он всё ещё стоит перед курсором. */
    private fun activeSwipeText(): String? {
        val inserted = swipeInserted ?: return null
        val before = connection()?.getTextBeforeCursor(inserted.length, 0)?.toString()
        return if (before == inserted) inserted else null
    }

    /** Альтернативы свайпа: слева и справа, основной вариант в центре. */
    private fun showSwipeItems() {
        val best = swipeBest ?: return
        val cased: (String) -> String = { word ->
            if (swipeCapitalized) word.replaceFirstChar { it.uppercaseChar() } else word
        }
        val bestCased = cased(best)
        val list = ArrayList<String>(3)
        swipeAlternatives.getOrNull(0)?.let { list.add(cased(it)) }
        list.add(bestCased)
        swipeAlternatives.getOrNull(1)?.let { list.add(cased(it)) }

        items = list
        primaryIndex = list.indexOf(bestCased)
        punctuationMode = false
    }

    private fun clearSwipe() {
        swipeInserted = null
        swipeBest = null
        swipeAlternatives = emptyList()
    }

    /** Исправление для автозамены: только точное исправление на одну правку. Слово из словаря не меняется. */
    private fun autoReplacementFor(word: String, lang: KeyboardLanguage): String? {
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
