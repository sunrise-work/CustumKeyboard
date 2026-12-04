package com.privatekeyboard.toolbar

import android.content.Context
import androidx.compose.runtime.mutableStateListOf
import com.privatekeyboard.keyboard.KeyboardPanel

enum class ToolbarButton(val label: String, val title: String, val panel: KeyboardPanel) {
    CLIPBOARD("Буфер", "Буфер обмена", KeyboardPanel.CLIPBOARD),
    EDITOR("Редактор", "Редактор текста", KeyboardPanel.EDITOR),
    TRANSLATOR("Перевод", "Переводчик", KeyboardPanel.TRANSLATOR),
    EMOJI("Эмодзи", "Эмодзи", KeyboardPanel.EMOJI),
    SETTINGS("⚙", "Настройки", KeyboardPanel.TOOLBAR_CONFIG)
}

/**
 * Порядок и видимость кнопок Toolbar. Кнопка SETTINGS скрыть нельзя.
 */
class ToolbarConfig(context: Context) {

    companion object {
        private const val PREFS = "toolbar_config"
        private const val KEY_ORDER = "order"
        private const val KEY_HIDDEN = "hidden"
    }

    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    val order = mutableStateListOf<ToolbarButton>()
    val hidden = mutableStateListOf<ToolbarButton>()

    init {
        reload()
    }

    fun visibleButtons(): List<ToolbarButton> = order.filter { it !in hidden }

    fun moveUp(button: ToolbarButton) {
        val index = order.indexOf(button)
        if (index > 0) {
            order.removeAt(index)
            order.add(index - 1, button)
            save()
        }
    }

    fun moveDown(button: ToolbarButton) {
        val index = order.indexOf(button)
        if (index in 0 until order.lastIndex) {
            order.removeAt(index)
            order.add(index + 1, button)
            save()
        }
    }

    fun toggleVisible(button: ToolbarButton) {
        if (button == ToolbarButton.SETTINGS) return
        if (button in hidden) hidden.remove(button) else hidden.add(button)
        save()
    }

    /** Перечитывает сохранённые значения. Новые кнопки добавляются в конец порядка. */
    fun reload() {
        val savedOrder = prefs.getString(KEY_ORDER, null)
            ?.split(",")
            ?.mapNotNull { name -> runCatching { ToolbarButton.valueOf(name) }.getOrNull() }
            .orEmpty()
        order.clear()
        order.addAll((savedOrder + ToolbarButton.entries).distinct())

        val savedHidden = prefs.getStringSet(KEY_HIDDEN, emptySet()).orEmpty()
            .mapNotNull { name -> runCatching { ToolbarButton.valueOf(name) }.getOrNull() }
            .filter { it != ToolbarButton.SETTINGS }
        hidden.clear()
        hidden.addAll(savedHidden)
    }

    private fun save() {
        prefs.edit()
            .putString(KEY_ORDER, order.joinToString(",") { it.name })
            .putStringSet(KEY_HIDDEN, hidden.map { it.name }.toSet())
            .apply()
    }
}
