package com.privatekeyboard.suggest

import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.geometry.Offset
import com.privatekeyboard.keyboard.KeyboardLanguage
import kotlin.math.max

/** Центр буквенной клавиши в координатах сетки. */
data class LetterKey(val letter: Char, val center: Offset)

/**
 * Результат свайп-ввода.
 * best — лучшее слово в нижнем регистре (регистр применяет вызывающий код), null если подходящих нет.
 * alternatives — до двух запасных вариантов для полосы подсказок.
 * letters — последовательность букв, через которые прошла траектория.
 */
data class SwipeResult(
    val best: String?,
    val alternatives: List<String>,
    val letters: String
)

/**
 * Локальный движок свайп-ввода (glide typing). Сети не использует.
 *
 * Алгоритм:
 * 1) Точки траектории переводятся в буквы: ближайшая буквенная клавиша в каждой точке,
 *    повторы подряд схлопываются. Первая буква — старт, последняя — финиш.
 * 2) Из словаря выбираются слова с тем же первым и последним символом.
 * 3) Слова ранжируются по расстоянию Левенштейна до последовательности букв,
 *    при равенстве побеждает более частое слово (раньше в словаре).
 */
class SwipeTypingEngine(private val engine: WordEngine) {

    companion object {
        private const val MIN_WORD_LENGTH = 2
        private const val MAX_WORD_LENGTH = 24
        private const val MIN_SEQUENCE_LENGTH = 2
        private const val MAX_RESULTS = 3
    }

    /** Буквы траектории. maxDistancePx ограничивает расстояние от точки до центра клавиши. */
    fun sequence(path: List<Offset>, keys: List<LetterKey>, maxDistancePx: Float): String {
        val out = StringBuilder()
        for (point in path) {
            val (key, distance) = nearestKey(point, keys) ?: continue
            if (distance > maxDistancePx) continue
            if (out.isEmpty() || out.last() != key.letter) out.append(key.letter)
        }
        return out.toString()
    }

    /**
     * Подбирает слова под траекторию.
     * keyDiameterPx — ширина буквенной клавиши в пикселях, по ней задаётся допуск попадания.
     */
    fun match(
        path: List<Offset>,
        keys: List<LetterKey>,
        keyDiameterPx: Float,
        lang: KeyboardLanguage
    ): SwipeResult {
        val seq = sequence(path, keys, keyDiameterPx * 1.1f)
        if (seq.length < MIN_SEQUENCE_LENGTH) return SwipeResult(null, emptyList(), seq)

        val first = seq.first()
        val last = seq.last()
        val maxCost = max(1, seq.length / 2)

        val candidates = ArrayList<Triple<String, Int, Int>>()
        engine.dictionary(lang).forEachIndexed { rank, word ->
            if (word.length < MIN_WORD_LENGTH || word.length > MAX_WORD_LENGTH) return@forEachIndexed
            if (word.first() != first || word.last() != last) return@forEachIndexed
            val cost = levenshtein(word, seq)
            if (cost <= maxCost) candidates += Triple(word, cost, rank)
        }

        candidates.sortWith(compareBy<Triple<String, Int, Int>>({ it.second }, { it.third }))
        val ordered = candidates.map { it.first }.distinct()

        return SwipeResult(
            best = ordered.firstOrNull(),
            alternatives = ordered.drop(1).take(MAX_RESULTS - 1),
            letters = seq
        )
    }

    private fun nearestKey(point: Offset, keys: List<LetterKey>): Pair<LetterKey, Float>? {
        var best: LetterKey? = null
        var bestDistance = Float.MAX_VALUE
        for (key in keys) {
            val d = (point - key.center).getDistance()
            if (d < bestDistance) {
                bestDistance = d
                best = key
            }
        }
        return best?.let { it to bestDistance }
    }

    private fun levenshtein(a: String, b: String): Int {
        var prev = IntArray(b.length + 1) { it }
        var cur = IntArray(b.length + 1)
        for (i in 1..a.length) {
            cur[0] = i
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                cur[j] = minOf(prev[j] + 1, cur[j - 1] + 1, prev[j - 1] + cost)
            }
            val swap = prev
            prev = cur
            cur = swap
        }
        return prev[b.length]
    }
}

/**
 * Точки следа за пальцем для отрисовки. Старые точки удаляются, поэтому хвост затухает.
 * Отрисовка выполняется в KeyboardGrid.
 */
class SwipeTrail(private val maxPoints: Int = 40) {

    val points = mutableStateListOf<Offset>()

    fun add(point: Offset) {
        points += point
        while (points.size > maxPoints) points.removeAt(0)
    }

    fun clear() {
        points.clear()
    }
}
