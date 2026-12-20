package com.nepalitts.app

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class Pcm16EncoderTest {
    @Test
    fun convertsSilenceToZeroSamples() {
        assertArrayEquals(byteArrayOf(0, 0, 0, 0), Pcm16Encoder.convert(floatArrayOf(0f, 0f)))
    }

    @Test
    fun encodesPositiveAndNegativeSamplesAsLittleEndianPcm16() {
        val actual = Pcm16Encoder.convert(floatArrayOf(0.5f, -0.5f))
        assertArrayEquals(
            byteArrayOf(0xFF.toByte(), 0x3F, 0x01, 0xC0.toByte()),
            actual
        )
    }

    @Test
    fun clipsSamplesOutsideNormalizedRange() {
        assertArrayEquals(
            Pcm16Encoder.convert(floatArrayOf(1f, -1f)),
            Pcm16Encoder.convert(floatArrayOf(3f, -3f))
        )
    }

    @Test
    fun convertsNonFiniteSamplesToSilence() {
        val actual = Pcm16Encoder.convert(floatArrayOf(Float.NaN, Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY))
        assertArrayEquals(byteArrayOf(0, 0, 0, 0, 0, 0), actual)
    }

    @Test
    fun emptyInputProducesEmptyOutput() {
        assertEquals(0, Pcm16Encoder.convert(floatArrayOf()).size)
    }
    @Test
    fun appliesAndroidRequestedSynthesisVolume() {
        assertArrayEquals(
            byteArrayOf(0xFF.toByte(), 0x1F),
            Pcm16Encoder.convert(floatArrayOf(0.5f), 0.5f)
        )
    }

    @Test
    fun zeroSynthesisVolumeProducesSilence() {
        assertArrayEquals(
            byteArrayOf(0, 0, 0, 0),
            Pcm16Encoder.convert(floatArrayOf(0.8f, -0.8f), 0f)
        )
    }

    @Test
    fun synthesisVolumeIsClampedToAndroidRange() {
        assertArrayEquals(
            Pcm16Encoder.convert(floatArrayOf(0.5f), 1f),
            Pcm16Encoder.convert(floatArrayOf(0.5f), 2f)
        )
    }

}
