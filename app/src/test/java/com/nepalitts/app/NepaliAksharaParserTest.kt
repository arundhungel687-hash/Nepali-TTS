package com.nepalitts.app

import org.junit.Assert.assertEquals
import org.junit.Test

class NepaliAksharaParserTest {
    // Raw base-map outputs from the pinned Ampixa akshara stage.
    // These are intentionally NOT final G2P outputs: schwa deletion,
    // syllable boundaries, lexicon and profile rules run later.
    @Test fun matchesPinnedBaseMapGoldenCases() {
        assertEquals(listOf("ts", "aa", "r", "ax"),
            NepaliAksharaParser.parseBasePhones("चार"))
        assertEquals(listOf("tsh", "ax"),
            NepaliAksharaParser.parseBasePhones("छ"))
        assertEquals(listOf("aa", "dz", "ax"),
            NepaliAksharaParser.parseBasePhones("आज"))
        assertEquals(listOf("m", "aa", "n", "tsh", "e"),
            NepaliAksharaParser.parseBasePhones("मान्छे"))
        assertEquals(listOf("s", "ax", "n", "ts", "aa", "r", "ax"),
            NepaliAksharaParser.parseBasePhones("सञ्चार"))
    }

    @Test fun matchesPinnedAksharaConjunctAndViramaCases() {
        assertEquals(listOf("k", "ax"), NepaliAksharaParser.parseBasePhones("क"))
        assertEquals(listOf("k", "aa"), NepaliAksharaParser.parseBasePhones("का"))
        assertEquals(listOf("k"), NepaliAksharaParser.parseBasePhones("क्"))
        assertEquals(listOf("k", "r", "ax"), NepaliAksharaParser.parseBasePhones("क्र"))
        assertEquals(listOf("r", "k", "ax"), NepaliAksharaParser.parseBasePhones("र्क"))
        assertEquals(listOf("r", "aa", "m"), NepaliAksharaParser.parseBasePhones("राम्"))
        assertEquals(listOf("r", "aa", "m", "ax"), NepaliAksharaParser.parseBasePhones("राम"))
    }

    @Test fun mapsDiphthongsAndCollapsedLongVowels() {
        assertEquals(listOf("i", "axj", "axw"),
            NepaliAksharaParser.parseBasePhones("ईऐऔ"))
    }

    @Test fun matchesPinnedUpstreamAksharaFixtureCases() {
        val cases = listOf(
            "क" to listOf("k", "ax"),
            "का" to listOf("k", "aa"),
            "क्" to listOf("k"),
            "क्र" to listOf("k", "r", "ax"),
            "र्क" to listOf("r", "k", "ax"),
            "अँ" to listOf("axn"),
            "अं" to listOf("axn"),
            "आ" to listOf("aa"),
            "इ" to listOf("i"),
            "ई" to listOf("i"),
            "उ" to listOf("u"),
            "ऊ" to listOf("u"),
            "ऋ" to listOf("r", "i"),
            "ए" to listOf("e"),
            "ऐ" to listOf("axj"),
            "ओ" to listOf("o"),
            "औ" to listOf("axw"),
            "कि" to listOf("k", "i"),
            "की" to listOf("k", "i"),
            "कु" to listOf("k", "u"),
            "कू" to listOf("k", "u"),
            "के" to listOf("k", "e"),
            "कै" to listOf("k", "axj"),
            "को" to listOf("k", "o"),
            "कौ" to listOf("k", "axw"),
            "कं" to listOf("k", "axn"),
            "कँ" to listOf("k", "axn"),
            "कः" to listOf("k", "ax", "h"),
            "क्क" to listOf("k", "k", "ax"),
            "क्ष" to listOf("k", "s", "ax"),
            "ज्ञ" to listOf("dz", "n", "ax"),
            "श्रेष्ठ" to listOf("s", "r", "e", "s", "txh", "ax"),
            "हिमाल" to listOf("h", "i", "m", "aa", "l", "ax"),
            "नेपाल" to listOf("n", "e", "p", "aa", "l", "ax"),
            "नमस्ते" to listOf("n", "ax", "m", "ax", "s", "t", "e"),
            "क्क्र" to listOf("k", "k", "r", "ax"),
            "फ़ोन" to listOf("f", "o", "n", "ax"),
            "ज़िरो" to listOf("z", "i", "r", "o"),
            "ङ" to listOf("ng", "ax"),
            "ळ" to listOf("l", "ax")
        )
        cases.forEach { (word, expected) ->
            assertEquals("upstream akshara fixture: $word", expected,
                NepaliAksharaParser.parseBasePhones(word))
        }
    }

    @Test fun keepsSourceSpansAndModifiersForPostRules() {
        val units = NepaliAksharaParser.parseAksharas("अंक")
        assertEquals(2, units.size)
        assertEquals("अं", units[0].text)
        assertEquals(0, units[0].start)
        assertEquals(2, units[0].endExclusive)
        assertEquals(listOf("ं"), units[0].modifiers)
        assertEquals(listOf("k"), units[1].consonantPhones)
    }

