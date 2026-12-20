package com.nepalitts.app

import org.junit.Assert.assertEquals
import org.junit.Test

class NepaliTextNormalizationTest {
    @Test
    fun keepsOrdinaryNepaliTextAndPunctuation() {
        val input = "नेपाल सुन्दर देश हो। तपाईंलाई कस्तो छ?"
        assertEquals(input, normalizeNepaliText(input))
    }

    @Test
    fun normalizationIsIdempotent() {
        val input = "नेपाली भाषा परीक्षण"
        val once = normalizeNepaliText(input)
        assertEquals(once, normalizeNepaliText(once))
    }

    @Test
    fun normalizesCanonicallyEquivalentUnicodeInput() {
        // Latin combining acute is used here to verify the JVM NFC operation;
        // the same normalization function is applied to all incoming text.
        val decomposed = "Cafe\u0301"
        assertEquals("Caf\u00e9", normalizeNepaliText(decomposed))
    }
}
