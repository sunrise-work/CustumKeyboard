package com.privatekeyboard.clipboard

import android.content.ClipboardManager
import android.content.Context
import androidx.compose.runtime.mutableStateListOf
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class ClipItem(
    val id: String,
    val text: String,
    val pinned: Boolean,
    val time: Long
)

/**
 * Локальная история буфера обмена. Хранится только в SharedPreferences
 * приложения (MODE_PRIVATE). Закреплённые элементы не удаляются при очистке.
 */
class ClipboardHistory(context: Context) {

    companion object {
        private const val PREFS = "clipboard_history"
        private const val KEY_ITEMS = "items"
        private const val MAX_HISTORY = 50
        private const val MAX_PINNED = 30
        private const val MAX_ITEM_CHARS = 10_000
    }

    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    val items = mutableStateListOf<ClipItem>()

    init {
        load()
    }

    fun add(raw: String) {
        if (raw.isBlank() || raw.length > MAX_ITEM_CHARS) return
        val existing = items.firstOrNull { it.text == raw }
        if (existing != null) {
            items.remove(existing)
            items.add(existing.copy(time = System.currentTimeMillis()))
        } else {
            items.add(
                ClipItem(
                    id = UUID.randomUUID().toString(),
                    text = raw,
                    pinned = false,
                    time = System.currentTimeMillis()
                )
            )
        }
        normalize()
    }

    fun togglePin(id: String) {
        val index = items.indexOfFirst { it.id == id }
        if (index >= 0) items[index] = items[index].copy(pinned = !items[index].pinned)
        normalize()
    }

    fun remove(id: String) {
        items.removeAll { it.id == id }
        persist()
    }

    fun clearUnpinned() {
        items.removeAll { !it.pinned }
        persist()
    }

    private fun normalize() {
        val sorted = items.sortedWith(
            compareByDescending<ClipItem> { it.pinned }.thenByDescending { it.time }
        )
        val pinned = sorted.filter { it.pinned }.take(MAX_PINNED)
        val unpinned = sorted.filter { !it.pinned }.take(MAX_HISTORY)
        items.clear()
        items.addAll(pinned + unpinned)
        persist()
    }

    private fun persist() {
        val array = JSONArray()
        items.forEach {
            array.put(
                JSONObject()
                    .put("id", it.id)
                    .put("text", it.text)
                    .put("pinned", it.pinned)
                    .put("time", it.time)
            )
        }
        prefs.edit().putString(KEY_ITEMS, array.toString()).apply()
    }

    private fun load() {
        val raw = prefs.getString(KEY_ITEMS, null) ?: return
        runCatching {
            val array = JSONArray(raw)
            for (i in 0 until array.length()) {
                val o = array.getJSONObject(i)
                items.add(
                    ClipItem(
                        id = o.getString("id"),
                        text = o.getString("text"),
                        pinned = o.getBoolean("pinned"),
                        time = o.getLong("time")
                    )
                )
            }
        }
        normalize()
    }
}

/** Текст из системного буфера, если он есть. */
fun ClipboardManager.currentText(): String? =
    primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.text?.toString()