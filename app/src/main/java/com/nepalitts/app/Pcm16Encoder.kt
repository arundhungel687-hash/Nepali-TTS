package com.nepalitts.app

/**
 * Converts Sherpa's normalized float audio into Android's little-endian PCM16.
 * Applies Android's requested synthesis volume before safe PCM clipping.
 */
internal object Pcm16Encoder {
    fun convert(samples: FloatArray, volume: Float = 1f): ByteArray {
        require(samples.size <= Int.MAX_VALUE / 2) { "Audio buffer is too large" }
        val safeVolume = if (volume.isFinite()) volume.coerceIn(0f, 1f) else 0f
        val bytes = ByteArray(samples.size * 2)
        for (index in samples.indices) {
            val sample = samples[index]
            // Treat non-finite model output as silence instead of allowing NaN
            // or infinity to leak into the PCM stream.
            val finiteSample = if (sample.isFinite()) sample else 0f
            val value = (finiteSample * safeVolume).coerceIn(-1f, 1f).let { (it * 32767f).toInt() }
            bytes[index * 2] = value.toByte()
            bytes[index * 2 + 1] = (value shr 8).toByte()
        }
        return bytes
    }
}
