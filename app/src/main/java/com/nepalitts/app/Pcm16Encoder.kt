package com.nepalitts.app

/**
 * Converts Sherpa's normalized float audio into Android's little-endian PCM16.
 * Kept independent of Android classes so clipping and byte order can be unit-tested.
 */
internal object Pcm16Encoder {
    fun convert(samples: FloatArray): ByteArray {
        require(samples.size <= Int.MAX_VALUE / 2) { "Audio buffer is too large" }
        val bytes = ByteArray(samples.size * 2)
        for (index in samples.indices) {
            val sample = samples[index]
            // Treat non-finite model output as silence instead of allowing NaN
            // or infinity to leak into the PCM stream.
            val finiteSample = if (sample.isFinite()) sample else 0f
            val value = (finiteSample.coerceIn(-1f, 1f) * 32767f).toInt()
            bytes[index * 2] = value.toByte()
            bytes[index * 2 + 1] = (value shr 8).toByte()
        }
        return bytes
    }
}
