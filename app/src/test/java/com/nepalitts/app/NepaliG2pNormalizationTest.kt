package com.nepalitts.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NepaliG2pNormalizationTest {
    @Test
    fun canonicallyEquivalentDevanagariMatchesNfcLexiconEntry() {
        // U+0958 is canonically decomposed by NFC to U+0915 + U+093C.
        val nfcForm = "\u0915\u093c"
        val precomposedForm = "\u0958"
        val lexicon = mapOf(nfcForm to listOf("k", "aa"))

        val expected = NepaliG2pFrontend.phonemizeWord(nfcForm, lexicon)
        val actual = NepaliG2pFrontend.phonemizeWord(precomposedForm, lexicon)

        assertEquals(expected, actual)
        assertEquals(NepaliG2pFrontend.Source.LEXICON, actual.source)
        assertEquals(nfcForm, actual.text)
    }

    @Test
    fun ruleFallbackReturnsNormalizedWordSpelling() {
        val result = NepaliG2pFrontend.phonemizeWord("\\u0958", emptyMap())
        assertEquals("\\u0915\\u093c", result.text)
        assertEquals(NepaliG2pFrontend.Source.RULE_G2P, result.source)
        assertTrue(result.phones.isNotEmpty())
    }
    @Test
    fun textNormalizationKeepsWordsAndPhonesConsistent() {
        val precomposed = "यो \u0958 हो"
        val nfcForm = "यो \u0915\u093c हो"
        val lexicon = mapOf(
            "यो" to listOf("y", "o"),
            "\u0915\u093c" to listOf("k", "aa"),
            "हो" to listOf("h", "o")
        )

        val actual = NepaliG2pFrontend.phonemizeText(precomposed, lexicon)
        val expected = NepaliG2pFrontend.phonemizeText(nfcForm, lexicon)

        assertEquals(expected, actual)
        assertEquals(listOf("यो", "\u0915\u093c", "हो"), actual.map { it.text })
        assertTrue(actual.all { it.phones.isNotEmpty() })
    }
}
