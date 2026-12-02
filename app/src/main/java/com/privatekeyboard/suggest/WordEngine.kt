package com.privatekeyboard.suggest

import android.content.Context
import com.privatekeyboard.keyboard.KeyboardLanguage
import org.json.JSONObject
import kotlin.math.abs

/**
 * Локальный движок подсказок. Работает только с assets и SharedPreferences,
 * сетевых вызовов нет.
 *
 * Слова стартового словаря ранжируются по позиции в файле (раньше — частотнее).
 * Слова пользователя учитываются после второго ввода.
 */
class WordEngine(context: Context) {

    companion object {
        private const val PREFS = "user_dictionary"
        private const val KEY_WORDS = "words"
        private const val USER_LIMIT = 2000
        private const val LEARN_THRESHOLD = 2
        private const val MIN_LEARN_LENGTH = 2
        private const val MIN_CORRECT_LENGTH = 3
        private const val MAX_RESULTS = 3
    }

    private val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private val lists: Map<KeyboardLanguage, List<String>> = mapOf(
        KeyboardLanguage.RU to loadAsset(context, "dict/ru.txt"),
        KeyboardLanguage.EN to loadAsset(context, "dict/en.txt")
    )

    private val ranks: Map<KeyboardLanguage, Map<String, Int>> = lists.mapValues { (_, words) ->
        val map = HashMap<String, Int>(words.size * 2)
        words.forEachIndexed { index, word -> map.putIfAbsent(word, index) }
        map
    }

    private val userCounts = HashMap<String, Int>()

    init {
        loadUser()
    }

    /** true, если слово есть в стартовом словаре или выучено пользователем. Сравнение без учёта регистра. */
    fun isKnown(word: String, lang: KeyboardLanguage): Boolean {
        val w = word.lowercase()
        return ranks.getValue(lang).containsKey(w) || (userCounts[w] ?: 0) >= LEARN_THRESHOLD
    }

    /**
     * До трёх вариантов, в порядке приоритета:
     * 1) само слово, если оно известно; иначе лучшее исправление опечатки;
     * 2) слова, продолжающие префикс;
     * 3) частые слова с той же первой буквы, чтобы полоса не была пустой.
     */
    fun rank(prefix: String, lang: KeyboardLanguage): List<String> {
        val w = prefix.lowercase()
        if (w.isEmpty()) return emptyList()
        val map = ranks.getValue(lang)
        val result = LinkedHashSet<String>()

        if (isKnown(w, lang)) {
            result += w
        } else if (w.length >= MIN_CORRECT_LENGTH) {
            correct(w, lang)?.let { result += it }
        }

        result += complete(w, lang)

        if (result.size < MAX_RESULTS) {
            val initial = w.first()
            map.entries
                .asSequence()
                .filter { it.key.first() == initial && it.key != w && it.key !in result }
                .sortedBy { it.value }
                .map { it.key }
                .take(MAX_RESULTS - result.size)
                .forEach { result += it }
        }

        return result.take(MAX_RESULTS)
    }

    /** Лучшее исправление опечатки на одну правку, или null. */
    fun correct(word: String, lang: KeyboardLanguage): String? {
        val w = word.lowercase()
        if (w.length < MIN_CORRECT_LENGTH) return null
        val map = ranks.getValue(lang)
        return map.keys
            .filter { withinOneEdit(w, it) }
            .minByOrNull { map.getValue(it) }
    }

    /** Слова, начинающиеся с префикса (сам префикс не возвращается), по частоте. */
    fun complete(prefix: String, lang: KeyboardLanguage): List<String> {
        val p = prefix.lowercase()
        if (p.isEmpty()) return emptyList()
        val map = ranks.getValue(lang)
        val candidates = HashSet<String>()
        map.keys.forEach { word ->
            if (word.startsWith(p) && word != p) candidates += word
        }
        userCounts.forEach { (word, count) ->
            if (count >= LEARN_THRESHOLD && word.startsWith(p) && word != p) candidates += word
        }
        return candidates.sortedBy { score(it, map) }.take(MAX_RESULTS)
    }

    /** Запоминает слово. Слова из стартового словаря не трогаем. */
    fun learn(word: String, lang: KeyboardLanguage) {
        val w = word.lowercase()
        if (w.length < MIN_LEARN_LENGTH || w.any { !it.isLetter() }) return
        if (ranks.getValue(lang).containsKey(w)) return
        userCounts[w] = (userCounts[w] ?: 0) + 1
        if (userCounts.size > USER_LIMIT) {
            val drop = userCounts.entries
                .sortedBy { it.value }
                .take(userCounts.size - USER_LIMIT)
                .map { it.key }
            drop.forEach { userCounts.remove(it) }
        }
        persist()
    }

    private fun score(word: String, map: Map<String, Int>): Int =
        map[word] ?: (1000 - minOf(userCounts[word] ?: 0, 500))

    private fun persist() {
        val json = JSONObject()
        userCounts.forEach { (word, count) -> json.put(word, count) }
        prefs.edit().putString(KEY_WORDS, json.toString()).apply()
    }

    private fun loadUser() {
        val raw = prefs.getString(KEY_WORDS, null) ?: return
        runCatching {
            val json = JSONObject(raw)
            json.keys().forEach { key -> userCounts[key] = json.optInt(key, 0) }
        }
    }
}

private fun loadAsset(context: Context, path: String): List<String> =
    runCatching {
        context.assets.open(path).bufferedReader().use { it.readText() }
    }.getOrDefault("")
        .split(Regex("\\s+"))
        .map { it.lowercase() }
        .filter { it.isNotBlank() }

/** true, если слова отличаются ровно одной правкой: замена, вставка, удаление или перестановка соседних. */
private fun withinOneEdit(a: String, b: String): Boolean {
    if (a == b) return false
    val la = a.length
    val lb = b.length
    if (abs(la - lb) > 1) return false

    if (la == lb) {
        var i = 0
        var edits = 0
        while (i < la) {
            if (a[i] == b[i]) {
                i++
                continue
            }
            edits++
            if (edits > 1) return false
            i += if (i + 1 < la && a[i] == b[i + 1] && a[i + 1] == b[i]) 2 else 1
        }
        return edits == 1
    }

    val shorter = if (la < lb) a else b
    val longer = if (la < lb) b else a
    var si = 0
    var li = 0
    var edits = 0
    while (si < shorter.length && li < longer.length) {
        if (shorter[si] == longer[li]) {
            si++
            li++
        } else {
            edits++
            if (edits > 1) return false
            li++
        }
    }
    edits += (longer.length - li) + (shorter.length - si)
    return edits == 1
}
