package com.nepalitts.app

/** Small PCM boundary treatment; it does not alter phonemes or synthesis timing. */
internal object KalaAudioSmoother {
    private const val DEFAULT_SAMPLE_RATE = 22050
    private const val EDGE_FADE_MS = 3
    private const val SENTENCE_PAUSE_MS = 100

    fun fadeEdges(samples: FloatArray, sampleRate: Int = DEFAULT_SAMPLE_RATE): FloatArray {
        if (samples.isEmpty() || sampleRate <= 0) return samples.copyOf()
        val fadeSamples = minOf(sampleRate * EDGE_FADE_MS / 1000, samples.size / 2)
        if (fadeSamples == 0) return samples.copyOf()
        return samples.copyOf().also { output ->
            for (index in 0 until fadeSamples) {
                val gain = (index + 1).toFloat() / (fadeSamples + 1).toFloat()
                output[index] *= gain
                output[output.lastIndex - index] *= gain
            }
        }
    }

    fun sentencePause(sampleRate: Int = DEFAULT_SAMPLE_RATE): FloatArray {
        require(sampleRate > 0) { "Sample rate must be positive" }
        return FloatArray(sampleRate * SENTENCE_PAUSE_MS / 1000)
    }
}
