package com.privatekeyboard.suggest

import android.content.Context
import com.privatekeyboard.keyboard.KeyboardLanguage
import org.json.JSONObject
import kotlin.math.abs

/**
 * Локальный движок подсказок. Работает только со встроенными списками,
 * assets/dict и SharedPreferences. Сетевых вызовов нет.
 *
 * Порядок слов задаёт частотность: сначала файл из assets (если он есть),
 * затем встроенный список. Слова пользователя учитываются после второго ввода.
 */
class WordEngine(context: Context) {

    companion object {
        private const val PREFS = "user_dictionary"
        private const val KEY_WORDS = "words"
        private const val USER_LIMIT = 2000
        private const val LEARN_THRESHOLD = 2
        private const val MIN_LEARN_LENGTH = 2
        private const val MIN_FUZZY_LENGTH = 3
        private const val MAX_FUZZY_DISTANCE = 2
        private const val AUTOCORRECT_DISTANCE = 1
        private const val MIN_COMPLETIONS = 3
        const val MAX_SUGGESTIONS = 2
        private const val USER_RANK_BASE = 100_000

        private val RU_BUILTIN = """
            я ты он она оно мы вы они это что как так но или и а в на с по из к у о за от для не да нет
            привет спасибо пожалуйста хорошо сейчас потом сегодня завтра вчера очень тоже уже ещё только если
            когда где почему зачем кто какой мой твой наш ваш быть есть был будет могу может нужно надо хочу
            знаю думаю понимаю работа дом время день ночь человек жизнь друг вопрос слово дело место год раз
            сказать сделать идти видеть говорить читать писать посмотреть отлично понятно давай ладно конечно
            наверное больше меньше хороший новый большой маленький первый последний мама папа брат сестра
            телефон сообщение деньги встреча завтрак ужин обед вечер утро спать устал люблю скучаю увидимся
            пока здравствуйте извини простите можно нельзя тут там здесь потому поэтому вообще просто опять
            снова всегда никогда иногда вот приветик приветствую приходи пиши письмо позвони звонок ответ
            помощь проблема поздравляю работать компьютер интернет машина город страна мир вода еда кофе чай
            хлеб собака кошка дети ребята люди слушать понимать думать знать хотеть нравится ответить написать
            отправить получить купить продать ехать лететь гулять домой сюда туда выходной суббота воскресенье
            понедельник пятница минут час неделя месяц правда точно быстро медленно рано поздно легко трудно
            дорого дешево здоровье любовь семья школа учёба университет плохо лучше сильно немного много
            нормально отлично круто блин ага угу окей
        """.trimIndent()

        private val EN_BUILTIN = """
            the be to of and a in that have i it for not on with he as you do at this but his by from they we
            say her she or an will my one all would there their what so up out if about who get which go me
            when make can like time no just him know take people into year your good some could them see other
            than then now look only come its over think also back after use two how our work first well way
            even new want because any these give day most us is are was were hello hi thanks thank please yes
            sorry okay sure today tomorrow yesterday really maybe message meeting phone home great love happy
            call send text where why right going need should good morning night evening world friend family
            mother father brother sister house school money city water food coffee tea car book computer
            internet question answer problem help nice welcome bye see later soon again always never sometimes
            because something nothing everything someone anything company week month hour minute man woman child
            kids name email reply write read watch listen speak talk understand wait leave arrive buy sell
            drive walk
        """.trimIndent()
    }

    private val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private val userCounts = HashMap<String, Int>()

    /** Упорядоченный по частоте список слов на язык, без повторов. */
    private val ordered: Map<KeyboardLanguage, List<String>> = mapOf(
        KeyboardLanguage.RU to buildOrdered(loadAsset(context, "dict/ru.txt"), RU_BUILTIN),
        KeyboardLanguage.EN to buildOrdered(loadAsset(context, "dict/en.txt"), EN_BUILTIN)
    )

    /** Позиция слова в списке: меньше значит частотнее. */
    private val ranks: Map<KeyboardLanguage, Map<String, Int>> = ordered.mapValues { (_, words) ->
        val map = HashMap<String, Int>(words.size * 2)
        words.forEachIndexed { index, word -> map.putIfAbsent(word, index) }
        map
    }

    init {
        loadUser()
    }

    /** true, если слово есть в словаре или выучено пользователем. Регистр не учитывается. */
    fun isKnown(word: String, lang: KeyboardLanguage): Boolean {
        val w = word.lowercase()
        return ranks.getValue(lang).containsKey(w) || (userCounts[w] ?: 0) >= LEARN_THRESHOLD
    }
    
    /** Полный список слов языка для свайп-ввода: стартовый словарь и слова, выученные пользователем. */
    fun dictionary(lang: KeyboardLanguage): List<String> =
        ordered.getValue(lang) + userCounts.filterValues { it >= LEARN_THRESHOLD }.keys

