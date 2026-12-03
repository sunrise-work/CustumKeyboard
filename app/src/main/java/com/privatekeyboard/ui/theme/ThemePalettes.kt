package com.privatekeyboard.ui.theme

/**
 * Готовые оттенки для конструктора своей темы. Каждый список содержит 14 значений ARGB.
 */
object ThemePalettes {

    val background: List<Int> = argb(
        0xFFFFFFFF, 0xFFF5F5F7, 0xFFE6E9EF, 0xFFFFF8E1, 0xFFE8F5E9, 0xFFE3F2FD, 0xFFF3E5F5,
        0xFFFFEBEE, 0xFFFFFDE7, 0xFF1E1F22, 0xFF000000, 0xFF0B0F1F, 0xFF2E3440, 0xFF282A36
    )

    val keyBackground: List<Int> = argb(
        0xFFFFFFFF, 0xFFFAFAFA, 0xFFF2F3F7, 0xFFFFF9C4, 0xFFE8F5E9, 0xFFE3F2FD, 0xFFF3E5F5,
        0xFFFFEBEE, 0xFF2B2D31, 0xFF383A40, 0xFF3B4252, 0xFF44475A, 0xFF141B33, 0xFF1A1A1A
    )

    val specialKeyBackground: List<Int> = argb(
        0xFFE0E0E0, 0xFFD6D9E0, 0xFFCFD8DC, 0xFFFFE082, 0xFFC8E6C9, 0xFFBBDEFB, 0xFFE1BEE7,
        0xFFFFCDD2, 0xFF3A3D44, 0xFF4A4D55, 0xFF4C566A, 0xFF6272A4, 0xFF1E2A4F, 0xFF2A2A2A
    )

    val text: List<Int> = argb(
        0xFF1C1B1F, 0xFF000000, 0xFF212121, 0xFF37474F, 0xFF1B5E20, 0xFF0D47A1, 0xFF4A148C,
        0xFFB71C1C, 0xFFE3E3E3, 0xFFFFFFFF, 0xFFECEFF4, 0xFFF8F8F2, 0xFFE0FBFF, 0xFFFFD54F
    )

    val accent: List<Int> = argb(
        0xFF3D5AFE, 0xFF1E88E5, 0xFF00897B, 0xFF43A047, 0xFFFFCC00, 0xFFFB8C00, 0xFFE53935,
        0xFFEC407A, 0xFF8E24AA, 0xFF6D4C41, 0xFF26C6DA, 0xFFFF2E97, 0xFF88C0D0, 0xFFBD93F9
    )

    /** Форматирует цвет как HEX для подписи под палитрой, например #3D5AFE. */
    fun hex(argb: Int): String = "#%06X".format(argb and 0xFFFFFF)

    private fun argb(vararg values: Long): List<Int> = values.map { it.toInt() }
}
