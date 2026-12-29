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
    fun smoothlyLimitsSamplesOutsideNormalizedRange() {
        val output = Pcm16Encoder.convert(floatArrayOf(3f, -3f))
        val positive = decodeSample(output, 0)
        val negative = decodeSample(output, 1)
        assertTrue(positive > 0.99f && positive <= 1.0f)
        assertTrue(negative < -0.99f && negative >= -1.0f)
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

    private fun decodeSample(bytes: ByteArray, index: Int = 0): Float {
        val raw = ((bytes[index * 2 + 1].toInt() shl 8) or
            (bytes[index * 2].toInt() and 0xff)).toShort().toInt()
        return raw / 32767f
    }

    @Test
    fun ordinarySpeechUsesLinearGainWithoutAlwaysOnCompression() {
        val output = Pcm16Encoder.convert(floatArrayOf(0.1f, -0.1f), gain = 2.0f)
        assertEquals(0.2f, decodeSample(output, 0), 0.0001f)
        assertEquals(-0.2f, decodeSample(output, 1), 0.0001f)
    }

    @Test
    fun onlyLargePeaksEnterSmoothLimiter() {
        val output = Pcm16Encoder.convert(floatArrayOf(0.8f, -0.8f), gain = 2.0f)
        val positive = decodeSample(output, 0)
        val negative = decodeSample(output, 1)
        assertTrue(positive > 0.92f && positive <= 1.0f)
        assertTrue(negative < -0.92f && negative >= -1.0f)
        assertEquals(positive, -negative, 0.0001f)
    }

    @Test
    fun volumeIsAppliedAfterPeakControl() {
        val full = Pcm16Encoder.convert(floatArrayOf(0.2f), volume = 1f, gain = 2f)
        val half = Pcm16Encoder.convert(floatArrayOf(0.2f), volume = 0.5f, gain = 2f)
        assertEquals(decodeSample(full) * 0.5f, decodeSample(half), 0.0001f)
    }

}
