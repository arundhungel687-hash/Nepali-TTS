package com.nepalitts.app

import org.junit.Assert.assertEquals
import org.junit.Test

class NepaliLexiconTsvTest {
    @Test fun readsTextAndPhonesColumnsAndKeepsFirstVariant() {
        val tsv = """
            text	normalized	phones	ipa	style
            घर	घर	gh ax r		spoken_nepali
            अंग	अंग	axn . g ax		spoken_nepali
            घर	घर	gh ax . r		spoken_nepali
        """.trimIndent()

        assertEquals(
            linkedMapOf(
                "घर" to listOf("gh", "ax", "r"),
                "अंग" to listOf("axn", ".", "g", "ax")
            ),
            NepaliLexiconTsv.parse(tsv)
        )
    }

    @Test fun acceptsReorderedColumnsAndSkipsMalformedRows() {
        val tsv = """
            phones	status	text
            k ax	candidate	क
            malformed
            	ignored	
        """.trimIndent()

        assertEquals(mapOf("क" to listOf("k", "ax")), NepaliLexiconTsv.parse(tsv))
    }

    @Test fun rejectsMissingRequiredColumns() {
        try {
            NepaliLexiconTsv.parse("word\tpronunciation\nघर\tgh ax")
            throw AssertionError("Expected invalid header to be rejected")
        } catch (_: IllegalArgumentException) {
            // expected
        }
    }

    @Test fun emptyInputProducesEmptyLexicon() {
        assertEquals(emptyMap<String, List<String>>(), NepaliLexiconTsv.parse(""))
    }
}
