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

    @Test fun readsExplicitPhoneNumbersDigitByDigit() {
        assertEquals(
            "फोन नम्बर: नौ आठ चार एक दुई तीन चार पाँच छ सात",
            NepaliNumberNormalizer.normalize("फोन नम्बर: ९८४१२३४५६७")
        )
        assertEquals(
            "मोबाइल नौ आठ चार एक दुई तीन चार पाँच छ सात",
            NepaliNumberNormalizer.normalize("मोबाइल 984-123-4567")
        )
        assertEquals(
            "सम्पर्क नम्बर: नौ आठ चार एक दुई तीन चार पाँच छ सात",
            NepaliNumberNormalizer.normalize("सम्पर्क नम्बर: ९८४ १२३ ४५६७")
        )
    }

    @Test fun readsExplicitOtpAndPinDigitByDigit() {
        assertEquals("OTP चार सात दुई नौ", NepaliNumberNormalizer.normalize("OTP ४७२९"))
        assertEquals("PIN: एक दुई तीन चार", NepaliNumberNormalizer.normalize("PIN: १२३४"))
        assertEquals("कोड: नौ आठ शून्य एक", NepaliNumberNormalizer.normalize("कोड: ९८०१"))
    }

    @Test fun doesNotReadUnlabelledNumbersDigitByDigit() {
        assertEquals(
            "एक अर्ब तेईस करोड पैँतालीस लाख सतसट्ठी हजार आठ सय नब्बे",
            NepaliNumberNormalizer.normalize("१२३४५६७८९०")
        )
        assertEquals("बाइस विद्यार्थी", NepaliNumberNormalizer.normalize("२२ विद्यार्थी"))
        assertEquals("दुई हजार सत्तरी साल", NepaliNumberNormalizer.normalize("२०७० साल"))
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

    @Test fun readsNineArabAndMixedScaleLargeNumbers() {
        assertEquals("नौ अर्ब", NepaliNumberNormalizer.normalize("९,००,००,००,०००"))
        assertEquals("नौ अर्ब", NepaliNumberNormalizer.cardinal(9_000_000_000L).joinToString(" "))
        assertEquals(
            "एक खरब नौ अर्ब",
            NepaliNumberNormalizer.cardinal(109_000_000_000L).joinToString(" ")
        )
    }

    @Test fun readsOtpWithLeadingZeroesDigitByDigit() {
        assertEquals("ओटिपी शून्य शून्य सात दुई", NepaliNumberNormalizer.normalize("ओटिपी ००७२"))
        assertEquals("OTP नौ आठ सात छ पाँच चार तीन दुई", NepaliNumberNormalizer.normalize("OTP 98765432"))
    }

    @Test fun keepsSentencePunctuationAroundNormalizedNumbers() {
        assertEquals(
            "आज नौ अर्ब रुपैयाँ भयो। भोलि एक सय रुपैयाँ हुन्छ।",
            NepaliNumberNormalizer.normalize("आज ९,००,००,००,००० रुपैयाँ भयो। भोलि १०० रुपैयाँ हुन्छ।")
        )
    }

    @Test fun coversCardinalScaleBoundariesThroughKharabAndMaximum() {
        val cases = mapOf(
            1L to "एक",
            10L to "दश",
            22L to "बाइस",
            99L to "उनान्सय",
            100L to "एक सय",
            999L to "नौ सय उनान्सय",
            1_000L to "एक हजार",
            99_999L to "उनान्सय हजार नौ सय उनान्सय",
            100_000L to "एक लाख",
            10_000_000L to "एक करोड",
            1_000_000_000L to "एक अर्ब",
            10_000_000_000L to "दश अर्ब",
            100_000_000_000L to "एक खरब",
            999_999_999_999L to "नौ खरब उनान्सय अर्ब उनान्सय करोड उनान्सय लाख उनान्सय हजार नौ सय उनान्सय"
        )
        for ((value, expected) in cases) {
            assertEquals("Incorrect cardinal for $value", expected, NepaliNumberNormalizer.cardinal(value).joinToString(" "))
        }
    }

    @Test fun readsDecimalFractionsDigitByDigit() {
        assertEquals("तीन दशमलव एक चार", NepaliNumberNormalizer.normalize("३.१४"))
        assertEquals("शून्य दशमलव पाँच", NepaliNumberNormalizer.normalize("०.५"))
        assertEquals("बाह्र दशमलव शून्य पाँच", NepaliNumberNormalizer.normalize("12.05"))
        assertEquals("एक सय दशमलव दुई पाँच", NepaliNumberNormalizer.normalize("१००.२५"))
    }

    @Test fun readsPercentSignsAsTheNepaliWordForPercent() {
        assertEquals("बाह्र प्रतिशत", NepaliNumberNormalizer.normalize("१२%"))
        assertEquals("तीन दशमलव पाँच प्रतिशत", NepaliNumberNormalizer.normalize("३.५%"))
        assertEquals("एक सय प्रतिशत", NepaliNumberNormalizer.normalize("100٪"))
    }

}
