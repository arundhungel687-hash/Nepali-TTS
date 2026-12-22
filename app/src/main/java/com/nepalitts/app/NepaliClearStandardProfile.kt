package com.nepalitts.app

/**
 * Applies the pinned Ampixa clear-standard Nepali phone-label profile.
 *
 * This is deliberately a post-phonemization adapter, not a Devanagari G2P
 * implementation. The upstream frontend performs lexicon lookup, suffix
 * handling, akshara parsing, anusvara, gemination and schwa rules first.
 */
internal object NepaliClearStandardProfile {
    private val rewrites = mapOf(
        "ts" to "ch",
        "tsh" to "chh",
        "dz" to "j",
        "dzh" to "jh",
        "ts:" to "ch:",
        "tsh:" to "chh:",
        "dz:" to "j:",
        "dzh:" to "jh:"
    )

    fun rewritePhone(phone: String): String = rewrites[phone] ?: phone

    fun rewritePhones(phones: List<String>): List<String> =
        phones.map(::rewritePhone)

    fun rewritePhoneString(phoneString: String): String =
        phoneString.trim().split(Regex("\\s+"))
            .filter(String::isNotEmpty)
            .joinToString(" ") { rewritePhone(it) }
}
