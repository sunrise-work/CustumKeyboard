package com.privatekeyboard.keyboard

object KeyboardLayouts {

    private val popupMap: Map<String, List<String>> = mapOf(
        "е" to listOf("ё"),
        "ь" to listOf("ъ"),
        "а" to listOf("@"),
        "о" to listOf("°"),
        "и" to listOf("й"),
        "н" to listOf("№"),
        "у" to listOf("ү"),
        "к" to listOf("ќ"),
        "a" to listOf("à", "á", "â", "ä", "æ", "ã", "å"),
        "e" to listOf("è", "é", "ê", "ë", "ē"),
        "i" to listOf("ì", "í", "î", "ï"),
        "o" to listOf("ò", "ó", "ô", "ö", "õ", "ø"),
        "u" to listOf("ù", "ú", "û", "ü"),
        "s" to listOf("ß", "ś", "š"),
        "c" to listOf("ç", "ć", "č"),
        "n" to listOf("ñ", "ń"),
        "y" to listOf("ý", "ÿ"),
        "-" to listOf("–", "—", "•"),
        "." to listOf("…"),
        "$" to listOf("€", "£", "¥", "¢"),
        "&" to listOf("§"),
        "(" to listOf("[", "{", "<"),
        ")" to listOf("]", "}", ">"),
        "\"" to listOf("«", "»", "„", "“", "”"),
        "'" to listOf("‘", "’")
    )

    private fun popupsFor(value: String): List<String> = popupMap[value].orEmpty()

    private fun letter(value: String, popups: List<String> = emptyList()) =
        KeyModel(label = value, action = KeyAction.Text(value), popups = popups)

    private val ruLetters: List<List<KeyModel>> = listOf(
        listOf("й", "ц", "у", "к", "е", "н", "г", "ш", "щ", "з", "х")
            .map { letter(it, popups = popupsFor(it)) },
        listOf("ф", "ы", "в", "а", "п", "р", "о", "л", "д", "ж", "э")
            .map { letter(it, popups = popupsFor(it)) },
        buildList {
            add(KeyModel("⇧", KeyAction.Shift, weight = 1.5f))
            listOf("я", "ч", "с", "м", "и", "т", "ь", "б", "ю")
                .forEach { add(letter(it, popups = popupsFor(it))) }
            add(KeyModel("⌫", KeyAction.Backspace, weight = 1.5f))
        }
    )

    private val enLetters: List<List<KeyModel>> = listOf(
        listOf("q", "w", "e", "r", "t", "y", "u", "i", "o", "p")
            .map { letter(it, popups = popupsFor(it)) },
        listOf("a", "s", "d", "f", "g", "h", "j", "k", "l")
            .map { letter(it, popups = popupsFor(it)) },
        buildList {
            add(KeyModel("⇧", KeyAction.Shift, weight = 1.5f))
            listOf("z", "x", "c", "v", "b", "n", "m")
                .forEach { add(letter(it, popups = popupsFor(it))) }
            add(KeyModel("⌫", KeyAction.Backspace, weight = 1.5f))
        }
    )

    private val symbols: List<List<KeyModel>> = listOf(
        listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0")
            .map { letter(it) },
        listOf("@", "#", "$", "_", "&", "-", "+", "(", ")", "/")
            .map { letter(it, popups = popupsFor(it)) },
        buildList {
            add(KeyModel("=\\<", KeyAction.Spacer, weight = 1.5f))
            listOf("*", "\"", "'", ":", ";", "!", "?")
                .forEach { add(letter(it, popups = popupsFor(it))) }
            add(KeyModel("⌫", KeyAction.Backspace, weight = 1.5f))
        }
    )

    private val digitRow: List<KeyModel> =
        listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0").map { letter(it) }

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
            KeyModel(langLabel, KeyAction.SwitchLanguage, weight = 1f),
            KeyModel(",", KeyAction.Text(","), weight = 1f),
            KeyModel("Пробел", KeyAction.Space, weight = 4f),
            KeyModel(".", KeyAction.Text("."), weight = 1f, popups = listOf("…")),
            KeyModel("⏎", KeyAction.Enter, weight = 1.5f)
        )
    }
}