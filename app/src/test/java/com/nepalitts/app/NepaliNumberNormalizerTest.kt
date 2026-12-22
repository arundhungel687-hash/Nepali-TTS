package com.nepalitts.app

import org.junit.Assert.assertEquals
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

    @Test fun preservesNonDigitsAndMixedText() {
        assertEquals("फोन: नौ सय असी-बाह्र", NepaliNumberNormalizer.normalize("फोन: ९८०-12"))
    }

    @Test fun zeroAndMaximumSupportedCardinal() {
        assertEquals(listOf("शून्य"), NepaliNumberNormalizer.cardinal(0))
        assertEquals(listOf("नब्बे", "करोड"), NepaliNumberNormalizer.cardinal(900000000))
    }
}
