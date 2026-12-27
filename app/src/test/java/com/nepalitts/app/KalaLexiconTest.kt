package com.nepalitts.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.assertThrows
import org.junit.Test

class KalaLexiconTest {
    @Test fun parsesNormalizedWordsAndPreservesWholePhoneSymbols() {
        val fixture = "text\tnormalized\tphones\tipa\tstyle\tsource\tstatus\n" +
            "नमस्कार\tनमस्कार\tn ax . m ax s . k aa r\t\tspoken_nepali\tgoogle_ne_lr_2018\tcandidate\n" +
            "गलत\tगलत\t\t\tspoken_nepali\tgoogle_ne_lr_2018\trejected\n"
        val parsed = KalaLexicon.parse(fixture)
        assertEquals(listOf("n", "ax", ".", "m", "ax", "s", ".", "k", "aa", "r"), parsed["नमस्कार"])
        assertTrue("गलत" !in parsed)
    }

    @Test fun rejectsMissingRequiredColumns() {
        assertThrows(IllegalArgumentException::class.java) {
            KalaLexicon.parse("text\tphones\nशब्द\taa")
        }
    }
}
