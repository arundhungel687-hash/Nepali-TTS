package com.nepalitts.app

import org.junit.Assert.assertEquals
import org.junit.Test

class NepaliG2pFrontendTest {
    @Test fun exactLexiconEntryHasPriorityAndResolvesLexiconAnusvara() {
        val result = NepaliG2pFrontend.phonemizeWord(
            "अंग",
            mapOf("अंग" to listOf("axn", ".", "g", "ax"))
        )

        assertEquals(NepaliG2pFrontend.Source.LEXICON, result.source)
        assertEquals(listOf("ax", "ng", ".", "g", "ax"), result.phones)
    }

    @Test fun lexiconBackedSuffixUsesLongestMatchAndOneBoundary() {
        val result = NepaliG2pFrontend.phonemizeWord(
            "घरमा",
            mapOf("घर" to listOf("gh", "ax", "r", "."))
        )

        assertEquals(NepaliG2pFrontend.Source.SUFFIX_STRIP, result.source)
        assertEquals(listOf("gh", "ax", "r", ".", "m", "aa"), result.phones)
    }

    @Test fun exactWholeWordEntryWinsOverSuffixAnalysis() {
        val result = NepaliG2pFrontend.phonemizeWord(
            "घरमा",
            mapOf(
                "घर" to listOf("gh", "ax", "r"),
                "घरमा" to listOf("gh", "ax", "r", "m", "aa")
            )
        )

        assertEquals(NepaliG2pFrontend.Source.LEXICON, result.source)
        assertEquals(listOf("gh", "ax", "r", "m", "aa"), result.phones)
    }

    @Test fun ruleFallbackRunsPostRulesAndClearStandardPhoneProfile() {
        val result = NepaliG2pFrontend.phonemizeWord("चार", emptyMap())

        assertEquals(NepaliG2pFrontend.Source.RULE_G2P, result.source)
        // Final inherent schwa is removed, then ts is rewritten to ch.
        assertEquals(listOf("ch", "aa", "r"), result.phones)
    }

    @Test fun textPipelineNormalizesNumbersAndIgnoresPunctuation() {
        val results = NepaliG2pFrontend.phonemizeText(
            "म २१।",
            mapOf(
                "म" to listOf("m", "ax"),
                "एक्काइस" to listOf("e", "k", "k", "aa", "i", "s")
            )
        )

        assertEquals(listOf("म", "एक्काइस"), results.map { it.text })
        assertEquals(
            listOf(NepaliG2pFrontend.Source.LEXICON, NepaliG2pFrontend.Source.LEXICON),
            results.map { it.source }
        )
    }

    @Test fun canDisableNumberNormalizationForRawFrontendFixtures() {
        val results = NepaliG2pFrontend.phonemizeText(
            "घर २१",
            mapOf("घर" to listOf("gh", "ax", "r")),
            normalizeNumbers = false
        )

        assertEquals(listOf("घर"), results.map { it.text })
    }

    @Test fun rulePathResolvesAnusvaraBeforeHomorganicVelar() {
        val units = NepaliAksharaParser.parseAksharas("अंक")
        NepaliAksharaParser.applyAnusvaraContext(units)
        NepaliAksharaParser.applySchwaDeletion("अंक", units)

        assertEquals(listOf("ax", "ng", "k"), units.flatMap { it.phones })
    }

    @Test fun chandrabinduRemainsVowelNasalization() {
        val units = NepaliAksharaParser.parseAksharas("अँग")
        NepaliAksharaParser.applyAnusvaraContext(units)
        NepaliAksharaParser.applySchwaDeletion("अँग", units)

        assertEquals(listOf("axn", "g"), units.flatMap { it.phones })
    }

    @Test fun identicalViramaLinkedConsonantsReceiveGeminationMark() {
        val units = NepaliAksharaParser.parseAksharas("क्क")
        NepaliAksharaParser.applyGemination(units)
        NepaliAksharaParser.applySchwaDeletion("क्क", units)

        assertEquals(listOf("k:", "ax"), units.flatMap { it.phones })
    }

