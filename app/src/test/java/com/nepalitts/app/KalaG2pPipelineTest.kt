package com.nepalitts.app

import com.google.gson.JsonParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeNotNull
import org.junit.Test

/**
 * End-to-end differential test: Kotlin G2P + lexicon + token encoder must
 * produce the exact same phone stream and IDs as the pinned Python frontend.
 */
class KalaG2pPipelineTest {
    @Test
    fun matchesPinnedPythonPhonesAndKalaTokenIdsForRealSentences() {
        val loader = javaClass.classLoader!!
        val configStream = loader.getResourceAsStream("kala-config.json")
        val lexiconStream = loader.getResourceAsStream("candidates_lexicon.tsv")
        val fixtureStream = loader.getResourceAsStream("kala-smoke-input.json")
        assumeNotNull(
            "CI supplies pinned model config, full candidate lexicon and Python fixtures",
            configStream, lexiconStream, fixtureStream
        )

        val config = configStream!!.bufferedReader(Charsets.UTF_8).use { it.readText() }
        val vocabulary = KalaTokenEncoder.vocabularyFromConfig(config)
        val lexicon = lexiconStream!!.use { NepaliLexiconTsv.parse(it) }
        val fixtures = fixtureStream!!.bufferedReader(Charsets.UTF_8).use {
            JsonParser.parseReader(it).asJsonArray
        }
        assertEquals("Expected three real Nepali sentence fixtures × two speakers", 6, fixtures.size())

        val seenTexts = mutableSetOf<String>()
        val seenSpeakers = mutableSetOf<Int>()
        for (fixture in fixtures) {
            val item = fixture.asJsonObject
            val text = item.get("text").asString
            val expectedPhones = item.getAsJsonArray("phones").map { it.asString }
            val expectedIds = item.getAsJsonArray("token_ids").map { it.asLong }
            val speaker = item.get("speaker_id").asInt

            val actual = KalaG2pPipeline.encode(text, lexicon, vocabulary)
            assertEquals("Kotlin phones for: $text", expectedPhones, actual.phones)
            assertEquals("Kotlin Kala token IDs for: $text", expectedIds, actual.tokenIds)
            assertTrue("Fixture must use public human speaker IDs", speaker == 1 || speaker == 2)
            seenTexts += text
            seenSpeakers += speaker
        }
        assertEquals(3, seenTexts.size)
        assertEquals(setOf(1, 2), seenSpeakers)
    }
    @Test
    fun expandsTwentyTwoAndHundredBeforeKalaPhonemization() {
        val loader = javaClass.classLoader!!
        val configStream = loader.getResourceAsStream("kala-config.json")
        val lexiconStream = loader.getResourceAsStream("candidates_lexicon.tsv")
        assumeNotNull(
            "CI supplies pinned model config and full candidate lexicon",
            configStream, lexiconStream
        )
        val config = configStream!!.bufferedReader(Charsets.UTF_8).use { it.readText() }
        val vocabulary = KalaTokenEncoder.vocabularyFromConfig(config)
        val lexicon = lexiconStream!!.use { NepaliLexiconTsv.parse(it) }

        val twentyTwo = KalaG2pPipeline.encode("२२", lexicon, vocabulary)
        assertEquals(listOf("बाइस"), twentyTwo.words)
        assertEquals(
            "२२ must reach Kala as the pinned lexicon pronunciation for बाइस",
            listOf("b", "aaj", "s"),
            twentyTwo.phones
        )

        val hundred = KalaG2pPipeline.encode("१००", lexicon, vocabulary)
        assertEquals(listOf("एक", "सय"), hundred.words)
        assertEquals(
            "१०० must reach Kala as the pinned lexicon pronunciation for एक सय",
            listOf("e", "k", "s", "ax", "y", "ax"),
            hundred.phones
        )
    }

    @Test
    fun encodesNepaliVowelsConsonantsMatrasAndConjunctsWithoutDroppingLetters() {
        val loader = javaClass.classLoader!!
        val configStream = loader.getResourceAsStream("kala-config.json")
        val lexiconStream = loader.getResourceAsStream("candidates_lexicon.tsv")
        assumeNotNull(
            "CI supplies pinned model config and full candidate lexicon",
            configStream, lexiconStream
        )
        val config = configStream!!.bufferedReader(Charsets.UTF_8).use { it.readText() }
        val vocabulary = KalaTokenEncoder.vocabularyFromConfig(config)
        val lexicon = lexiconStream!!.use { NepaliLexiconTsv.parse(it) }

        val samples = listOf(
            "अ आ इ ई उ ऊ ऋ ए ऐ ओ औ अं अः",
            "क ख ग घ ङ च छ ज झ ञ ट ठ ड ढ ण त थ द ध न प फ ब भ म य र ल व श ष स ह",
            "का कि की कु कू कृ के कै को कौ कं कः",
            "क्ष त्र ज्ञ श्र द्य द्व स्त्र प्र क्र ग्र ब्र",
            "विद्यालय दृष्टिविहीन सञ्चार प्रविधि स्वास्थ्य क्षेत्र ज्ञान"
        )
        for (sample in samples) {
            val encoded = KalaG2pPipeline.encode(sample, lexicon, vocabulary)
            assertTrue("No words were produced for: $sample", encoded.words.isNotEmpty())
            assertTrue("No phones were produced for: $sample", encoded.phones.isNotEmpty())
            assertTrue("No Kala token IDs were produced for: $sample", encoded.tokenIds.size > 2)
            assertTrue(
                "Unexpected unknown token in: $sample",
                encoded.tokenIds.all { it in 0L until vocabulary.numSymbols.toLong() }
            )
        }
    }


    @Test
    fun mapsCommonNepaliAndEnglishPunctuationToKalaPauseTokens() {
        val loader = javaClass.classLoader!!
        val configStream = loader.getResourceAsStream("kala-config.json")
        val lexiconStream = loader.getResourceAsStream("candidates_lexicon.tsv")
        assumeNotNull(
            "CI supplies pinned model config and full candidate lexicon",
            configStream, lexiconStream
        )
        val config = configStream!!.bufferedReader(Charsets.UTF_8).use { it.readText() }
        val vocabulary = KalaTokenEncoder.vocabularyFromConfig(config)
        val lexicon = lexiconStream!!.use { NepaliLexiconTsv.parse(it) }

        val encoded = KalaG2pPipeline.encode(
            "पहिलो; दोस्रो: तेस्रो؟ चौथो… पाँचौँ / छैटौँ",
            lexicon,
            vocabulary
        )
        assertEquals(3, encoded.phones.count { it == "<comma>" })
        assertEquals(1, encoded.phones.count { it == "<question>" })
        assertEquals(1, encoded.phones.count { it == "<period>" })
        assertEquals(
            listOf("पहिलो", "दोस्रो", "तेस्रो", "चौथो", "पाँचौँ", "छैटौँ"),
            encoded.words
        )

        val bracketed = KalaG2pPipeline.encode(
            "“पहिलो” (दोस्रो), [तेस्रो]!",
            lexicon,
            vocabulary
        )
        assertEquals(listOf("पहिलो", "दोस्रो", "तेस्रो"), bracketed.words)
        assertEquals(1, bracketed.phones.count { it == "<comma>" })
        assertEquals(1, bracketed.phones.count { it == "<exclaim>" })
    }

}
