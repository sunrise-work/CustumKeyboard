package com.privatekeyboard.suggest

import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.geometry.Offset
import com.privatekeyboard.keyboard.KeyboardLanguage
import kotlin.math.abs
import kotlin.math.max

/** Центр буквенной клавиши в координатах экрана. */
data class LetterKey(val letter: Char, val center: Offset)

/**
 * Результат свайп-ввода.
 * best — лучшее слово в нижнем регистре (регистр применяет вызывающий код), null если подходящих нет.
 * alternatives — до двух запасных вариантов для полосы подсказок.
 * letters — последовательность букв, по которой выбрано слово.
 */
data class SwipeResult(
    val best: String?,
    val alternatives: List<String>,
    val letters: String
)

/**
 * Локальный движок свайп-ввода. Сети не использует.
 *
 * Алгоритм:
 * 1) Траектория разбивается на посещения клавиш: подряд идущие точки над одной клавишей.
 *    Посещение учитывается, если палец в клавише задержался, изменил направление
 *    или остановился. Проходные буквы, через которые палец проскочил по прямой, отбрасываются.
 *    Первое и последнее посещение сохраняются всегда.
 * 2) Повторная буква допускается, если палец вышел из клавиши и вернулся в неё (двойные буквы).
 * 3) Слова сравниваются с последовательностью взвешенным расстоянием Левенштейна:
 *    замена на соседнюю клавишу дешевле замены на далёкую, ошибка в первой и последней
 *    букве стоит дороже. Слово с первой или последней буквой, не соседней с жестом, не предлагается.
 * 4) Итоговый балл учитывает частотность: раньше в словаре — немного выше.
 */
class SwipeTypingEngine(private val engine: WordEngine) {

    companion object {
        private const val MIN_WORD_LENGTH = 2
        private const val MAX_WORD_LENGTH = 24
        private const val MIN_SEQUENCE_LENGTH = 2
        private const val MAX_RESULTS = 3

        /** Сколько подряд точек внутри клавиши считаются задержкой пальца. */
        private const val DWELL_SAMPLES = 5

        /** Точка считается изгибом, если угол между соседними отрезками больше 60°: cos < 0.5. */
        private const val TURN_COS = 0.5f

        /** Меньше этого смещения между точками (px) палец считается остановившимся. */
        private const val STOP_PX = 3f

        /** Точка попадает в клавишу, если ближе этой доли ширины клавиши к её центру. */
        private const val HIT_RATIO = 0.6f

        /** Клавиши соседние, если центры ближе этой доли ширины клавиши. */
        private const val NEIGHBOR_RATIO = 1.6f

        /** Множитель стоимости ошибки в первой и последней букве. */
        private const val EDGE_WEIGHT = 2.0
        private const val NEIGHBOR_SUB = 0.5
        private const val FAR_SUB = 1.0
        private const val INDEL = 1.0

        /** Максимальная нормированная ошибка, при которой слово ещё предлагается. */
        private const val MAX_NORM_COST = 0.55

        /** Бонус за частотность: самые частые слова получают до этой поправки. */
        private const val FREQ_BONUS = 0.12
        private const val FREQ_WINDOW = 500
    }

    /** Посещение клавиши: буква и признак, что палец в ней задержался или изменил направление. */
    private data class Visit(val letter: Char, val deliberate: Boolean)

    /**
     * Буквы траектории с фильтрацией проходных. keyDiameterPx — ширина буквенной клавиши.
     */
    fun sequence(path: List<Offset>, keys: List<LetterKey>, keyDiameterPx: Float): String {
        val visits = visits(path, keys, keyDiameterPx)
        if (visits.isEmpty()) return ""
        val last = visits.lastIndex
        val out = StringBuilder()
        visits.forEachIndexed { index, visit ->
            if (visit.deliberate || index == 0 || index == last) out.append(visit.letter)
        }
        return out.toString()
    }