    @Test fun resolvesAnusvaraToHomorganicNasalBeforeStops() {
        val velar = NepaliAksharaParser.applyAnusvaraContext(
            NepaliAksharaParser.parseAksharas("अंक"))
        assertEquals(listOf("ax", "ng"), velar[0].phones)

        val bilabial = NepaliAksharaParser.applyAnusvaraContext(
            NepaliAksharaParser.parseAksharas("अंप"))
        assertEquals(listOf("ax", "m"), bilabial[0].phones)

        val dental = NepaliAksharaParser.applyAnusvaraContext(
            NepaliAksharaParser.parseAksharas("अंत"))
        assertEquals(listOf("ax", "n"), dental[0].phones)
    }

    @Test fun leavesChandrabinduAsVowelNasalization() {
        val units = NepaliAksharaParser.applyAnusvaraContext(
            NepaliAksharaParser.parseAksharas("अँक"))
        assertEquals(listOf("axn"), units[0].phones)
    }

    @Test fun structuredGeminationTargetsOnlyIdenticalConjunctConsonants() {
        val units = NepaliAksharaParser.applyGemination(
            NepaliAksharaParser.parseAksharas("क्क"))
        assertEquals(listOf("k:", "ax"), units.single().phones)

        val unrelated = NepaliAksharaParser.applyGemination(
            NepaliAksharaParser.parseAksharas("कर्क"))
        assertEquals(listOf("k", "ax"), unrelated[0].phones)
    }


    @Test fun deletesMedialSchwaOnlyAtVerifiedCompoundBoundary() {
        val source = "कककक"
        val units = NepaliAksharaParser.applyCompoundSchwa(
            source,
            NepaliAksharaParser.parseAksharas(source),
            setOf("कक")
        )
        assertEquals(listOf("k", "ax", "k", "k", "ax", "k", "ax"),
            units.flatMap { it.phones })

        val withoutLexiconMatch = NepaliAksharaParser.applyCompoundSchwa(
            source,
            NepaliAksharaParser.parseAksharas(source),
            setOf("क", "ककक")
        )
        assertEquals(listOf("k", "ax", "k", "ax", "k", "ax", "k", "ax"),
            withoutLexiconMatch.flatMap { it.phones })
    }

    @Test fun appliesConservativeWordFinalSchwaDeletion() {
        val simple = NepaliAksharaParser.applySchwaDeletion(
            "घर", NepaliAksharaParser.parseAksharas("घर"))
        assertEquals("r", simple.last().phones.last())
        assertEquals(1, simple.last().phones.size)

        val conjunct = NepaliAksharaParser.applySchwaDeletion(
            "शब्द", NepaliAksharaParser.parseAksharas("शब्द"))
        assertEquals(listOf("s", "ax", "b", "d", "ax"), conjunct.flatMap { it.phones })

        val retainedAdverb = NepaliAksharaParser.applySchwaDeletion(
            "आज", NepaliAksharaParser.parseAksharas("आज"))
        assertEquals(listOf("aa", "dz", "ax"), retainedAdverb.flatMap { it.phones })

        val retainedVerb = NepaliAksharaParser.applySchwaDeletion(
            "गर्छ", NepaliAksharaParser.parseAksharas("गर्छ"))
        assertEquals("ax", retainedVerb.last().phones.last())
    }


    @Test fun findsLongestLexiconBackedCaseSuffixOnlyWhenWholeWordMisses() {
        val lexicon = mapOf(
            "घर" to listOf("gh", "ax", "r"),
            "विद्यालय" to listOf("b", "i", "d", "y", "aa", "l", "ax", "ay")
        )
        assertEquals("घर" to "हरूमा",
            NepaliAksharaParser.findLexiconSuffixMatch("घरहरूमा", lexicon))
        assertEquals("विद्यालय" to "हरूको",
            NepaliAksharaParser.findLexiconSuffixMatch("विद्यालयहरूको", lexicon))
        assertEquals(null,
            NepaliAksharaParser.findLexiconSuffixMatch("घर", lexicon))
        assertEquals(null,
            NepaliAksharaParser.findLexiconSuffixMatch("घरहरूमा", mapOf("घरहरूमा" to emptyList())))
    }

    @Test fun recognizesAllPinnedCaseSuffixFamiliesLongestFirst() {
        val lexicon = mapOf("घर" to listOf("gh", "ax", "r"))
        val cases = listOf(
            "घरहरूको" to ("घर" to "हरूको"),
            "घरहरूले" to ("घर" to "हरूले"),
            "घरहरूमा" to ("घर" to "हरूमा"),
            "घरहरूका" to ("घर" to "हरूका"),
            "घरहरूलाई" to ("घर" to "हरूलाई"),
            "घरहरूबाट" to ("घर" to "हरूबाट"),
            "घरहरूसँग" to ("घर" to "हरूसँग"),
            "घरलाई" to ("घर" to "लाई"),
            "घरबाट" to ("घर" to "बाट"),
            "घरसँग" to ("घर" to "सँग"),
            "घरहरू" to ("घर" to "हरू"),
            "घरमा" to ("घर" to "मा"),
            "घरको" to ("घर" to "को"),
            "घरका" to ("घर" to "का"),
            "घरकी" to ("घर" to "की"),
            "घरले" to ("घर" to "ले")
        )
        cases.forEach { (word, expected) ->
            assertEquals(word, expected,
                NepaliAksharaParser.findLexiconSuffixMatch(word, lexicon))
        }
    }

