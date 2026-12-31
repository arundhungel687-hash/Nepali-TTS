package com.nepalitts.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NepaliNumberNormalizerTest {
    @Test fun normalizesAsciiAndDevanagariDigits() {
        assertEquals("मसँग एक्काइस किताब छन्।", NepaliNumberNormalizer.normalize("मसँग 21 किताब छन्।"))
        assertEquals("आज छ गते हो।", NepaliNumberNormalizer.normalize("आज ६ गते हो।"))
    }

    @Test fun handlesPlaceValues() {
        assertEquals("एक सय पाँच", NepaliNumberNormalizer.cardinal(105).joinToString(" "))
        assertEquals("दुई हजार तीन सय", NepaliNumberNormalizer.cardinal(2300).joinToString(" "))
        assertEquals("एक लाख", NepaliNumberNormalizer.cardinal(100000).joinToString(" "))
        assertEquals("एक करोड", NepaliNumberNormalizer.cardinal(10000000).joinToString(" "))
    }

    @Test fun readsGroupedNumbersAsOneNepaliCardinal() {
        assertEquals("सत्ताइस हजार दुई सय", NepaliNumberNormalizer.normalize("27,200"))
        assertEquals("सत्ताइस हजार दुई सय", NepaliNumberNormalizer.normalize("२७,२००"))
        assertEquals("दुई लाख बहत्तर हजार", NepaliNumberNormalizer.normalize("२,७२,०००"))
        assertEquals("बाइस", NepaliNumberNormalizer.normalize("२२"))
    }

    @Test fun preservesNonDigitsAndMixedText() {
        assertEquals("फोन: नौ सय असी-बाह्र", NepaliNumberNormalizer.normalize("फोन: ९८०-12"))
    }

    @Test fun zeroAndMaximumSupportedCardinal() {
        assertEquals(listOf("शून्य"), NepaliNumberNormalizer.cardinal(0))
        assertEquals(listOf("नब्बे", "करोड"), NepaliNumberNormalizer.cardinal(900000000))
    }

    @Test fun matchesPinnedFrontendCardinalCompositionVectors() {
        assertEquals(listOf("दुई", "सय", "पचास"), NepaliNumberNormalizer.cardinal(250))
        assertEquals(listOf("तीन", "सय", "पैंसट्ठी"), NepaliNumberNormalizer.cardinal(365))
        assertEquals(
            listOf("एक", "हजार", "दुई", "सय", "चौँतिस"),
            NepaliNumberNormalizer.cardinal(1234)
        )
        assertEquals(
            listOf("एक", "करोड", "एक", "लाख", "एक", "हजार", "एक", "सय", "एक"),
            NepaliNumberNormalizer.cardinal(10_101_101)
        )
    }

    @Test fun parsesMixedAsciiAndDevanagariDigitsAsOneRun() {
        assertEquals("एक्काइस", NepaliNumberNormalizer.normalize("२1"))
        assertEquals("पच्चिस", NepaliNumberNormalizer.normalize("2५"))
    }

    @Test fun usesNepaliArabAndKharabPlaceValues() {
        assertEquals("एक अर्ब", NepaliNumberNormalizer.normalize("१,००,००,००,०००"))
        assertEquals("दुई अर्ब", NepaliNumberNormalizer.normalize("२,००,००,००,०००"))
        assertEquals(
            "एक अर्ब तेईस करोड पैँतालीस लाख सतसट्ठी हजार आठ सय नब्बे",
            NepaliNumberNormalizer.normalize("1,234,567,890")
        )
        assertEquals("एक खरब", NepaliNumberNormalizer.normalize("१,००,००,००,००,०००"))
        assertEquals("नौ खरब", NepaliNumberNormalizer.normalize("९,००,००,००,००,०००"))
    }

    @Test fun checksEveryTwoDigitCardinalHasAReadableWord() {
        for (number in 0L..99L) {
            val spoken = NepaliNumberNormalizer.cardinal(number).joinToString(" ")
            assertTrue("Missing Nepali word for $number", spoken.isNotBlank())
            assertTrue("Unexpected multi-part word for $number: $spoken", spoken.split(" ").size == 1)
        }
    }

    @Test fun handlesPlaceValueBoundariesWithoutDroppingZeros() {
        assertEquals("एक सय", NepaliNumberNormalizer.normalize("१००"))
        assertEquals("एक सय एक", NepaliNumberNormalizer.normalize("१०१"))
        assertEquals("एक हजार", NepaliNumberNormalizer.normalize("१०००"))
        assertEquals("एक लाख", NepaliNumberNormalizer.normalize("१,००,०००"))
        assertEquals("एक करोड", NepaliNumberNormalizer.normalize("१,००,००,०००"))
        assertEquals("एक अर्ब", NepaliNumberNormalizer.normalize("१,००,००,००,०००"))
    }
}
