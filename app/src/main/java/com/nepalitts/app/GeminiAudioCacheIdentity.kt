package com.nepalitts.app

import java.security.MessageDigest

/**
 * Identifies one completed Gemini TTS result without ever treating a different
 * transcript, voice, model revision, or audio format as an offline cache hit.
 *
 * The transcript is intentionally kept exact: whitespace and punctuation can
 * affect spoken output and must not be silently normalized for cache reuse.
 */
data class GeminiAudioCacheIdentity(
    val transcript: String,
    val voiceId: String,
    val modelId: String,
    val languageTag: String = "ne-NP",
    val styleSettings: String = "",
    val sampleRateHz: Int = 24_000,
    val channelCount: Int = 1,
    val audioEncodingVersion: String = "pcm16-v1"
) {
    init {
        require(transcript.isNotEmpty()) { "Transcript must not be empty" }
        require(voiceId.isNotBlank()) { "Gemini voice ID must not be blank" }
        require(modelId.isNotBlank()) { "Gemini model ID must not be blank" }
        require(languageTag.isNotBlank()) { "Language tag must not be blank" }
        require(sampleRateHz > 0) { "Sample rate must be positive" }
        require(channelCount > 0) { "Channel count must be positive" }
        require(audioEncodingVersion.isNotBlank()) { "Audio encoding version must not be blank" }
    }

    /** Stable SHA-256 filename key; each field is length-prefixed to avoid ambiguity. */
    fun cacheKey(): String {
        val fields = listOf(
            transcript,
            voiceId,
            modelId,
            languageTag,
            styleSettings,
            sampleRateHz.toString(),
            channelCount.toString(),
            audioEncodingVersion
        )
        val digest = MessageDigest.getInstance("SHA-256")
        fields.forEach { field ->
            val bytes = field.toByteArray(Charsets.UTF_8)
            val length = bytes.size
            digest.update(
                byteArrayOf(
                    (length ushr 24).toByte(),
                    (length ushr 16).toByte(),
                    (length ushr 8).toByte(),
                    length.toByte()
                )
            )
            digest.update(bytes)
        }
        return digest.digest().joinToString("") { byte -> "%02x".format(byte) }
    }
}
