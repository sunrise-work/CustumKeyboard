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
 * Состояние полосы подсказок, автозамены, эмодзи, шаблонов и свайп-ввода.
 *
 * Режим слова: слева набранное слово, в центре основной вариант, справа второй
 * вариант или эмодзи. Режим шаблона: если введённый фрагмент совпадает с триггером,
 * полоса показывает шаблон. Режим знаков: полоса показывает знаки препинания.
 */
class SuggestionController(
    private val engine: WordEngine,
    private val connection: () -> InputConnection?,
    private val state: KeyboardState
) {

    companion object {
        val PUNCTUATION: List<String> = listOf(",", ".", "!", "?", ":", ";")
        private const val CONTEXT_CHARS = 64
        private const val MAX_TOKEN = 32
        private const val UNDO_WINDOW_MS = 2000L
        private const val MIN_AUTOREPLACE_LENGTH = 3

        /** Сколько последних букв может отличаться, чтобы это считалось окончанием (падеж). */
        private const val ENDING_LENGTH = 2
    }

    /** Движок свайп-ввода использует тот же словарь, что и подсказки. */
    val swipe = SwipeTypingEngine(engine)

    /** Хранилище шаблонов. Задаётся из KeyboardRoot, потому что контроллер создаётся без Context. */
    var snippets: SnippetsStore? = null

    private data class AutoReplace(val original: String, val replacement: String, val at: Long)

    private var lastAutoReplace: AutoReplace? = null

    /**
     * Слово в нижнем регистре, у которого автозамену отменили через Backspace.
     * Пока пользователь остаётся на этом слове, по пробелу оно не заменяется снова.
     */
    private var suppressedWord: String? = null

    private var swipeInserted: String? = null
    private var swipeBest: String? = null
    private var swipeAlternatives: List<String> = emptyList()
    private var swipeCapitalized = false

    /** Индекс слота с шаблоном или -1. */
    private var snippetIndex = -1

    var items by mutableStateOf<List<String>>(emptyList())
        private set

    var primaryIndex by mutableStateOf(-1)
        private set

    var punctuationMode by mutableStateOf(true)
        private set

    /** Индекс слота с эмодзи или -1. */
    var emojiIndex by mutableStateOf(-1)
        private set

    /** Слово перед курсором из букв (включая кириллицу и ё). */
    fun currentWord(): String {
        val before = connection()?.getTextBeforeCursor(CONTEXT_CHARS, 0)?.toString().orEmpty()
        return before.takeLastWhile { it.isLetter() }
    }

    /** Фрагмент перед курсором до пробела. Может содержать знаки, например @@. */
    fun currentToken(): String {
        val before = connection()?.getTextBeforeCursor(CONTEXT_CHARS, 0)?.toString().orEmpty()
        return before.takeLastWhile { !it.isWhitespace() }.takeLast(MAX_TOKEN)
    }

    fun refresh() {
        // Запрет снимается, как только пользователь начал печатать другое слово.
        val typedNow = currentWord().lowercase()
        if (suppressedWord != null && typedNow.isNotEmpty() && typedNow != suppressedWord) {
            suppressedWord = null
        }

        if (!KeyboardSettings.suggestionsEnabled) {
            items = emptyList()
            primaryIndex = -1
            emojiIndex = -1
            snippetIndex = -1
            return
        }

        if (activeSwipeText() != null) {
            showSwipeItems()
            return
        }

        val token = currentToken()
        val snippet = if (token.isNotEmpty()) snippets?.match(token) else null
        if (snippet != null) {
            punctuationMode = false
            items = listOf(token, snippet.display())
            primaryIndex = 1
            emojiIndex = -1
            snippetIndex = 1
            return
        }

        snippetIndex = -1

        val word = currentWord()
        if (word.isEmpty()) {
            punctuationMode = true
            items = PUNCTUATION
            primaryIndex = -1
            emojiIndex = -1
            return
        }

        punctuationMode = false
        val candidates = engine.candidates(word, state.language).map { matchCase(word, it) }
        val center = candidates.firstOrNull() ?: word
        val emoji = EmojiHints.forWord(word)

        val list = arrayListOf(word, center)
        val right = emoji ?: candidates.getOrNull(1)
        if (right != null) list.add(right)

        items = list
        primaryIndex = 1
        emojiIndex = if (emoji != null) 2 else -1
    }

    /**
     * Вставляет слово, распознанное свайпом. Возвращает false, если подходящего слова нет.
     * capitalize учитывает Shift и автозаглавную букву.
     */
    fun commitSwipe(result: SwipeResult, capitalize: Boolean): Boolean {
        val ic = connection() ?: return false
        val best = result.best ?: return false
        lastAutoReplace = null
        suppressedWord = null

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

    /**
     * Выбор варианта.
     * - После свайпа слово заменяется выбранным.
     * - Шаблон заменяет триггер на значение шаблона.
     * - В режиме знаков вставляется знак.
     * - Эмодзи добавляется после набранного слова, слово остаётся.
     * - Иначе набранное слово заменяется выбранным с пробелом.
     */
    fun pick(index: Int) {
        val ic = connection() ?: return
        val chosen = items.getOrNull(index) ?: return
        lastAutoReplace = null

        val swipeText = activeSwipeText()
        if (swipeText != null) {
            val lead = if (swipeText.startsWith(" ")) " " else ""
            ic.deleteSurroundingText(swipeText.length, 0)
            ic.commitText("$lead$chosen ", 1)
            clearSwipe()
            engine.learn(chosen, state.language)
            refresh()
            return
        }

        if (index == snippetIndex) {
            val token = currentToken()
            val snippet = snippets?.match(token)
            if (snippet != null) {
                ic.deleteSurroundingText(token.length, 0)
                ic.commitText(snippet.value, 1)
                snippetIndex = -1
                refresh()
                return
            }
        }

        if (punctuationMode) {
            ic.commitText(chosen, 1)
            refresh()
            return
        }

        val word = currentWord()
        if (word.isEmpty()) return

        if (index == emojiIndex) {
            engine.learn(word, state.language)
            ic.commitText(" $chosen ", 1)
            refresh()
            return
        }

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

    /** Вызывается перед знаком препинания: запоминает набранное слово. */
    fun wordFinished() {
        if (activeSwipeText() != null) return
        val word = currentWord()
        if (word.isEmpty()) return
        engine.learn(word, state.language)
    }

    /**
     * Удаление подсказки долгим нажатием: слово уходит в чёрный список.
     * Набранное слово, эмодзи и шаблон удалить нельзя. Возвращает true, если слово удалено.
     */
    fun forget(index: Int): Boolean {
        if (punctuationMode) return false
        if (index == snippetIndex) return false
        val item = items.getOrNull(index) ?: return false

        if (activeSwipeText() != null) {
            if (item.equals(swipeBest, ignoreCase = true)) return false
        } else if (index == 0 || index == emojiIndex) {
            return false
        }

        engine.forget(item)
        refresh()
        return true
    }

    /**
     * Отменяет последнюю автозамену, если Backspace нажат в течение 2 секунд
     * и текст перед курсором ещё совпадает с заменой. Исходное слово запоминается,
     * чтобы повторная автозамена на нём не сработала.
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

        val original = last.original.lowercase()
        suppressedWord = original
        engine.learn(original, state.language)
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

    /** Альтернативы свайпа: слева и справа, основной вариант в центре. Скрытые слова пропускаются. */
    private fun showSwipeItems() {
        val best = swipeBest ?: return
        val cased: (String) -> String = { word ->
            if (swipeCapitalized) word.replaceFirstChar { it.uppercaseChar() } else word
        }
        val bestCased = cased(best)
        val alternatives = swipeAlternatives.filterNot { engine.isHidden(it) }

        val list = ArrayList<String>(3)
        alternatives.getOrNull(0)?.let { list.add(cased(it)) }
        list.add(bestCased)
        alternatives.getOrNull(1)?.let { list.add(cased(it)) }

        items = list
        primaryIndex = list.indexOf(bestCased)
        punctuationMode = false
        emojiIndex = -1
        snippetIndex = -1
    }

    private fun clearSwipe() {
        swipeInserted = null
        swipeBest = null
        swipeAlternatives = emptyList()
    }

    /**
     * Исправление для автозамены: только точное исправление на одну правку.
     * Слово из словаря не меняется. Слово, у которого автозамену отменили, тоже не меняется.
     * Различия только в окончании (падежи: беларусь → беларус) не исправляются.
     */
    private fun autoReplacementFor(word: String, lang: KeyboardLanguage): String? {
        if (!KeyboardSettings.autoReplaceEnabled) return null
        if (word.length < MIN_AUTOREPLACE_LENGTH) return null
        val lower = word.lowercase()
        if (lower == suppressedWord) return null
        if (engine.isKnown(word, lang)) return null
        val fix = engine.correct(word, lang, maxDistance = 1) ?: return null
        if (changesOnlyEnding(lower, fix.lowercase())) return null
        return fix
    }

    /**
     * true, если слова совпадают во всех буквах, кроме последних ENDING_LENGTH.
     * Опечатки в середине слова (првиет → привет) при этом не затрагиваются.
     */
    private fun changesOnlyEnding(typed: String, candidate: String): Boolean {
        val common = typed.zip(candidate).takeWhile { (a, b) -> a == b }.size
        return common >= maxOf(typed.length, candidate.length) - ENDING_LENGTH
    }

    /** Если слово начато с заглавной, подсказка тоже начинается с заглавной. */
    private fun matchCase(typed: String, candidate: String): String =
        if (typed.isNotEmpty() && typed.first().isUpperCase()) {
            candidate.replaceFirstChar { it.uppercaseChar() }
        } else {
            candidate
        }
}
