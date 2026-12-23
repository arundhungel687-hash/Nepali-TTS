package com.nepalitts.app

import java.io.StringReader
import org.junit.Assert.assertEquals
import org.junit.Test

class NepaliLexiconTsvTest {
    @Test fun readsTextAndPhonesColumnsAndKeepsFirstVariant() {
        val tsv = listOf(
            "text\tnormalized\tphones\tipa\tstyle",
            "घर\tघर\tgh ax r\t\tspoken_nepali",
            "अंग\tअंग\taxn . g ax\t\tspoken_nepali",
            "घर\tघर\tgh ax . r\t\tspoken_nepali"
        ).joinToString("\n")

        assertEquals(
            linkedMapOf(
                "घर" to listOf("gh", "ax", "r"),
                "अंग" to listOf("axn", ".", "g", "ax")
            ),
            NepaliLexiconTsv.parse(tsv)
        )
    }

    @Test fun acceptsReorderedColumnsAndSkipsMalformedRows() {
        val tsv = listOf(
            "phones\tstatus\ttext",
            "k ax\tcandidate\tक",
            "malformed",
            "\tignored\t"
        ).joinToString("\n")

        assertEquals(mapOf("क" to listOf("k", "ax")), NepaliLexiconTsv.parse(tsv))
    }

    @Test fun rejectsMissingRequiredColumns() {
        try {
            NepaliLexiconTsv.parse("word\\tpronunciation\\nघर\\tgh ax")
            throw AssertionError("Expected invalid header to be rejected")
        } catch (_: IllegalArgumentException) {
            // expected
        }
    }

    @Test fun emptyInputProducesEmptyLexicon() {
        assertEquals(emptyMap<String, List<String>>(), NepaliLexiconTsv.parse(""))
        assertEquals(emptyMap<String, List<String>>(), NepaliLexiconTsv.parse(StringReader("")))
    }

    @Test fun readerParserHandlesBomAndCrLfWithoutLoadingWholeString() {
        val reader = StringReader("\uFEFFtext\tphones\r\nनेपाल\tn e p aa l\r\n")
        assertEquals(
            mapOf("नेपाल" to listOf("n", "e", "p", "aa", "l")),
            NepaliLexiconTsv.parse(reader)
        )
    }
}
