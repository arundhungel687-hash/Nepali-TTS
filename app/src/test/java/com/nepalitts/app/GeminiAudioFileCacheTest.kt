package com.nepalitts.app

import java.io.File
import java.io.IOException
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class GeminiAudioFileCacheTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    private fun identity(text: String = "नमस्कार।", voice: String = "erinome") =
        GeminiAudioCacheIdentity(
            transcript = text,
            voiceId = voice,
            modelId = "gemini-3.8-flash-tts"
        )

    @Test
    fun onlyCompletedAudioCanBeReadBack() {
        val cache = GeminiAudioFileCache(temporaryFolder.newFolder("cache"))
        val key = identity()
        assertNull(cache.find(key))

        val bytes = byteArrayOf(1, 2, 3, 4)
        val stored = cache.storeCompleted(key) { it.write(bytes) }

        assertTrue(stored.isFile)
        assertArrayEquals(bytes, stored.readBytes())
        assertEquals(stored.canonicalFile, cache.find(key)?.canonicalFile)
    }

    @Test
    fun differentTranscriptOrVoiceIsCacheMiss() {
        val cache = GeminiAudioFileCache(temporaryFolder.newFolder("cache"))
        cache.storeCompleted(identity()) { it.write(byteArrayOf(7, 8)) }

        assertNull(cache.find(identity(text = "नमस्कार !")))
        assertNull(cache.find(identity(voice = "vindemiatrix")))
    }

    @Test
    fun emptyAudioIsNotPublished() {
        val directory = temporaryFolder.newFolder("cache")
        val cache = GeminiAudioFileCache(directory)

        val failure = runCatching {
            cache.storeCompleted(identity()) { /* provider returned no audio */ }
        }.exceptionOrNull()

        assertTrue(failure is IOException)
        assertNull(cache.find(identity()))
        assertFalse(directory.listFiles()?.any { it.name.endsWith(".tmp") } ?: false)
    }

    @Test
    fun failedStreamIsNotPublished() {
        val directory = temporaryFolder.newFolder("cache")
        val cache = GeminiAudioFileCache(directory)

        val failure = runCatching {
            cache.storeCompleted(identity()) {
                it.write(byteArrayOf(1, 2, 3))
                throw IOException("network stream interrupted")
            }
        }.exceptionOrNull()

        assertTrue(failure is IOException)
        assertNull(cache.find(identity()))
        assertFalse(directory.listFiles()?.any { it.name.endsWith(".tmp") } ?: false)
    }

    @Test
    fun cachePrunesOldEntriesToStayWithinLimit() {
        val cache = GeminiAudioFileCache(
            temporaryFolder.newFolder("cache"),
            maxBytes = 5L
        )
        val first = cache.storeCompleted(identity(text = "पहिलो")) {
            it.write(byteArrayOf(1, 2, 3))
        }
        val second = cache.storeCompleted(identity(text = "दोस्रो")) {
            it.write(byteArrayOf(4, 5, 6, 7))
        }

        assertTrue(second.isFile)
        assertTrue(second.length() <= 5L)
        assertTrue(directoryPcmBytes(second.parentFile!!) <= 5L)
        assertFalse(first.exists())
    }

    @Test
    fun clearRemovesAudioAndTemporaryEntries() {
        val directory = temporaryFolder.newFolder("cache")
        val cache = GeminiAudioFileCache(directory)
        cache.storeCompleted(identity()) { it.write(byteArrayOf(1)) }
        File(directory, "orphan.tmp").writeBytes(byteArrayOf(2))

        cache.clear()

        assertNull(cache.find(identity()))
        assertFalse(File(directory, "orphan.tmp").exists())
    }

    private fun directoryPcmBytes(directory: File): Long =
        directory.listFiles()?.filter { it.name.endsWith(".pcm") }?.sumOf { it.length() } ?: 0L
}