    @Test fun independentVowelSequenceUsesPinnedDiphthongRule() {
        val units = NepaliAksharaParser.parseAksharas("अइ")
        val contracted = NepaliAksharaParser.applyDiphthongContraction(units)

        assertEquals(listOf("axj"), contracted.flatMap { it.phones })
    }

    @Test fun wordFinalViramaSuppressesInherentSchwa() {
        val units = NepaliAksharaParser.parseAksharas("क्")

        assertEquals(listOf("k"), units.flatMap { it.phones })
        assertEquals(true, units.single().finalVirama)
    }

    @Test fun nuktaMarkedFaUsesItsDistinctPhone() {
        val units = NepaliAksharaParser.parseAksharas("फ़")
        NepaliAksharaParser.applySchwaDeletion("फ़", units)

        assertEquals(listOf("f"), units.flatMap { it.phones })
    }

    @Test fun longIMatraMapsToTheFrontendLongVowelPhone() {
        val units = NepaliAksharaParser.parseAksharas("की")

        assertEquals(listOf("k", "i"), units.flatMap { it.phones })
    }

    @Test fun parserSourceSpansCoverEveryConsumedCodeUnit() {
        val text = "किताब"
        val units = NepaliAksharaParser.parseAksharas(text)

        assertEquals(text, units.joinToString("") { it.text })
        assertEquals(0, units.first().start)
        assertEquals(text.length, units.last().endExclusive)
    }

    @Test fun pinnedUpstreamGoldenVectorsMatchClearStandardProfile() {
        // Base-profile phones copied from the pinned Ampixa golden vectors.
        val base = mapOf(
            "चार" to listOf("ts", "aa", "r"),
            "छ" to listOf("tsh", "ax"),
            "आज" to listOf("aa", ".", "dz", "ax"),
            "मान्छे" to listOf("m", "aa", "n", ".", "tsh", "e"),
            "सञ्चार" to listOf("s", "ax", "n", ".", "ts", "aa", "r"),
            "चीन" to listOf("ts", "i", "n")
        )
        val expected = mapOf(
            "चार" to listOf("ch", "aa", "r"),
            "छ" to listOf("chh", "ax"),
            "आज" to listOf("aa", ".", "j", "ax"),
            "मान्छे" to listOf("m", "aa", "n", ".", "chh", "e"),
            "सञ्चार" to listOf("s", "ax", "n", ".", "ch", "aa", "r"),
            "चीन" to listOf("ch", "i", "n")
        )

        for ((word, basePhones) in base) {
            assertEquals(
                "Base profile changed for $word",
                basePhones,
                NepaliClearStandardProfile.rewritePhones(basePhones).map { phone ->
                    // Reverse only the clear-standard affricate aliases.
                    mapOf("ch" to "ts", "chh" to "tsh", "j" to "dz", "jh" to "dzh")[phone] ?: phone
                }
            )
            val result = NepaliG2pFrontend.phonemizeWord(word, base)
            assertEquals("Source for $word", NepaliG2pFrontend.Source.LEXICON, result.source)
            assertEquals("Clear-standard phones for $word", expected[word], result.phones)
        }
    }

    @Test fun pinnedGoldenVectorTextPipelinePreservesWordOrder() {
        val lexicon = mapOf(
            "चार" to listOf("ts", "aa", "r"),
            "छ" to listOf("tsh", "ax"),
            "आज" to listOf("aa", ".", "dz", "ax")
        )
        val results = NepaliG2pFrontend.phonemizeText("चार छ आज", lexicon)

        assertEquals(listOf("चार", "छ", "आज"), results.map { it.text })
        assertEquals(
            listOf(
                listOf("ch", "aa", "r"),
                listOf("chh", "ax"),
                listOf("aa", ".", "j", "ax")
            ),
            results.map { it.phones }
        )
    }

}
