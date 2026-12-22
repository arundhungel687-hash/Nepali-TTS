package com.nepalitts.app

/**
 * Rule-based Devanagari-to-phone fallback for the pinned Ampixa frontend.
 *
 * This is only the akshara/base-map stage. It intentionally does not claim
 * lexicon lookup, suffix stripping, diphthong contraction, contextual
 * anusvara, gemination, compound schwa, or final schwa decisions.
 */
internal object NepaliAksharaParser {
    private const val CHANDRABINDU = "ँ"
    private const val ANUSVARA = "ं"
    private const val VISARGA = "ः"
    private const val NUKTA = "़"
    private const val VIRAMA = "्"

    private val vowels = mapOf(
        "अ" to "ax", "आ" to "aa", "इ" to "i", "ई" to "i",
        "उ" to "u", "ऊ" to "u", "ऋ" to "r i", "ऌ" to "l i",
        "ए" to "e", "ऐ" to "axj", "ओ" to "o", "औ" to "axw"
    )
    private val matras = mapOf(
        "ा" to "aa", "ि" to "i", "ी" to "i", "ु" to "u", "ू" to "u",
        "ृ" to "r i", "े" to "e", "ै" to "axj", "ो" to "o", "ौ" to "axw"
    )
    private val consonants = mapOf(
        "क" to "k", "ख" to "kh", "ग" to "g", "घ" to "gh", "ङ" to "ng",
        "च" to "ts", "छ" to "tsh", "ज" to "dz", "झ" to "dzh", "ञ" to "n",
        "ट" to "tx", "ठ" to "txh", "ड" to "dx", "ढ" to "dxh", "ण" to "n",
        "त" to "t", "थ" to "th", "द" to "d", "ध" to "dh", "न" to "n",
        "प" to "p", "फ" to "ph", "ब" to "b", "भ" to "bh", "म" to "m",
        "य" to "y", "र" to "r", "ल" to "l", "ळ" to "l", "व" to "w",
        "श" to "s", "ष" to "s", "स" to "s", "ह" to "h",
        "क़" to "k", "ख़" to "kh", "ग़" to "g", "ज़" to "z",
        "ड़" to "dx", "ढ़" to "dxh", "फ़" to "f", "य़" to "y",
        // Unicode has both decomposed consonant+nukta and precomposed nukta letters.
        "क़" to "k", "ख़" to "kh", "ग़" to "g", "ज़" to "z",
        "ड़" to "dx", "ढ़" to "dxh", "फ़" to "f", "य़" to "y"
    )
    private val nuktaTransforms = mapOf(
        "ph" to "f", "dz" to "z", "tx" to "dx", "dx" to "dx",
        "dxh" to "dxh", "k" to "k", "kh" to "kh", "g" to "g"
    )
    private val nasalize = mapOf(
        "ax" to "axn", "aa" to "aan", "i" to "in", "u" to "un",
        "e" to "en", "o" to "o", "axj" to "axjn", "axw" to "axwn",
        "aaj" to "aajn", "aaw" to "aawn", "oj" to "ojn", "ow" to "own"
    )
    private fun isModifier(ch: String) =
        ch == CHANDRABINDU || ch == ANUSVARA || ch == VISARGA

    fun parseBasePhones(text: String): List<String> {
        val out = mutableListOf<String>()
        var i = 0
        while (i < text.length) {
            val ch = text.substring(i, i + 1)
            val independent = vowels[ch]
            if (independent != null) {
                val phones = independent.split(" ").toMutableList()
                i++
                val modifiers = mutableListOf<String>()
                while (i < text.length && isModifier(text.substring(i, i + 1))) {
                    modifiers += text.substring(i, i + 1)
                    i++
                }
                if (modifiers.any { it == CHANDRABINDU || it == ANUSVARA } && phones.isNotEmpty()) {
                    val last = phones.last()
                    phones[phones.lastIndex] = nasalize[last] ?: last
                }
                if (VISARGA in modifiers) phones += "h"
                out += phones
                continue
            }

            if (consonants.containsKey(ch)) {
                val cluster = mutableListOf<Pair<String, Boolean>>()
                var finalVirama = false
                while (i < text.length) {
                    val current = text.substring(i, i + 1)
                    if (!consonants.containsKey(current)) break
                    i++
                    val hasNukta = i < text.length && text.substring(i, i + 1) == NUKTA
                    if (hasNukta) i++
                    cluster += current to hasNukta
                    if (i < text.length && text.substring(i, i + 1) == VIRAMA) {
                        if (i + 1 < text.length && consonants.containsKey(text.substring(i + 1, i + 2))) {
                            i++
                            continue
                        }
                        i++
                        finalVirama = true
                        break
                    }
                    break
                }

                val phones = cluster.map { (letter, hasNukta) ->
                    val base = consonants[letter] ?: "?"
                    if (hasNukta) nuktaTransforms[base] ?: base else base
                }.toMutableList()

                if (!finalVirama) {
                    val matra = if (i < text.length) matras[text.substring(i, i + 1)] else null
                    if (matra != null) {
                        phones += matra.split(" ")
                        i++
                    } else {
                        // Inherent vowel also applies to the final consonant
                        // when it ends the input string.
                        phones += "ax"
                    }
                }

                val modifiers = mutableListOf<String>()
                while (i < text.length && isModifier(text.substring(i, i + 1))) {
                    modifiers += text.substring(i, i + 1)
                    i++
                }
                if (modifiers.any { it == CHANDRABINDU || it == ANUSVARA } && phones.isNotEmpty()) {
                    val last = phones.last()
                    phones[phones.lastIndex] = nasalize[last] ?: last
                }
                if (VISARGA in modifiers) phones += "h"
                out += phones
                continue
            }
            // Whitespace, punctuation, digits, and unknown symbols are not
            // converted here; the text tokenizer/normalizer owns those.
            i++
        }
        return out
    }
}
