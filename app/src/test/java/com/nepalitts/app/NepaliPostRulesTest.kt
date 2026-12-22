package com.nepalitts.app

import org.junit.Assert.assertEquals
import org.junit.Test

class NepaliPostRulesTest {
    @Test fun collapsesIdenticalViramaJoinedConsonants() {
        val base = NepaliAksharaParser.parseBasePhones("क्क")
        assertEquals(listOf("k", "k", "ax"), base)
        assertEquals(listOf("k:", "ax"), NepaliPostRules.applyGemination("क्क", base))
    }

    @Test fun leavesNonGeminateWordsUnchanged() {
        val base = NepaliAksharaParser.parseBasePhones("नेपाल")
        assertEquals(base, NepaliPostRules.applyGemination("नेपाल", base))
    }

    @Test fun doesNotCollapseRepeatedPhonesOutsideGeminateCluster() {
        val text = "क्कआ"
        val base = NepaliAksharaParser.parseBasePhones(text)
        assertEquals(listOf("k:", "ax", "aa"),
            NepaliPostRules.applyGemination(text, base))
    }

    @Test fun collapsesMultipleGeminateClustersIndependently() {
        val text = "क्कत्त"
        val base = NepaliAksharaParser.parseBasePhones(text)
        assertEquals(listOf("k:", "ax", "t:", "ax"),
            NepaliPostRules.applyGemination(text, base))
    }
}
