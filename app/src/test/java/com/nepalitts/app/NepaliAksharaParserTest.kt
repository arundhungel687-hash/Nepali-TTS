package com.nepalitts.app

import org.junit.Assert.assertEquals
import org.junit.Test

class NepaliAksharaParserTest {
    // Raw base-map outputs from the pinned Ampixa akshara stage.
    // These are intentionally NOT final G2P outputs: schwa deletion,
    // syllable boundaries, lexicon and profile rules run later.
    @Test fun matchesPinnedBaseMapGoldenCases() {
        assertEquals(listOf("ts", "aa", "r", "ax"),
            NepaliAksharaParser.parseBasePhones("चार"))
        assertEquals(listOf("tsh", "ax"),
            NepaliAksharaParser.parseBasePhones("छ"))
        assertEquals(listOf("aa", "dz", "ax"),
            NepaliAksharaParser.parseBasePhones("आज"))
        assertEquals(listOf("m", "aa", "n", "tsh", "e"),
            NepaliAksharaParser.parseBasePhones("मान्छे"))
        assertEquals(listOf("s", "ax", "n", "ts", "aa", "r", "ax"),
            NepaliAksharaParser.parseBasePhones("सञ्चार"))
    }

    @Test fun parsesIndependentVowels() {
        assertEquals(listOf("aa", "i", "u", "r", "i"), NepaliAksharaParser.parseBasePhones("आइउऋ"))
    }

    @Test fun parsesConsonantWithInherentVowelAndMatra() {
        assertEquals(listOf("k", "ax", "kh", "aa", "g", "i"), NepaliAksharaParser.parseBasePhones("कखागि"))
    }

    @Test fun parsesConjunctAndFinalVirama() {
        assertEquals(listOf("s", "t", "r", "ax", "k"), NepaliAksharaParser.parseBasePhones("स्त्रक्"))
    }

    @Test fun appliesNuktaTransform() {
        assertEquals(listOf("f", "ax", "z", "ax"), NepaliAksharaParser.parseBasePhones("फ़ज़"))
    }

    @Test fun precomposedAndDecomposedNuktaFormsMatch() {
        val decomposed = NepaliAksharaParser.parseBasePhones("फ़ज़")
        val precomposed = NepaliAksharaParser.parseBasePhones("\u095E\u095B")
        assertEquals(listOf("f", "ax", "z", "ax"), decomposed)
        assertEquals(decomposed, precomposed)
    }

    @Test fun nasalizesVowelsForChandrabinduAndAnusvara() {
        assertEquals(listOf("aan", "in"), NepaliAksharaParser.parseBasePhones("आँइं"))
    }

    @Test fun appendsVisargaAsH() {
        assertEquals(listOf("ax", "h"), NepaliAksharaParser.parseBasePhones("अः"))
    }

    @Test fun ignoresWhitespaceAndPunctuationAtThisStage() {
        assertEquals(listOf("ch", "aa"), NepaliClearStandardProfile.rewritePhones(
            NepaliAksharaParser.parseBasePhones("चा।")
        ))
    }
}
