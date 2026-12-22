package com.nepalitts.app

/**
 * Exact symbol-ID vocabulary and blank insertion used by the upstream
 * sandipghimire/matcha-tts-nepali Nepali checkpoint.
 *
 * This is only the text-to-ID boundary. It does not phonemize Devanagari.
 * Input must already be a whitespace-separated Nepali phone stream produced
 * by the pinned real_nepali_v0.2 frontend.
 */
internal object MatchaNepaliTokenIds {
    private const val PAD = "_"
    private const val PUNCTUATION = ";:,.!?¡¿—…\"«»“” "
    private const val LETTERS = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz"
    private const val LETTERS_IPA =
        "ɑɐɒæɓʙβɔɕçɗɖðʤəɘɚɛɜɝɞɟʄɡɠɢʛɦɧħɥʜɨɪʝɭɬɫɮʟɱɯɰŋɳɲɴøɵɸθœɶʘɹɺɾɻʀʁɽʂʃʈʧʉʊʋⱱʌɣɤʍχʎʏʑʐʒʔʡʕʢǀǁǂǃˈˌːˑʼʴʰʱʲʷˠˤ˞↓↑→↗↘'̩'ᵻ"

    private val nepaliPhones = listOf(
        "i", "e", "ax", "aa", "o", "u",
        "in", "en", "axn", "aan", "un",
        "axj", "axw", "aaj", "aaw", "oj", "ew", "ow",
        "axjn", "axwn", "aajn", "aawn", "ojn", "own",
        "p", "ph", "b", "bh", "t", "th", "d", "dh",
        "tx", "txh", "dx", "dxh", "k", "kh", "g", "gh",
        "ts", "tsh", "dz", "dzh", "m", "n", "ng",
        "r", "s", "h", "l", "y", "w", "sh", "sx", "ny", "nx",
        "f", "z", "sil", "sp", "brk", "sent",
        "p:", "ph:", "b:", "bh:", "t:", "th:", "d:", "dh:",
        "tx:", "txh:", "dx:", "dxh:", "k:", "kh:", "g:", "gh:",
        "ts:", "tsh:", "dz:", "dzh:", "m:", "n:", "ng:", "r:",
        "s:", "h:", "l:", "y:", "w:", "sh:", "sx:", "ny:", "nx:",
        "f:", "z:", "ch", "chh", "j", "jh",
        "ch:", "chh:", "j:", "jh:", ".", "|"
    )

    private fun unicodeSymbols(value: String): List<String> {\n        val out = ArrayList<String>()\n        var i = 0\n        while (i < value.length) {\n            val first = value[i]\n            if (Character.isHighSurrogate(first) && i + 1 < value.length && Character.isLowSurrogate(value[i + 1])) {\n                out += value.substring(i, i + 2)\n                i += 2\n            } else {\n                out += first.toString()\n                i += 1\n            }\n        }\n        return out\n    }\n\n    val symbols: List<String> by lazy {
        val result = ArrayList<String>()
        result += PAD
        result += unicodeSymbols(PUNCTUATION)
        result += unicodeSymbols(LETTERS)
        result += unicodeSymbols(LETTERS_IPA)
        nepaliPhones.forEach { if (it !in result) result += it }
        require(result.distinct().size == result.size) { "Duplicate Matcha symbol in vocabulary" }
        result
    }

    val padId: Int get() = 0
    val spaceId: Int get() = symbols.indexOf(" ")

    /** Maps phone tokens and inserts the model's blank ID 0 between phones. */
    fun encodePhoneTokens(phoneTokens: List<String>): LongArray {
        require(phoneTokens.isNotEmpty()) { "Phone token list must not be empty" }
        val ids = phoneTokens.map { token ->
            require(token.isNotBlank() && !token.any(Char::isWhitespace)) {
                "Each input item must be one phone token: '$token'"
            }
            symbols.indexOf(token).also { id ->
                require(id >= 0) { "Unknown Matcha phone token: '$token'" }
            }
        }
        val result = LongArray(ids.size * 2 - 1)
        ids.forEachIndexed { index, id ->
            result[index * 2] = id.toLong()
            if (index < ids.lastIndex) result[index * 2 + 1] = padId.toLong()
        }
        return result
    }

    /** Convenience adapter for the frontend's space-separated phone string. */
    fun encodePhoneString(phoneString: String): LongArray =
        encodePhoneTokens(phoneString.trim().split(Regex("\\s+")))
}
