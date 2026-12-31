package com.nepalitts.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GeminiAudioCacheIdentityTest {
    private fun identity(
        transcript: String = "नमस्कार। आज मौसम राम्रो छ।",
        voiceId: String = "erinome",
        modelId: String = "gemini-3.8-flash-tts",
        languageTag: String = "ne-NP",
        styleSettings: String = "neutral",
        sampleRateHz: Int = 24_000,
        channelCount: Int = 1,
        audioEncodingVersion: String = "pcm16-v1"
    ) = GeminiAudioCacheIdentity(
        transcript, voiceId, modelId, languageTag, styleSettings,
        sampleRateHz, channelCount, audioEncodingVersion
    )

    @Test
    fun sameIdentityProducesStableSha256Key() {
        assertEquals(identity().cacheKey(), identity().cacheKey())
        assertTrue(identity().cacheKey().matches(Regex("[0-9a-f]{64}")))
    }

    @Test
    fun differentTranscriptNeverSharesCacheKey() {
        assertNotEquals(identity().cacheKey(), identity(transcript = "नमस्कार ! आज मौसम राम्रो छ।").cacheKey())
        // Exact text is intentional: even whitespace differences are distinct.
        assertNotEquals(identity().cacheKey(), identity(transcript = "नमस्कार।  आज मौसम राम्रो छ।").cacheKey())
    }

    @Test
    fun voiceAndModelRevisionArePartOfIdentity() {
        assertNotEquals(identity().cacheKey(), identity(voiceId = "vindemiatrix").cacheKey())
        assertNotEquals(identity().cacheKey(), identity(modelId = "gemini-3.8-flash-lite-tts").cacheKey())
    }

    @Test
    fun languageStyleAndAudioFormatArePartOfIdentity() {
        val original = identity().cacheKey()
        assertNotEquals(original, identity(languageTag = "hi-IN").cacheKey())
        assertNotEquals(original, identity(styleSettings = "warm").cacheKey())
        assertNotEquals(original, identity(sampleRateHz = 16_000).cacheKey())
        assertNotEquals(original, identity(channelCount = 2).cacheKey())
        assertNotEquals(original, identity(audioEncodingVersion = "wav16-v1").cacheKey())
    }

    @Test
    fun blankVoiceOrModelIsRejected() {
        val blankVoice = runCatching { identity(voiceId = " ") }.exceptionOrNull()
        val blankModel = runCatching { identity(modelId = "") }.exceptionOrNull()
        assertTrue(blankVoice is IllegalArgumentException)
        assertTrue(blankModel is IllegalArgumentException)
    }
}
