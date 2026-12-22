package com.nepalitts.app

import org.junit.Assert.assertEquals
import org.junit.Test

class NepaliAksharaParserTest {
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
        val precomposed = NepaliAksharaParser.parseBasePhones("\\u095E\\u095B")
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
