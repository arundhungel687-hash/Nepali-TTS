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
