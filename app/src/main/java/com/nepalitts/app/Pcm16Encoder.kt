package com.nepalitts.app

/**
 * Converts Sherpa's normalized float audio into Android's little-endian PCM16.
 * Optional gain raises quiet model output; a soft limiter reduces harsh clipping.
 */
internal object Pcm16Encoder {
    fun convert(samples: FloatArray, volume: Float = 1f, gain: Float = 1f): ByteArray {
        require(samples.size <= Int.MAX_VALUE / 2) { "Audio buffer is too large" }
        val safeVolume = if (volume.isFinite()) volume.coerceIn(0f, 1f) else 0f
        val safeGain = if (gain.isFinite()) gain.coerceIn(1f, 3f) else 1f
        val bytes = ByteArray(samples.size * 2)
        for (index in samples.indices) {
            val sample = samples[index]
            // Treat non-finite model output as silence instead of allowing NaN
            // or infinity to leak into the PCM stream.
            val finiteSample = if (sample.isFinite()) sample else 0f
            val amplified = finiteSample * safeGain
            // Gentle saturation: boost quieter speech while limiting peaks.
            val limiterStrength = 0.35f * (safeGain - 1f)
            val limited = amplified / (1f + limiterStrength * kotlin.math.abs(amplified))
            val value = (limited * safeVolume).coerceIn(-1f, 1f)
                .let { (it * 32767f).toInt() }
            bytes[index * 2] = value.toByte()
            bytes[index * 2 + 1] = (value shr 8).toByte()
        }
        return bytes
    }
}
