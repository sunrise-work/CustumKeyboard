package com.privatekeyboard.suggest

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * Локальный пользовательский словарь. Хранится в SharedPreferences, сети не использует.
 *
 * - Слово запоминается при каждом завершении: пробел, знак препинания или выбор подсказки.
 * - Слово со счётчиком не ниже PROMOTE_AT считается выученным и получает приоритет в подсказках.
 * - Скрытые слова (чёрный список) не предлагаются и не запоминаются снова.
 *
 * Ключи SharedPreferences совпадают с прежними, поэтому уже выученные слова сохраняются.
 */
class UserDictionary private constructor(context: Context) {

    companion object {
        private const val PREFS = "user_dictionary"
        private const val KEY_WORDS = "words"
        private const val KEY_HIDDEN = "hidden"

        /** Сколько раз нужно ввести слово, чтобы оно стало выученным. */
        const val PROMOTE_AT = 2

        private const val LIMIT = 2000
        private const val MIN_WORD_LENGTH = 2
        private const val MAX_WORD_LENGTH = 30

        @Volatile
        private var instance: UserDictionary? = null

        /** Один экземпляр на процесс: клавиатура и экран настроек работают с одними данными. */
        fun get(context: Context): UserDictionary {
            instance?.let { return it }
            return synchronized(this) {
                instance ?: UserDictionary(context.applicationContext).also { instance = it }
            }
        }
    }

    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private val counts = HashMap<String, Int>()
    private val hidden = HashSet<String>()

    init {
        load()
    }

    /** Запоминает слово. Слова из чёрного списка игнорируются. */
    fun learn(word: String) {
        val w = normalize(word) ?: return
        if (w in hidden) return
        counts[w] = (counts[w] ?: 0) + 1
        if (counts.size > LIMIT) trim()
        persist()
    }

    /** Сколько раз слово было введено. */
    fun count(word: String): Int = counts[word.lowercase()] ?: 0

    /** true, если слово выучено и не скрыто. */
    fun isPromoted(word: String): Boolean {
        val w = word.lowercase()
        return (counts[w] ?: 0) >= PROMOTE_AT && w !in hidden
    }

    /** true, если слово в чёрном списке. */
    fun isHidden(word: String): Boolean = word.lowercase() in hidden

    /** Выученные слова: сначала самые частые, затем по алфавиту. */
    fun promoted(): List<String> = counts.entries
        .filter { it.value >= PROMOTE_AT && it.key !in hidden }
        .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
        .map { it.key }

    /**
     * Удаляет слово из выученных и добавляет в чёрный список.
     * Работает и для слов из встроенного словаря: они перестают предлагаться.
     */
    fun forget(word: String) {
        val w = word.lowercase()
        if (w.isEmpty()) return
        counts.remove(w)
        hidden.add(w)
        persist()
    }

    /** Очищает выученные слова и чёрный список. */
    fun clearLearned() {
        counts.clear()
        hidden.clear()
        persist()
    }

    private fun trim() {
        val drop = counts.entries
            .sortedBy { it.value }
            .take(counts.size - LIMIT)
            .map { it.key }
        drop.forEach { counts.remove(it) }
    }

    private fun normalize(word: String): String? {
        val w = word.lowercase()
        if (w.length < MIN_WORD_LENGTH || w.length > MAX_WORD_LENGTH) return null
        if (w.any { !it.isLetter() }) return null
        return w
    }

    private fun persist() {
        val words = JSONObject()
        counts.forEach { (word, count) -> words.put(word, count) }
        val hiddenArray = JSONArray()
        hidden.forEach { hiddenArray.put(it) }
        prefs.edit()
            .putString(KEY_WORDS, words.toString())
            .putString(KEY_HIDDEN, hiddenArray.toString())
            .apply()
    }

    private fun load() {
        runCatching {
            val words = JSONObject(prefs.getString(KEY_WORDS, null) ?: "{}")
            words.keys().forEach { key -> counts[key] = words.optInt(key, 0) }
        }
        runCatching {
            val array = JSONArray(prefs.getString(KEY_HIDDEN, null) ?: "[]")
            for (i in 0 until array.length()) hidden.add(array.getString(i))
        }
    }
}
