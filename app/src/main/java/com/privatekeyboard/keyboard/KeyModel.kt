package com.privatekeyboard.keyboard

enum class KeyboardLanguage { RU, EN }

enum class KeyboardMode { LETTERS, SYMBOLS }

enum class ShiftState { OFF, ONCE, LOCKED }

sealed class KeyAction {
    data class Text(val value: String) : KeyAction()
    data object Shift : KeyAction()
    data object Backspace : KeyAction()
    data object Enter : KeyAction()
    data object Space : KeyAction()
    data object SwitchToSymbols : KeyAction()
    data object SwitchToLetters : KeyAction()
    data object SwitchLanguage : KeyAction()
    data object Spacer : KeyAction()
    /** Открывает панель эмодзи. */
    data object Emoji : KeyAction()
}

data class KeyModel(
    val label: String,
    val action: KeyAction,
    val weight: Float = 1f,
    val popups: List<String> = emptyList()
)
