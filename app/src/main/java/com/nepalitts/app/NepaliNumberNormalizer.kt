package com.nepalitts.app

/**
 * Deterministic integer normalizer for the Matcha Nepali frontend POC.
 * Mirrors the pinned Ampixa frontend's integer-cardinal policy.
 * Decimal, fraction, ordinal, date and currency normalization are not supported.
 */
internal object NepaliNumberNormalizer {
    private val cardinal0To99 = listOf(
        "शून्य", "एक", "दुई", "तीन", "चार", "पाँच", "छ", "सात", "आठ", "नौ",
        "दश", "एघार", "बाह्र", "तेह्र", "चौध", "पन्ध्र", "सोह्र", "सत्र", "अठार", "उन्नाइस",
        "बीस", "एक्काइस", "बाइस", "तेईस", "चौबिस", "पच्चिस", "छब्बिस", "सत्ताइस", "अठ्ठाईस", "उनन्तिस",
        "तीस", "एकत्तिस", "बत्तिस", "तेत्तिस", "चौँतिस", "पैँतिस", "छत्तिस", "सैँतीस", "अठतीस", "उनन्चालीस",
        "चालीस", "एकचालीस", "बयालीस", "त्रियालीस", "चवालीस", "पैँतालीस", "छयालीस", "सच्चालीस", "अठचालीस", "उनन्चास",
        "पचास", "एकाउन्न", "बाउन्न", "त्रिपन्न", "चउन्न", "पचपन्न", "छपन्न", "सन्ताउन्न", "अन्ठाउन्न", "उनन्साठी",
        "साठी", "एकसट्ठी", "बयसट्ठी", "त्रिसट्ठी", "चौंसट्ठी", "पैंसट्ठी", "छयसट्ठी", "सतसट्ठी", "अठसट्ठी", "उनन्सत्तरी",
        "सत्तरी", "एकहत्तर", "बहत्तर", "त्रिहत्तर", "चौहत्तर", "पचहत्तर", "छयहत्तर", "सतहत्तर", "अठहत्तर", "उनासी",
        "असी", "एकासी", "बयासी", "त्रियासी", "चौरासी", "पचासी", "छयासी", "सतासी", "अठासी", "उनान्नब्बे",
        "नब्बे", "एकान्नब्बे", "बयानब्बे", "त्रियान्नब्बे", "चौरान्नब्बे", "पन्चानब्बे", "छयान्नब्बे", "सन्तान्नब्बे", "अन्ठान्नब्बे", "उनान्सय"
    )
    private val devanagariDigits = "०१२३४५६७८९"

    fun cardinal(value: Long): List<String> {
        require(value >= 0) { "Negative numbers are not supported" }
        require(value <= 999_999_999_999L) { "Number is outside supported range" }
        if (value < 100) return listOf(cardinal0To99[value.toInt()])
        // Nepali/Indian place-value system. Keep every scale explicit so
        // 1,00,00,00,000 is spoken as "एक अर्ब", not "एक सय करोड".
        val scales = listOf(
            100_000_000_000L to "खरब",
            1_000_000_000L to "अर्ब",
            10_000_000L to "करोड",
            100_000L to "लाख",
            1_000L to "हजार",
            100L to "सय"
        )
        val (unit, label) = scales.first { value >= it.first }
        val head = value / unit
        val remainder = value % unit
        return cardinal(head) + listOf(label) +
            if (remainder == 0L) emptyList() else cardinal(remainder)
    }

    fun normalize(text: String): String {
        val out = StringBuilder()
        var i = 0
        while (i < text.length) {
            if (!isDigit(text[i])) {
                out.append(text[i++])
                continue
            }
            var value = 0L
            while (i < text.length) {
                if (isDigit(text[i])) {
                    val digit = digitValue(text[i])
                    require(value <= (Long.MAX_VALUE - digit) / 10) { "Number is too large" }
                    value = value * 10 + digit
                    i++
                } else if (text[i] == ',' && i + 1 < text.length && isDigit(text[i + 1])) {
                    // Treat commas inside a digit run as grouping marks (27,200 / २७,२००),
                    // while preserving ordinary sentence commas between words.
                    i++
                } else {
                    break
                }
            }
            out.append(cardinal(value).joinToString(" "))
        }
        return out.toString()
    }

    private fun isDigit(ch: Char): Boolean = ch in '0'..'9' || ch in devanagariDigits
    private fun digitValue(ch: Char): Int =
        if (ch in '0'..'9') ch - '0' else devanagariDigits.indexOf(ch)
}
