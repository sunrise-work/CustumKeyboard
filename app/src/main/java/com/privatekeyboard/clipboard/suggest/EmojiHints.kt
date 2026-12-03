package com.privatekeyboard.suggest

/**
 * Локальная карта «слово → эмодзи» для подсказок. Сети не использует.
 * Ключи в нижнем регистре. Слова в группе разделены пробелами.
 */
object EmojiHints {

    private val GROUPS: List<Pair<String, String>> = listOf(
        "привет прив хай хэй здарова здравствуй ку hi hello hey" to "👋",
        "пока бай bye увидимся" to "👋",
        "спасибо спасибки спс благодарю thanks thx thank" to "🙏",
        "огонь топ круто кайф жарко горячо горячая секси fire lit hot" to "🔥",
        "ахах ахаха хпхпхпх лол ржу смех хаха хехе lol haha lmao" to "😂",
        "сердце люблю любовь сердечко сердце love heart" to "❤️",
        "ок окей хорошо супер ладно ok okay super good like нравится" to "👍",
        "деньги бабки бабло money cash" to "💸",
        "время часы time" to "⏰",
        "телефон phone" to "📱",
        "звони позвони звонок call" to "📞",
        "грустно грусть плачу печаль sad cry" to "😢",
        "злой суки злюсь бесит ярость angry mad" to "😠",
        "устал устала сонный сплю спать tired sleep" to "😴",
        "вкусно вкусняшка сладость сладкая tasty yummy" to "😋",
        "кофе кофеин кофейка coffee" to "☕",
        "чай чая tea" to "🍵",
        "пицца pizza" to "🍕",
        "пиво beer" to "🍺",
        "вино wine" to "🍷",
        "обед ужин завтрак food dinner lunch" to "🍽️",
        "дом home" to "🏠",
        "работа работать work job" to "💼",
        "учёба школа учеба study school" to "📚",
        "машина авто car" to "🚗",
        "самолет полет летим fly flight plane" to "✈️",
        "море sea ocean" to "🌊",
        "солнце солнечно sun sunny" to "☀️",
        "дождь дождик rain" to "🌧️",
        "снег снежок зима snow winter" to "❄️",
        "кот кошка кис cat" to "🐱",
        "собака пес dog" to "🐶",
        "ночь ночи night" to "🌙",
        "утро morning" to "🌅",
        "подарок подарки gift present" to "🎁",
        "праздник ура party yay" to "🎉",
        "др день рождения birthday" to "🎂",
        "думаю думать hmm think" to "🤔",
        "поцелуй целую чмок kiss" to "😘",
        "обнимаю обнимашки hug" to "🤗",
        "стыдно стыд blush" to "😳",
        "класс клево крутой cool nice" to "😎",
        "вау ого офигеть ахуеть ебать еба wow" to "😮",
        "холодно мороз cold" to "🥶",
        "книга книги book" to "📖",
        "музыка песня трек music song" to "🎵",
        "кино фильм movie film" to "🎬",
        "игра игры game games" to "🎮",
        "футбол football soccer" to "⚽",
        "вода water" to "💧",
        "дерево деревья tree" to "🌳",
        "цветы цветок flower" to "🌸",
        "внимание важно attention important" to "⚠️",
        "стоп stop" to "🛑",
        "новый new" to "🆕",
        "победа выиграл win" to "🏆",
        "плохо fail провал" to "👎",
        "поздравляю congrats congratulations" to "🥳",
        "тсс секрет shh secret ссссс" to "🤫",
        "извини извините sorry прости простите" to "😔",
        "сила сильный strong power" to "💪",
        "готово done ready" to "✅",
        "интернет internet wifi" to "🌐",
        "компьютер комп pc computer laptop" to "💻",
        "почта письмо email mail" to "📧",
        "фото фотка photo picture" to "📷",
        "видео video" to "🎥",
        "пароль password замок" to "🔒",
        "ключ key" to "🔑",
        "покупка купить buy shopping" to "🛒",
        "подождите wait ждать" to "⏳",
        "скоро soon" to "🔜",
        "опоздал late опаздываю" to "🏃",
        "сегодня today" to "📅",
        "мама мам mom mama" to "👩",
        "папа dad" to "👨",
        "друг друзья friend friends" to "🤝",
        "бро bro" to "🤙",
        "ой ойой oops" to "😅",
        "шутка шучу joke" to "😜",
        "милый мило cute" to "🥰",
        "смотри посмотри смотрю look watch" to "👀"
    )

    private val MAP: Map<String, String> = buildMap {
        for ((words, emoji) in GROUPS) {
            for (word in words.split(' ')) put(word, emoji)
        }
    }

    /** Эмодзи для слова или null, если слова нет в карте. */
    fun forWord(word: String): String? {
        val w = word.lowercase()
        if (w.length < 2) return null
        return MAP[w]
    }
}
