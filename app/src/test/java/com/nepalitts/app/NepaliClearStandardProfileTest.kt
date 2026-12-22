package com.nepalitts.app

import org.junit.Assert.assertEquals
import org.junit.Test

class NepaliClearStandardProfileTest {
    @Test
    fun rewritesFourAffricateLabels() {
        assertEquals(
            listOf("ch", "chh", "j", "jh"),
            NepaliClearStandardProfile.rewritePhones(listOf("ts", "tsh", "dz", "dzh"))
        )
    }

    @Test
    fun rewritesGeminatedAffricates() {
        assertEquals(
            listOf("ch:", "chh:", "j:", "jh:"),
            NepaliClearStandardProfile.rewritePhones(listOf("ts:", "tsh:", "dz:", "dzh:"))
        )
    }

    @Test
    fun leavesOtherPhonesAndSyllableBoundariesUnchanged() {
        val input = listOf("m", "aa", "n", ".", "t", "r", "a", "|")
        assertEquals(input, NepaliClearStandardProfile.rewritePhones(input))
    }

    @Test
    fun matchesPinnedGoldenPhoneExamples() {
        assertEquals(
            "ch aa r",
            NepaliClearStandardProfile.rewritePhoneString("ts aa r")
        )
        assertEquals(
            "aa . j ax",
            NepaliClearStandardProfile.rewritePhoneString("aa . dz ax")
        )
        assertEquals(
            "m aa n . chh e",
            NepaliClearStandardProfile.rewritePhoneString("m aa n . tsh e")
        )
        assertEquals(
            "s ax n . ch aa r",
            NepaliClearStandardProfile.rewritePhoneString("s ax n . ts aa r")
        )
    }

    @Test
    fun phoneStringWhitespaceIsNormalized() {
        assertEquals(
            "ch aa r",
            NepaliClearStandardProfile.rewritePhoneString("  ts   aa  r ")
        )
    }
}
