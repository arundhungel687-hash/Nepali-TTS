package com.nepalitts.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class KalaTokenEncoderTest {
    private val map = mapOf(
        "^" to listOf(1),
        "$" to listOf(2),
        "aa" to listOf(17),
        "chh" to listOf(28),
        "ng:" to listOf(91)
    )

    @Test fun mapsWholeMultiCharacterPhonesAndAddsBoundaryIdsOnce() {
        val ids = KalaTokenEncoder.encode(
            listOf("aa", ".", "chh", "|", "ng:"),
            map,
            numSymbols = 173
        )
        assertEquals(listOf(1L, 17L, 28L, 91L, 2L), ids)
    }

    @Test fun loadsRealCheckpointVocabularyAndEncodesKnownNepaliWord() {
        // Load the actual pinned checkpoint config copied into test resources by CI.
        val stream = javaClass.classLoader?.getResourceAsStream("kala-config.json")
            ?: error("CI must provide the pinned Kala config fixture")
        val config = stream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        val vocabulary = KalaTokenEncoder.vocabularyFromConfig(config)
        val ids = KalaTokenEncoder.encode(
            listOf("ch", "aa", "r"),
            vocabulary.phonemeIdMap,
            vocabulary.numSymbols
        )
        assertEquals(listOf(1L, 98L, 10L, 61L, 2L), ids)
    }

    @Test fun rejectsMalformedCheckpointVocabulary() {
        assertThrows(IllegalArgumentException::class.java) {
            KalaTokenEncoder.vocabularyFromConfig(
                """{"num_symbols":173,"phoneme_id_map":{"^":[1],"$":[173]}}"""
            )
        }
    }

    @Test fun rejectsUnknownPhoneInsteadOfSilentlyChangingPronunciation() {
        assertThrows(IllegalArgumentException::class.java) {
            KalaTokenEncoder.encode(listOf("unknown"), map, 173)
        }
    }

    @Test fun rejectsOutOfRangeCheckpointIds() {
        val invalid = map + ("aa" to listOf(173))
        assertThrows(IllegalArgumentException::class.java) {
            KalaTokenEncoder.encode(listOf("aa"), invalid, 173)
        }
    }

    @Test fun rejectsMultiIdTokenEntries() {
        val invalid = map + ("aa" to listOf(17, 18))
        assertThrows(IllegalArgumentException::class.java) {
            KalaTokenEncoder.encode(listOf("aa"), invalid, 173)
        }
    }

    @Test fun rejectsEmptyPhoneSequences() {
        assertThrows(IllegalArgumentException::class.java) {
            KalaTokenEncoder.encode(listOf(".", "|"), map, 173)
        }
    }

    @Test fun doesNotAcceptFrontendSuppliedBoundaryMarkers() {
        assertThrows(IllegalArgumentException::class.java) {
            KalaTokenEncoder.encode(listOf("^", "aa", "$"), map, 173)
        }
    }
}