    /**
     * Подбирает слова под траекторию. keyDiameterPx — ширина буквенной клавиши в пикселях.
     */
    fun match(
        path: List<Offset>,
        keys: List<LetterKey>,
        keyDiameterPx: Float,
        lang: KeyboardLanguage
    ): SwipeResult {
        val seq = sequence(path, keys, keyDiameterPx)
        if (seq.length < MIN_SEQUENCE_LENGTH) return SwipeResult(null, emptyList(), seq)

        val neighbors = neighborPairs(keys, keyDiameterPx)
        val scored = ArrayList<Pair<String, Double>>()

        engine.dictionary(lang).forEachIndexed { rank, word ->
            if (word.length < MIN_WORD_LENGTH || word.length > MAX_WORD_LENGTH) return@forEachIndexed
            if (abs(word.length - seq.length) > max(2, seq.length / 2)) return@forEachIndexed
            if (!closeEnough(word.first(), seq.first(), neighbors)) return@forEachIndexed
            if (!closeEnough(word.last(), seq.last(), neighbors)) return@forEachIndexed

            val cost = weightedDistance(word, seq, neighbors)
            val norm = cost / max(word.length, seq.length)
            if (norm > MAX_NORM_COST) return@forEachIndexed

            val bonus = FREQ_BONUS * (1.0 - minOf(rank, FREQ_WINDOW).toDouble() / FREQ_WINDOW)
            scored += word to (norm - bonus)
        }

        scored.sortBy { it.second }
        val ordered = scored.map { it.first }.distinct()

        return SwipeResult(
            best = ordered.firstOrNull(),
            alternatives = ordered.drop(1).take(MAX_RESULTS - 1),
            letters = seq
        )
    }

    /** Посещения клавиш: подряд идущие точки над одной клавишей с признаком задержки или изгиба. */
    private fun visits(path: List<Offset>, keys: List<LetterKey>, keyDiameterPx: Float): List<Visit> {
        if (path.isEmpty() || keys.isEmpty()) return emptyList()
        val radius = keyDiameterPx * HIT_RATIO
        val hits: List<Pair<LetterKey, Float>?> = path.map { point ->
            nearestKey(point, keys)?.takeIf { it.second <= radius }
        }

        val result = ArrayList<Visit>()
        var i = 0
        while (i < path.size) {
            val hit = hits[i]
            if (hit == null) {
                i++
                continue
            }
            val letter = hit.first.letter
            var j = i
            while (j + 1 < path.size && hits[j + 1]?.first?.letter == letter) j++

            val count = j - i + 1
            val turned = (max(1, i)..minOf(path.size - 2, j)).any { isTurnOrStop(path, it) }
            result += Visit(letter, deliberate = count >= DWELL_SAMPLES || turned)
            i = j + 1
        }
        return result
    }

    /** true, если в точке k палец остановился или резко изменил направление. */
    private fun isTurnOrStop(path: List<Offset>, k: Int): Boolean {
        val v1 = path[k] - path[k - 1]
        val v2 = path[k + 1] - path[k]
        val l1 = v1.getDistance()
        val l2 = v2.getDistance()
        if (l2 < STOP_PX) return true
        if (l1 < STOP_PX) return false
        val cos = (v1.x * v2.x + v1.y * v2.y) / (l1 * l2)
        return cos < TURN_COS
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

    /** Пары соседних клавиш, в обе стороны. */
    private fun neighborPairs(keys: List<LetterKey>, keyDiameterPx: Float): Set<Long> {
        val limit = keyDiameterPx * NEIGHBOR_RATIO
        val result = HashSet<Long>()
        for (a in keys) {
            for (b in keys) {
                if (a.letter == b.letter) continue
                if ((a.center - b.center).getDistance() <= limit) {
                    result += pairKey(a.letter, b.letter)
                }
            }
        }
        return result
    }

    private fun pairKey(a: Char, b: Char): Long = (a.code.toLong() shl 16) or b.code.toLong()

    private fun closeEnough(a: Char, b: Char, neighbors: Set<Long>): Boolean =
        a == b || pairKey(a, b) in neighbors

    /** Взвешенное расстояние Левенштейна между словом и последовательностью букв жеста. */
    private fun weightedDistance(word: String, seq: String, neighbors: Set<Long>): Double {
        val n = word.length
        val m = seq.length
        var prev = DoubleArray(m + 1) { it * INDEL }
        var cur = DoubleArray(m + 1)

        for (i in 1..n) {
            cur[0] = i * INDEL
            for (j in 1..m) {
                val a = word[i - 1]
                val b = seq[j - 1]
                val sub = if (a == b) {
                    0.0
                } else {
                    val edge = (i == 1 && j == 1) || (i == n && j == m)
                    substitution(a, b, neighbors, edge)
                }
                cur[j] = minOf(prev[j] + INDEL, cur[j - 1] + INDEL, prev[j - 1] + sub)
            }
            val swap = prev
            prev = cur
            cur = swap
        }
        return prev[m]
    }

    private fun substitution(a: Char, b: Char, neighbors: Set<Long>, edge: Boolean): Double {
        val base = if (pairKey(a, b) in neighbors) NEIGHBOR_SUB else FAR_SUB
        return if (edge) base * EDGE_WEIGHT else base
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
