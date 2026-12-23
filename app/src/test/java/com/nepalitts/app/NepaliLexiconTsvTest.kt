package com.nepalitts.app

import java.io.ByteArrayInputStream
import java.io.StringReader
import java.nio.charset.StandardCharsets
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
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
        assertEquals(
            emptyMap<String, List<String>>(),
            NepaliLexiconTsv.parse(ByteArrayInputStream(byteArrayOf()))
        )
    }

    @Test fun readerParserHandlesBomAndCrLfWithoutLoadingWholeString() {
        val reader = StringReader("\uFEFFtext\tphones\r\nनेपाल\tn e p aa l\r\n")
        assertEquals(
            mapOf("नेपाल" to listOf("n", "e", "p", "aa", "l")),
            NepaliLexiconTsv.parse(reader)
        )
    }

    @Test fun inputStreamParserDecodesUtf8NepaliTextAndPhones() {
        val tsv = "\uFEFFtext\tphones\r\n" +
            "नेपाल\tn e p aa l\r\n" +
            "काठमाडौं\tk aa th m aa n d uw\r\n"
        val input = ByteArrayInputStream(tsv.toByteArray(StandardCharsets.UTF_8))

        assertEquals(
            linkedMapOf(
                "नेपाल" to listOf("n", "e", "p", "aa", "l"),
                "काठमाडौं" to listOf("k", "aa", "th", "m", "aa", "n", "d", "uw")
            ),
            NepaliLexiconTsv.parse(input)
        )
    }

    @Test fun parsesLexiconSizedInputAndRetainsEveryUniqueEntry() {
        val rowCount = 48_585
        val source = StringBuilder("text\\tphones\\n")
        repeat(rowCount) { index ->
            source.append("शब्द").append(index).append("\\ts ax b d\\n")
        }

        val parsed = NepaliLexiconTsv.parse(
            ByteArrayInputStream(source.toString().toByteArray(StandardCharsets.UTF_8))
        )
        assertEquals(rowCount, parsed.size)
        assertEquals(listOf("s", "ax", "b", "d"), parsed["शब्द48584"])
        assertTrue(parsed.containsKey("शब्द0"))
    }
}
