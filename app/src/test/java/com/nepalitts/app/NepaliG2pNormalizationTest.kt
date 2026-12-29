package com.nepalitts.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NepaliG2pNormalizationTest {
    @Test
    fun decomposedDevanagariMatchesNfcLexiconEntry() {
        // U+0915 + U+093C is canonically equivalent to U+0958.
        val decomposed = "\u0915\u093c"
        val composed = "\u0958"
        val lexicon = mapOf(composed to listOf("k", "aa"))

        val expected = NepaliG2pFrontend.phonemizeWord(composed, lexicon)
        val actual = NepaliG2pFrontend.phonemizeWord(decomposed, lexicon)

        assertEquals(expected, actual)
        assertEquals(NepaliG2pFrontend.Source.LEXICON, actual.source)
        assertEquals(composed, actual.text)
    }

    @Test
    fun textNormalizationKeepsWordsAndPhonesConsistent() {
        val decomposed = "यो \u0915\u093c हो"
        val composed = "यो \u0958 हो"
        val lexicon = mapOf(
            "यो" to listOf("y", "o"),
            "\u0958" to listOf("k", "aa"),
            "हो" to listOf("h", "o")
        )

        val actual = NepaliG2pFrontend.phonemizeText(decomposed, lexicon)
        val expected = NepaliG2pFrontend.phonemizeText(composed, lexicon)

        assertEquals(expected, actual)
        assertEquals(listOf("यो", "\u0958", "हो"), actual.map { it.text })
        assertTrue(actual.all { it.phones.isNotEmpty() })
    }
}
