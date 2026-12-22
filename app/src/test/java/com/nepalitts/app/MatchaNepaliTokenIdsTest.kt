package com.nepalitts.app

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MatchaNepaliTokenIdsTest {
    @Test fun paddingIsModelBlankZero() {
        assertEquals(0, MatchaNepaliTokenIds.padId)
        assertEquals("_", MatchaNepaliTokenIds.symbols[0])
    }

    @Test fun vocabularyMatchesNepaliCheckpointSize() {
        assertEquals(264, MatchaNepaliTokenIds.symbols.size)
    }

    @Test fun vocabularyContainsClearProfilePhones() {
        listOf("ch", "chh", "j", "jh", "ch:", "chh:", "j:", "jh:", "|", ".")
            .forEach { assertTrue("missing $it", MatchaNepaliTokenIds.symbols.contains(it)) }
    }

    @Test fun keyTokenIdsMatchPinnedNepaliVocabularyOrder() {
        val symbols = MatchaNepaliTokenIds.symbols
        assertEquals(16, symbols.indexOf(" "))
        assertEquals(51, symbols.indexOf("i"))
        assertEquals(52, symbols.indexOf("j"))
        assertEquals(208, symbols.indexOf("ts"))
        assertEquals(209, symbols.indexOf("tsh"))
        assertEquals(210, symbols.indexOf("dz"))
        assertEquals(211, symbols.indexOf("dzh"))
        assertEquals(256, symbols.indexOf("ch"))
        assertEquals(257, symbols.indexOf("chh"))
        assertEquals(258, symbols.indexOf("jh"))
        assertEquals(259, symbols.indexOf("ch:"))
        assertEquals(260, symbols.indexOf("chh:"))
        assertEquals(261, symbols.indexOf("j:"))
        assertEquals(262, symbols.indexOf("jh:"))
        assertEquals(4, symbols.indexOf("."))
        assertEquals(263, symbols.indexOf("|"))
    }

    @Test fun encodeInsertsBlankBetweenEveryPhone() {
        val symbols = MatchaNepaliTokenIds.symbols
        val actual = MatchaNepaliTokenIds.encodePhoneTokens(listOf("ch", "aa", "r"))
        assertArrayEquals(
            longArrayOf(
                symbols.indexOf("ch").toLong(), 0L,
                symbols.indexOf("aa").toLong(), 0L,
                symbols.indexOf("r").toLong()
            ),
            actual
        )
    }

    @Test fun tokenStringIsSplitOnWhitespaceNotCharacters() {
        val actual = MatchaNepaliTokenIds.encodePhoneString("ch aa r")
        assertEquals(5, actual.size)
        assertEquals(0L, actual[1])
        assertEquals(0L, actual[3])
    }

    @Test(expected = IllegalArgumentException::class)
    fun unknownPhonesAreRejected() {
        MatchaNepaliTokenIds.encodePhoneString("not_a_phone")
    }
}
