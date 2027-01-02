package com.nepalitts.app

/**
 * Deterministic Nepali integer normalizer.
 * Phone numbers and explicitly labelled short verification codes are read digit by digit.
 * Unlabelled numbers continue to use Nepali cardinal words.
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
    private val labelledDigitSequence = Regex(
        "(?i)(फोन(?:\\s+नम्बर)?|मोबाइल(?:\\s+नम्बर)?|सम्पर्क(?:\\s+नम्बर)?|नम्बर|phone(?:\\s+number)?|mobile(?:\\s+number)?|contact(?:\\s+number)?|number|otp|ओटिपी|pin|पिन|कोड|code|verification(?:\\s+code)?)\\s*[:：#-]?\\s*((?:[0-9०-९][\\s-]?){3,14}[0-9०-९])"
    )

    fun cardinal(value: Long): List<String> {
        require(value >= 0) { "Negative numbers are not supported" }
        require(value <= 999_999_999_999L) { "Number is outside supported range" }
        if (value < 100) return listOf(cardinal0To99[value.toInt()])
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
        val digitReadouts = mutableMapOf<Int, Pair<Int, String>>()
        labelledDigitSequence.findAll(text).forEach { match ->
            val label = match.groupValues[1].lowercase()
            val raw = match.groupValues[2]
            val digits = raw.filter(::isDigit)
            val isPhoneLabel = label.contains("फोन") || label.contains("मोबाइल") ||
                label.contains("सम्पर्क") || label.contains("phone") ||
                label.contains("mobile") || label.contains("contact") ||
                label == "नम्बर" || label == "number"
            val isCodeLabel = label.contains("otp") || label.contains("ओटिपी") ||
                label.contains("pin") || label.contains("पिन") ||
                label.contains("कोड") || label.contains("code") ||
                label.contains("verification")
            val validLength = (isPhoneLabel && digits.length == 10) ||
                (isCodeLabel && digits.length in 4..8)
            if (validLength) {
                val words = digits.map { cardinal0To99[digitValue(it)] }.joinToString(" ")
                digitReadouts[match.groups[2]!!.range.first] =
                    match.groups[2]!!.range.last + 1 to words
            }
        }

        val out = StringBuilder()
        var i = 0
        while (i < text.length) {
            val readout = digitReadouts[i]
            if (readout != null) {
                out.append(readout.second)
                i = readout.first
                continue
            }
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
                    i++
                } else {
                    break
                }
            }
            out.append(cardinal(value).joinToString(" "))
            // Read decimal fractions digit by digit (३.१४ -> तीन दशमलव एक चार)
            // so the decimal point is not mistaken for a sentence-ending period.
            if (i < text.length && (text[i] == '.' || text[i] == '٫') &&
                i + 1 < text.length && isDigit(text[i + 1])
            ) {
                i++
                val fractionDigits = mutableListOf<String>()
                while (i < text.length && isDigit(text[i])) {
                    fractionDigits += cardinal0To99[digitValue(text[i])]
                    i++
                }
                out.append(" दशमलव ")
                out.append(fractionDigits.joinToString(" "))
            }
            if (i < text.length && (text[i] == '%' || text[i] == '٪')) {
                out.append(" प्रतिशत")
                i++
            }
        }
        return out.toString()
    }

    private fun isDigit(ch: Char): Boolean = ch in '0'..'9' || ch in devanagariDigits
    private fun digitValue(ch: Char): Int =
        if (ch in '0'..'9') ch - '0' else devanagariDigits.indexOf(ch)
}