    @Test fun joinsLexiconRootAndRuleGeneratedSuffixPhonesWithOneBoundary() {
        assertEquals(
            listOf("gh", "ax", "r", ".", "h", "a", "r", "u"),
            NepaliAksharaParser.combineLexiconRootAndSuffixPhones(
                listOf("gh", "ax", "r", "."),
                listOf("h", "a", "r", "u")
            )
        )
        assertEquals(
            listOf("gh", "ax", "r"),
            NepaliAksharaParser.combineLexiconRootAndSuffixPhones(
                listOf("gh", "ax", "r"),
                emptyList()
            )
        )
        assertEquals(
            listOf("h", "a", "r", "u"),
            NepaliAksharaParser.combineLexiconRootAndSuffixPhones(
                emptyList(),
                listOf("h", "a", "r", "u")
            )
        )
    }

    @Test fun contractsOnlyDocumentedDiphthongPairs() {
        val contracted = NepaliAksharaParser.applyDiphthongContraction(
            NepaliAksharaParser.parseAksharas("अइ"))
        assertEquals(1, contracted.size)
        assertEquals(listOf("axj"), contracted.single().phones)
        assertEquals("अइ", contracted.single().text)

        val au = NepaliAksharaParser.applyDiphthongContraction(
            NepaliAksharaParser.parseAksharas("आउ"))
        assertEquals(listOf("aaw"), au.single().phones)

        val notContracted = NepaliAksharaParser.applyDiphthongContraction(
            NepaliAksharaParser.parseAksharas("इआ"))
        assertEquals(2, notContracted.size)
        assertEquals(listOf("i"), notContracted[0].phones)
        assertEquals(listOf("aa"), notContracted[1].phones)
    }

    @Test fun parsesIndependentVowels() {
        assertEquals(listOf("aa", "i", "u", "r", "i"), NepaliAksharaParser.parseBasePhones("आइउऋ"))
    }

    @Test fun parsesConsonantWithInherentVowelAndMatra() {
        assertEquals(listOf("k", "ax", "kh", "aa", "g", "i"), NepaliAksharaParser.parseBasePhones("कखागि"))
    }

    @Test fun parsesConjunctAndFinalVirama() {
        assertEquals(listOf("s", "t", "r", "ax", "k"), NepaliAksharaParser.parseBasePhones("स्त्रक्"))
    }

    @Test fun appliesNuktaTransform() {
        assertEquals(listOf("f", "ax", "z", "ax"), NepaliAksharaParser.parseBasePhones("फ़ज़"))
    }

    @Test fun precomposedAndDecomposedNuktaFormsMatch() {
        val decomposed = NepaliAksharaParser.parseBasePhones("फ़ज़")
        val precomposed = NepaliAksharaParser.parseBasePhones("\u095E\u095B")
        assertEquals(listOf("f", "ax", "z", "ax"), decomposed)
        assertEquals(decomposed, precomposed)
    }

    @Test fun nasalizesVowelsForChandrabinduAndAnusvara() {
        assertEquals(listOf("aan", "in"), NepaliAksharaParser.parseBasePhones("आँइं"))
    }

    @Test fun appendsVisargaAsH() {
        assertEquals(listOf("ax", "h"), NepaliAksharaParser.parseBasePhones("अः"))
    }

    @Test fun ignoresWhitespaceAndPunctuationAtThisStage() {
        assertEquals(listOf("ch", "aa"), NepaliClearStandardProfile.rewritePhones(
            NepaliAksharaParser.parseBasePhones("चा।")
        ))
    }

    @Test fun resolvesAnusvaraInLexiconPhoneStreams() {
        val source = listOf("axn", ".", "g", "ax")
        val expected = listOf("ax", "ng", ".", "g", "ax")
        assertEquals(expected, NepaliAksharaParser.applyAnusvaraToPhoneList(source))
        assertEquals(expected, NepaliAksharaParser.applyAnusvaraToPhoneList(expected))

        assertEquals(
            listOf("aa", "m", ".", "p", "ax"),
            NepaliAksharaParser.applyAnusvaraToPhoneList(
                listOf("aan", ".", "p", "ax")
            )
        )
        assertEquals(
            listOf("axn", ".", "s", "ax"),
            NepaliAksharaParser.applyAnusvaraToPhoneList(
                listOf("axn", ".", "s", "ax")
            )
        )
        assertEquals(
            listOf("o", ".", "g", "ax"),
            NepaliAksharaParser.applyAnusvaraToPhoneList(
                listOf("o", ".", "g", "ax")
            )
        )
    }


}
