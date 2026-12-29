package com.nepalitts.app

import kotlin.math.abs
import kotlin.math.tanh

/**
 * Converts float audio into Android little-endian PCM16.
 * Preserve the model waveform linearly below the peak ceiling; only rare peaks
 * enter the smooth limiter, avoiding the always-on compression of quiet speech.
 */
internal object Pcm16Encoder {
    fun convert(samples: FloatArray, volume: Float = 1f, gain: Float = 1f): ByteArray {
        require(samples.size <= Int.MAX_VALUE / 2) { "Audio buffer is too large" }
        val safeVolume = if (volume.isFinite()) volume.coerceIn(0f, 1f) else 0f
        val safeGain = if (gain.isFinite()) gain.coerceIn(1f, 3f) else 1f
        val bytes = ByteArray(samples.size * 2)
        for (index in samples.indices) {
            val sample = samples[index]
            val finiteSample = if (sample.isFinite()) sample else 0f
            val amplified = finiteSample * safeGain
            val magnitude = abs(amplified)
            // Do not compress ordinary speech. Smoothly catch only peaks above -0.7 dBFS.
            val limited = if (magnitude <= 0.92f) amplified else {
                val softPeak = 0.92f + 0.08f * tanh(((magnitude - 0.92f) / 0.08f).toDouble()).toFloat()
                if (amplified < 0f) -softPeak else softPeak
            }
            val value = (limited * safeVolume).coerceIn(-1f, 1f)
                .let { (it * 32767f).toInt() }
            bytes[index * 2] = value.toByte()
            bytes[index * 2 + 1] = (value shr 8).toByte()
        }
        return bytes
    }
}