    /**
     * До двух вариантов для центра и правого слота полосы. Слово в полосе
     * не повторяется. Результат в нижнем регистре, регистр восстанавливает контроллер.
     *
     * 1) Продолжения префикса.
     * 2) Если продолжений меньше трёх и слово не известно, лучшее исправление
     *    опечатки (расстояние не больше двух) ставится первым.
     * 3) Если вариантов всё ещё мало, добиваем частыми словами.
     */
    fun candidates(prefix: String, lang: KeyboardLanguage): List<String> {
        val w = prefix.lowercase()
        if (w.isEmpty()) return emptyList()

        val result = LinkedHashSet<String>()
        val completions = complete(w, lang)

        if (completions.size < MIN_COMPLETIONS && !isKnown(w, lang) && w.length >= MIN_FUZZY_LENGTH) {
            val fuzzy = fuzzy(w, lang, MAX_FUZZY_DISTANCE)
            fuzzy.firstOrNull()?.let { result += it }
            result += completions
            result += fuzzy
        } else {
            result += completions
        }

        if (result.size < MAX_SUGGESTIONS) {
            for (word in ordered.getValue(lang)) {
                if (result.size >= MAX_SUGGESTIONS) break
                if (word != w) result += word
            }
        }

        return result.take(MAX_SUGGESTIONS)
    }

    /**
     * Исправление опечатки для автозамены по пробелу. Используется только
     * расстояние 1, чтобы не менять слова слишком агрессивно.
     */
    fun correct(word: String, lang: KeyboardLanguage, maxDistance: Int = AUTOCORRECT_DISTANCE): String? {
        val w = word.lowercase()
        if (w.length < MIN_FUZZY_LENGTH) return null
        return fuzzy(w, lang, maxDistance).firstOrNull()
    }

    /** Слова, начинающиеся с префикса (сам префикс не возвращается), по частоте. */
    fun complete(prefix: String, lang: KeyboardLanguage): List<String> {
        val p = prefix.lowercase()
        if (p.isEmpty()) return emptyList()
        val map = ranks.getValue(lang)
        val found = HashSet<String>()
        map.keys.forEach { word ->
            if (word.startsWith(p) && word != p) found += word
        }
        userCounts.forEach { (word, count) ->
            if (count >= LEARN_THRESHOLD && word.startsWith(p) && word != p) found += word
        }
        return found.sortedBy { rankOf(it, map) }.take(MIN_COMPLETIONS)
    }

    /** Запоминает слово. Слова из встроенного словаря не трогаем. */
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

    /** Слова на расстоянии не больше maxDist, сначала ближе, затем частотнее. */
    private fun fuzzy(word: String, lang: KeyboardLanguage, maxDist: Int): List<String> {
        val map = ranks.getValue(lang)
        val pool = HashSet<String>(map.keys)
        userCounts.forEach { (key, count) ->
            if (count >= LEARN_THRESHOLD) pool += key
        }
        return pool.asSequence()
            .filter { it != word && abs(it.length - word.length) <= maxDist }
            .map { it to editDistance(word, it, maxDist) }
            .filter { it.second <= maxDist }
            .sortedWith(compareBy<Pair<String, Int>>({ it.second }, { rankOf(it.first, map) }))
            .map { it.first }
            .toList()
    }

    private fun rankOf(word: String, map: Map<String, Int>): Int =
        map[word] ?: (USER_RANK_BASE - minOf(userCounts[word] ?: 0, 500))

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

private fun buildOrdered(fromAssets: List<String>, builtin: String): List<String> =
    (fromAssets + splitWords(builtin))
        .filter { it.isNotEmpty() && it.all(Char::isLetter) }
        .distinct()

private fun splitWords(text: String): List<String> =
    text.split(Regex("\\s+"))
        .map { it.lowercase() }
        .filter { it.isNotBlank() }

private fun loadAsset(context: Context, path: String): List<String> =
    runCatching {
        context.assets.open(path).bufferedReader().use { it.readText() }
    }.getOrDefault("").let { splitWords(it) }

/**
 * Расстояние Дамерау–Левенштейна в варианте OSA: вставка, удаление, замена
 * и перестановка соседних букв (каждая операция стоит 1). Если расстояние
 * больше max, возвращает max + 1.
 */
private fun editDistance(a: String, b: String, max: Int): Int {
    if (abs(a.length - b.length) > max) return max + 1
    val n = a.length
    val m = b.length
    var prev2 = IntArray(m + 1)
    var prev = IntArray(m + 1) { it }
    var cur = IntArray(m + 1)

    for (i in 1..n) {
        cur[0] = i
        var rowMin = cur[0]
        for (j in 1..m) {
            val cost = if (a[i - 1] == b[j - 1]) 0 else 1
            var value = minOf(prev[j] + 1, cur[j - 1] + 1, prev[j - 1] + cost)
            if (i > 1 && j > 1 && a[i - 1] == b[j - 2] && a[i - 2] == b[j - 1]) {
                value = minOf(value, prev2[j - 2] + 1)
            }
            cur[j] = value
            if (value < rowMin) rowMin = value
        }
        if (rowMin > max) return max + 1
        val recycled = prev2
        prev2 = prev
        prev = cur
        cur = recycled
    }
    return minOf(prev[m], max + 1)
}
