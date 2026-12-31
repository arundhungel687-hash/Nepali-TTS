package com.nepalitts.app

import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.OutputStream

/**
 * Small bounded cache for fully generated Gemini audio.
 *
 * The caller must provide audio only after the provider has completed the
 * utterance. A cache entry is published by renaming a synced temporary file,
 * so interrupted streams are never visible as hits.
 */
internal class GeminiAudioFileCache(
    private val root: File,
    private val maxBytes: Long = DEFAULT_MAX_BYTES
) {
    init {
        require(maxBytes > 0) { "Cache size limit must be positive" }
    }

    @Synchronized
    fun find(identity: GeminiAudioCacheIdentity): File? {
        val file = entryFile(identity)
        if (!file.isFile || file.length() <= 0L) return null
        file.setLastModified(System.currentTimeMillis())
        return file
    }

    @Synchronized
    @Throws(IOException::class)
    fun storeCompleted(
        identity: GeminiAudioCacheIdentity,
        writeAudio: (OutputStream) -> Unit
    ): File {
        ensureRoot()
        val target = entryFile(identity)
        // A unique temporary file prevents independent cache instances from
        // overwriting one another while the same utterance is being streamed.
        val temporary = File.createTempFile("${identity.cacheKey()}-", ".tmp", root)

        try {
            FileOutputStream(temporary).use { output ->
                writeAudio(output)
                output.flush()
                output.fd.sync()
            }

            if (!temporary.isFile || temporary.length() <= 0L) {
                throw IOException("Completed audio is empty")
            }
            if (temporary.length() > maxBytes) {
                throw IOException("Completed audio exceeds cache size limit")
            }

            if (target.exists() && !target.delete()) {
                throw IOException("Unable to replace old cache entry")
            }
            if (!temporary.renameTo(target)) {
                throw IOException("Unable to publish completed cache entry")
            }
            pruneOldEntries(target)
            return target
        } catch (failure: Throwable) {
            temporary.delete()
            throw failure
        }
    }

    @Synchronized
    fun clear() {
        if (!root.isDirectory) return
        root.listFiles()?.forEach { file ->
            if ((file.name.endsWith(".pcm") || file.name.endsWith(".tmp")) && file.isFile) {
                file.delete()
            }
        }
    }

    private fun entryFile(identity: GeminiAudioCacheIdentity): File =
        File(root, "${identity.cacheKey()}.pcm")

    private fun ensureRoot() {
        if (!root.exists() && !root.mkdirs()) {
            throw IOException("Unable to create audio cache directory")
        }
        if (!root.isDirectory) throw IOException("Audio cache path is not a directory")
    }

    private fun pruneOldEntries(keep: File) {
        val entries = root.listFiles { file ->
            file.isFile && file.name.endsWith(".pcm")
        }?.sortedBy { it.lastModified() } ?: return
        var total = entries.sumOf { it.length() }
        for (file in entries) {
            if (total <= maxBytes) break
            if (file == keep) continue
            val size = file.length()
            if (file.delete()) total -= size
        }
    }

    companion object {
        const val DEFAULT_MAX_BYTES = 64L * 1024L * 1024L
    }
}
