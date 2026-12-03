package com.privatekeyboard.suggest

import android.content.Context
import androidx.compose.runtime.mutableStateListOf
import org.json.JSONArray
import org.json.JSONObject
import java.security.SecureRandom
import java.util.Collections

/**
 * Шаблон: короткий триггер, текст для вставки и подпись для подсказки.
 * secret = true означает пароль: в подсказке и в настройках значение маскируется.
 */
data class Snippet(
    val trigger: String,
    val value: String,
    val label: String,
    val secret: Boolean
)

/** Текст кнопки в подсказке. Пароли показываются только подписью. */
fun Snippet.display(): String = if (secret) "🔒 $label" else label

/**
 * Локальное хранилище шаблонов. Хранится в SharedPreferences, сети нет.
 * Значения не шифруются: для паролей рекомендуется EncryptedSharedPreferences.
 */
class SnippetsStore private constructor(context: Context) {

    companion object {
        private const val PREFS = "snippets"
        private const val KEY = "items"
        const val MAX_ITEMS = 100

        @Volatile
        private var instance: SnippetsStore? = null

        fun get(context: Context): SnippetsStore {
            instance?.let { return it }
            return synchronized(this) {
                instance ?: SnippetsStore(context.applicationContext).also { instance = it }
            }
        }
    }

    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** Список для Compose: изменения перерисовывают настройки и подсказки. */
    val items = mutableStateListOf<Snippet>()

    init {
        load()
    }

    /**
     * Добавляет шаблон. Триггер без пробелов, значение не пустое.
     * Шаблон с тем же триггером заменяется. Возвращает false, если данные некорректны.
     */
    fun add(trigger: String, value: String, label: String, secret: Boolean): Boolean {
        val t = trigger.trim()
        if (t.isEmpty() || t.any { it.isWhitespace() }) return false
        if (value.isEmpty()) return false
        if (items.size >= MAX_ITEMS && items.none { it.trigger.equals(t, ignoreCase = true) }) return false
        val shownLabel = label.trim().ifEmpty { if (secret) "пароль" else value.take(24) }
        items.removeAll { it.trigger.equals(t, ignoreCase = true) }
        items.add(Snippet(t, value, shownLabel, secret))
        persist()
        return true
    }

    fun remove(trigger: String) {
        items.removeAll { it.trigger == trigger }
        persist()
    }

    /**
     * Ищет шаблон для набранного фрагмента. Точное совпадение важнее.
     * Частичное совпадение работает от двух символов.
     */
    fun match(token: String): Snippet? {
        if (token.isEmpty()) return null
        val t = token.lowercase()
        items.firstOrNull { it.trigger.lowercase() == t }?.let { return it }
        if (t.length < 2) return null
        return items.firstOrNull { it.trigger.lowercase().startsWith(t) }
    }

    private fun persist() {
        val array = JSONArray()
        items.forEach { snippet ->
            array.put(
                JSONObject()
                    .put("trigger", snippet.trigger)
                    .put("value", snippet.value)
                    .put("label", snippet.label)
                    .put("secret", snippet.secret)
            )
        }
        prefs.edit().putString(KEY, array.toString()).apply()
    }

    private fun load() {
        runCatching {
            val array = JSONArray(prefs.getString(KEY, null) ?: "[]")
            for (i in 0 until array.length()) {
                val o = array.getJSONObject(i)
                items.add(
                    Snippet(
                        trigger = o.getString("trigger"),
                        value = o.getString("value"),
                        label = o.optString("label", ""),
                        secret = o.optBoolean("secret", false)
                    )
                )
            }
        }
    }
}

/**
 * Генерирует сложный пароль криптостойким генератором. Содержит буквы разного регистра,
 * цифры и символы. Сети не использует.
 */
fun generatePassword(length: Int = 16): String {
    val upper = "ABCDEFGHJKLMNPQRSTUVWXYZ"
    val lower = "abcdefghijkmnopqrstuvwxyz"
    val digits = "23456789"
    val symbols = "!@#\$%^&*-_=+?"
    val all = upper + lower + digits + symbols
    val random = SecureRandom()

    val chars = mutableListOf(upper, lower, digits, symbols)
        .map { it[random.nextInt(it.length)] }
        .toMutableList()
    while (chars.size < length) {
        chars.add(all[random.nextInt(all.length)])
    }
    Collections.shuffle(chars, random)
    return chars.joinToString("")
}
