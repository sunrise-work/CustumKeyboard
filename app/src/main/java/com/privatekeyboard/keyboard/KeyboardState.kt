package com.privatekeyboard.keyboard

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Панель, которая занимает область под Toolbar. KEYS — обычная сетка клавиш. */
enum class KeyboardPanel { KEYS, EDITOR, CLIPBOARD, TRANSLATOR, TOOLBAR_CONFIG }

class KeyboardState {

    var language by mutableStateOf(KeyboardLanguage.RU)
        private set

    var mode by mutableStateOf(KeyboardMode.LETTERS)
        private set

    var shift by mutableStateOf(ShiftState.OFF)
        private set

    var panel by mutableStateOf(KeyboardPanel.KEYS)
        private set

    fun toggleLanguage() {
        language = if (language == KeyboardLanguage.RU) KeyboardLanguage.EN else KeyboardLanguage.RU
    }

    fun switchMode(target: KeyboardMode) {
        mode = target
    }

    fun onShiftPressed() {
        shift = when (shift) {
            ShiftState.OFF -> ShiftState.ONCE
            ShiftState.ONCE -> ShiftState.LOCKED
            ShiftState.LOCKED -> ShiftState.OFF
        }
    }

    /** Сбрасывает одноразовый Shift после ввода символа. */
    fun consumeOneShotShift() {
        if (shift == ShiftState.ONCE) shift = ShiftState.OFF
    }

    /**
     * Автоматический Shift для нового предложения. Не трогает фиксированный Shift.
     * Если on = false, сбрасывает только одноразовый Shift.
     */
    fun setAutoShift(on: Boolean) {
        if (on) {
            if (shift == ShiftState.OFF) shift = ShiftState.ONCE
        } else if (shift == ShiftState.ONCE) {
            shift = ShiftState.OFF
        }
    }

    fun applyCase(value: String): String =
        if (shift != ShiftState.OFF) value.uppercase() else value

    /** Повторное нажатие на активную панель возвращает к клавишам. */
    fun togglePanel(target: KeyboardPanel) {
        panel = if (panel == target) KeyboardPanel.KEYS else target
    }

    fun closePanel() {
        panel = KeyboardPanel.KEYS
    }
}
