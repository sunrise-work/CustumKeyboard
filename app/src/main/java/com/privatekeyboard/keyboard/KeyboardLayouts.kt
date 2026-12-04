package com.privatekeyboard.keyboard

object KeyboardLayouts {

    /**
     * Дополнительные символы букв по образцу Gboard. Первый символ — главный:
     * он подсвечивается при потягивании вверх и первым стоит в меню удержания.
     */
    private val letterPopups: Map<String, List<String>> = mapOf(
        // Верхний ряд RU: цифры 1–0 по порядку, на «е» ё первой.
        "й" to listOf("1"),
        "ц" to listOf("2"),
        "у" to listOf("3"),
        "к" to listOf("4"),
        "е" to listOf("ё", "5"),
        "н" to listOf("6"),
        "г" to listOf("7"),
        "ш" to listOf("8"),
        "щ" to listOf("9"),
        "з" to listOf("0"),
        "х" to listOf("[", "]"),

        // Средний ряд RU
        "ф" to listOf("@"),
        "ы" to listOf("#"),
        "в" to listOf("₽"),
        "а" to listOf("_"),
        "п" to listOf("&"),
        "р" to listOf("-"),
        "о" to listOf("+"),
        "л" to listOf("("),
        "д" to listOf(")"),
        "ж" to listOf("/"),
        "э" to listOf("~"),

        // Нижний ряд RU: на «ь» ъ первой.
        "я" to listOf("*"),
        "ч" to listOf("\""),
        "с" to listOf("'"),
        "м" to listOf(":"),
        "и" to listOf(";"),
        "т" to listOf("?"),
        "ь" to listOf("ъ", "!"),
        "б" to listOf("«", "»"),
        "ю" to listOf("%", "="),

        // Верхний ряд EN: цифры 1–0 по порядку.
        "q" to listOf("1"),
        "w" to listOf("2"),
        "e" to listOf("3"),
        "r" to listOf("4"),
        "t" to listOf("5"),
        "y" to listOf("6"),
        "u" to listOf("7"),
        "i" to listOf("8"),
        "o" to listOf("9"),
        "p" to listOf("0"),

        // Средний ряд EN
        "a" to listOf("@"),
        "s" to listOf("#"),
        "d" to listOf("$"),
        "f" to listOf("_"),
        "g" to listOf("&"),
        "h" to listOf("-"),
        "j" to listOf("+"),
        "k" to listOf("("),
        "l" to listOf(")"),

        // Нижний ряд EN
        "z" to listOf("*"),
        "x" to listOf("\"", "«", "»"),
        "c" to listOf("'"),
        "v" to listOf(":"),
        "b" to listOf(";"),
        "n" to listOf("!", "="),
        "m" to listOf("?", "%")
    )

    /** Дополнительные символы для символьного режима (?123). */
    private val symbolPopups: Map<String, List<String>> = mapOf(
        "-" to listOf("–", "—", "•"),
        "." to listOf("…"),
        "$" to listOf("€", "£", "¥", "¢"),
        "&" to listOf("§"),
        "(" to listOf("[", "{", "<"),
        ")" to listOf("]", "}", ">"),
        "\"" to listOf("«", "»", "„", "“", "”"),
        "'" to listOf("‘", "’")
    )

    private val ruLetters: List<List<KeyModel>> = listOf(
        listOf("й", "ц", "у", "к", "е", "н", "г", "ш", "щ", "з", "х").map { letterKey(it) },
        listOf("ф", "ы", "в", "а", "п", "р", "о", "л", "д", "ж", "э").map { letterKey(it) },
        buildList {
            add(KeyModel("⇧", KeyAction.Shift, weight = 1.5f))
            listOf("я", "ч", "с", "м", "и", "т", "ь", "б", "ю").forEach { add(letterKey(it)) }
            add(KeyModel("⌫", KeyAction.Backspace, weight = 1.5f))
        }
    )

    private val enLetters: List<List<KeyModel>> = listOf(
        listOf("q", "w", "e", "r", "t", "y", "u", "i", "o", "p").map { letterKey(it) },
        listOf("a", "s", "d", "f", "g", "h", "j", "k", "l").map { letterKey(it) },
        buildList {
            add(KeyModel("⇧", KeyAction.Shift, weight = 1.5f))
            listOf("z", "x", "c", "v", "b", "n", "m").forEach { add(letterKey(it)) }
            add(KeyModel("⌫", KeyAction.Backspace, weight = 1.5f))
        }
    )

    private val symbols: List<List<KeyModel>> = listOf(
        listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0")
            .map { letter(it) },
        listOf("@", "#", "$", "_", "&", "-", "+", "(", ")", "/")
            .map { symbolKey(it) },
        buildList {
            add(KeyModel("=\\<", KeyAction.Spacer, weight = 1.5f))
            listOf("*", "\"", "'", ":", ";", "!", "?")
                .forEach { add(symbolKey(it)) }
            add(KeyModel("⌫", KeyAction.Backspace, weight = 1.5f))
        }
    )

    private val digitRow: List<KeyModel> =
        listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0").map { letter(it) }

    private fun letter(value: String, popups: List<String> = emptyList()) =
        KeyModel(label = value, action = KeyAction.Text(value), popups = popups)

    private fun letterKey(value: String) = letter(value, letterPopups[value].orEmpty())

    private fun symbolKey(value: String) = letter(value, symbolPopups[value].orEmpty())

    fun rows(language: KeyboardLanguage, mode: KeyboardMode): List<List<KeyModel>> =
        when (mode) {
            KeyboardMode.SYMBOLS -> symbols
            KeyboardMode.LETTERS -> when (language) {
                KeyboardLanguage.RU -> ruLetters
                KeyboardLanguage.EN -> enLetters
            }
        }

    fun digits(): List<KeyModel> = digitRow

    fun bottomRow(language: KeyboardLanguage, mode: KeyboardMode): List<KeyModel> {
        val modeKey = if (mode == KeyboardMode.LETTERS) {
            KeyModel("?123", KeyAction.SwitchToSymbols, weight = 1.5f)
        } else {
            KeyModel("АБВ", KeyAction.SwitchToLetters, weight = 1.5f)
        }
        val langLabel = if (language == KeyboardLanguage.RU) "RU" else "EN"
        return listOf(
            modeKey,
            KeyModel("☺\uFE0E", KeyAction.Emoji, weight = 1f),
            KeyModel(langLabel, KeyAction.SwitchLanguage, weight = 1f),
            KeyModel(",", KeyAction.Text(","), weight = 1f),
            KeyModel("Пробел", KeyAction.Space, weight = 4f),
            KeyModel(".", KeyAction.Text("."), weight = 1f, popups = listOf("…")),
            KeyModel("⏎", KeyAction.Enter, weight = 1.5f)
        )
    }
}
