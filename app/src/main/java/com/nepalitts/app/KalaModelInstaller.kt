package com.nepalitts.app

import android.content.Context
import android.os.StatFs
import com.google.gson.JsonParser
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * Downloads the pinned Kala checkpoint into app-private storage.
 *
 * This class only installs and authenticates model data. It does not expose
 * Kala as an Android voice; runtime/API compatibility and service integration
 * must pass their own tests first.
 */
internal object KalaModelInstaller {
    const val MODEL_ID = "kala-v0.4"
    const val SAMPLE_RATE = 22050
    const val MODEL_BYTES = 77746361L
    const val MODEL_SHA256 = "5d626c9d7ba850b9943e988f4db2575037290049f3ed5628efa45fd9d2762bfb"
    const val LEXICON_BYTES = 7040134L
    const val LEXICON_GIT_BLOB_SHA1 = "7409799507dbc890ab2c05f594a47059c18af9de"

    private const val REVISION = "122b8a18de9ca931fb3304a1e36477d3c0d607c9"
    const val MODEL_FILE = "real_nepali_v04.sid_prosody.fp32.onnx"
    const val CONFIG_FILE = "config.json"
    const val LEXICON_FILE = "candidates_lexicon.tsv"
    private const val FRONTEND_REVISION = "b7395f282b74ee50ef24a93fa6a87778cf8f6226"
    private const val MARKER_FILE = ".verified_model_sha256"
    private const val MODEL_URL =
        "https://huggingface.co/ampixa/kalaTTS/resolve/$REVISION/$MODEL_FILE"
    private const val CONFIG_URL =
        "https://huggingface.co/ampixa/kalaTTS/resolve/$REVISION/$CONFIG_FILE"
    private const val LEXICON_URL =
        "https://raw.githubusercontent.com/Ampixa/nepa-newa-text-frontend/$FRONTEND_REVISION/data/frontend/$LEXICON_FILE"

    fun modelDirectory(context: Context): File =
        File(context.filesDir, "voices/$MODEL_ID")

    // The installer writes this marker only after checking the model SHA-256,
    // config and lexicon, then atomically renames the verified directory into
    // app-private storage. Android may query onGetVoices() during TalkBack startup;
    // never re-hash 77 MB or re-parse 7 MB of lexicon on that latency-sensitive path.
    // File sizes + the install marker are a cheap startup check. Full cryptographic
    // verification is still performed before the marker is written during install.
    @Volatile private var verifiedInstallKey: String? = null
    private val verificationLock = Any()

    fun isInstalled(context: Context): Boolean {
        val directory = modelDirectory(context)
        val model = File(directory, MODEL_FILE)
        val config = File(directory, CONFIG_FILE)
        val marker = File(directory, MARKER_FILE)
        val lexicon = File(directory, LEXICON_FILE)
        return runCatching {
            if (!model.isFile || model.length() != MODEL_BYTES ||
                !config.isFile || !marker.isFile || !lexicon.isFile ||
                lexicon.length() != LEXICON_BYTES
            ) return@runCatching false

            val markerText = marker.readText().trim()
            if (markerText != MODEL_SHA256) return@runCatching false
            val key = listOf(
                directory.absolutePath,
                model.length(), model.lastModified(),
                config.length(), config.lastModified(),
                marker.length(), marker.lastModified(),
                lexicon.length(), lexicon.lastModified(),
                markerText
            ).joinToString("|")

            if (verifiedInstallKey == key) return@runCatching true
            synchronized(verificationLock) {
                if (verifiedInstallKey == key) return@synchronized true
                // The atomic marker certifies that expensive checks already passed
                // at install time. Only the small config is revalidated on cold start.
                val valid = validateConfigText(config.readText())
                verifiedInstallKey = if (valid) key else null
                valid
            }
        }.getOrDefault(false)
    }

    /**
     * Synchronous like the existing model installer; call from a worker thread.
     * A fully verified existing install is left untouched.
     */
    fun install(context: Context, progress: (String) -> Unit) {
        if (isInstalled(context)) {
            progress("Kala आवाज पहिले नै सुरक्षित रूपमा स्थापना भएको छ")
            return
        }

        val requiredBytes = MODEL_BYTES * 2L + LEXICON_BYTES + 32L * 1024L * 1024L
        val availableBytes = StatFs(context.filesDir.absolutePath).availableBytes
        check(availableBytes >= requiredBytes) {
            "Kala आवाज स्थापना गर्न कम्तीमा " +
                (requiredBytes / (1024L * 1024L)) + " MB खाली ठाउँ चाहिन्छ"
        }

        val voices = File(context.filesDir, "voices")
        check(voices.isDirectory || voices.mkdirs()) {
            "फोनको भण्डारणमा voices folder बनाउन सकिएन"
        }

        val staging = File(voices, ".$MODEL_ID-installing")
        val target = modelDirectory(context)
        val backup = File(voices, ".$MODEL_ID-backup")
        deleteRecursively(staging)
        deleteRecursively(backup)
        check(staging.mkdirs()) { "Kala को अस्थायी folder बनाउन सकिएन" }

        try {
            progress("Kala को नेपाली आवाज मोडेल डाउनलोड हुँदैछ")
            val model = File(staging, MODEL_FILE)
            download(MODEL_URL, model) { received, total ->
                val percent = if (total > 0L) (received * 100L / total).toInt() else -1
                progress(if (percent >= 0) "Kala मोडेल डाउनलोड: $percent%" else "Kala मोडेल डाउनलोड हुँदैछ")
            }

            progress("Kala मोडेलको सुरक्षा जाँच हुँदैछ")
            check(model.length() == MODEL_BYTES) {
                "Kala मोडेलको आकार मिलेन: ${model.length()} bytes"
            }
            check(sha256(model) == MODEL_SHA256) {
                "Kala मोडेलको SHA-256 मिलेन; फाइल सुरक्षित छैन"
            }

            progress("Kala को नेपाली token तालिका डाउनलोड हुँदैछ")
            val config = File(staging, CONFIG_FILE)
            download(CONFIG_URL, config) { _, _ -> }
            check(validateConfigText(config.readText())) {
                "Kala को config.json अपेक्षित checkpoint सँग मेल खाएन"
            }

            progress("नेपाली उच्चारण शब्दकोश डाउनलोड हुँदैछ")
            val lexicon = File(staging, LEXICON_FILE)
            download(LEXICON_URL, lexicon) { received, total ->
                val percent = if (total > 0L) (received * 100L / total).toInt() else -1
                progress(if (percent >= 0) "नेपाली शब्दकोश डाउनलोड: $percent%" else "नेपाली शब्दकोश डाउनलोड हुँदैछ")
            }
            check(isValidLexicon(lexicon)) {
                "नेपाली शब्दकोशको आकार, संस्करण वा सामग्री प्रमाणीकरण भएन"
            }

            File(staging, MARKER_FILE).writeText(MODEL_SHA256)
            check(isVerifiedDirectory(staging)) {
                "Kala स्थापना अन्तिम सुरक्षा जाँचमा सफल भएन"
            }

            // Replace atomically where possible, retaining rollback if rename fails.
            if (target.exists()) {
                check(target.renameTo(backup)) {
                    "पुरानो अपूरो Kala folder सुरक्षित रूपमा सार्न सकिएन"
                }
            }
            if (!staging.renameTo(target)) {
                if (backup.exists()) backup.renameTo(target)
                error("नयाँ Kala मोडेल स्थापना गर्न सकिएन")
            }
            deleteRecursively(backup)
            progress("Kala मोडेलका फाइल सुरक्षित भए; आवाज इन्जिन तयार हुँदैछ")
        } catch (error: Throwable) {
            deleteRecursively(staging)
            if (!target.exists() && backup.exists()) backup.renameTo(target)
            throw error
        }
    }

    internal fun validateConfigText(json: String): Boolean {
        return runCatching {
            val config = JsonParser.parseString(json).asJsonObject
            require(config.getAsJsonObject("audio").get("sample_rate").asInt == SAMPLE_RATE)
            require(config.get("num_symbols").asInt == 173)
            require(config.get("num_speakers").asInt == 6)
            val vocabulary = KalaTokenEncoder.vocabularyFromConfig(json)
            val knownWord = KalaTokenEncoder.encode(
                listOf("ch", "aa", "r"),
                vocabulary.phonemeIdMap,
                vocabulary.numSymbols
            )
            require(knownWord == listOf(1L, 98L, 10L, 61L, 2L))
            val speakers = config.getAsJsonObject("speaker_id_map")
            require(speakers.get("barsha").asInt == 1)
            require(speakers.get("kala").asInt == 2)
            for (token in listOf("<period>", "<question>", "<exclaim>", "<comma>")) {
                require(vocabulary.phonemeIdMap.containsKey(token))
            }
            true
        }.getOrDefault(false)
    }

    private fun isVerifiedDirectory(directory: File): Boolean {
        val model = File(directory, MODEL_FILE)
        val config = File(directory, CONFIG_FILE)
        val marker = File(directory, MARKER_FILE)
        val lexicon = File(directory, LEXICON_FILE)
        return model.isFile &&
            model.length() == MODEL_BYTES &&
            config.isFile &&
            marker.isFile &&
            marker.readText().trim() == MODEL_SHA256 &&
            validateConfigText(config.readText()) &&
            isValidLexicon(lexicon)
    }


    private fun isValidLexicon(file: File): Boolean = runCatching {
        require(file.isFile && file.length() == LEXICON_BYTES)
        require(gitBlobSha1(file) == LEXICON_GIT_BLOB_SHA1)
        KalaLexicon.load(file)
        true
    }.getOrDefault(false)

    /** Verify the exact immutable Git blob, including Git's "blob size\\0" prefix. */
    private fun gitBlobSha1(file: File): String {
        val digest = MessageDigest.getInstance("SHA-1")
        digest.update("blob ${file.length()}\u0000".toByteArray(Charsets.UTF_8))
        FileInputStream(file).use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                digest.update(buffer, 0, count)
            }
        }
        return digest.digest().joinToString("") {
            (it.toInt() and 0xff).toString(16).padStart(2, '0')
        }
    }

    private fun download(
        address: String,
        destination: File,
        progress: (received: Long, total: Long) -> Unit
    ) {
        val connection = (URL(address).openConnection() as HttpURLConnection).apply {
            connectTimeout = 20000
            readTimeout = 30000
            instanceFollowRedirects = true
            requestMethod = "GET"
        }
        try {
            connection.connect()
            check(connection.responseCode in 200..299) {
                "डाउनलोड सर्भरले HTTP ${connection.responseCode} त्रुटि दियो"
            }
            val total = connection.contentLengthLong
            BufferedInputStream(connection.inputStream).use { input ->
                BufferedOutputStream(FileOutputStream(destination)).use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var received = 0L
                    var lastReport = 0L
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        output.write(buffer, 0, count)
                        received += count.toLong()
                        if (received - lastReport >= 1024L * 1024L) {
                            progress(received, total)
                            lastReport = received
                        }
                    }
                    output.flush()
                    progress(received, total)
                }
            }
            FileOutputStream(destination, true).use { it.fd.sync() }
        } finally {
            connection.disconnect()
        }
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        FileInputStream(file).use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                digest.update(buffer, 0, count)
            }
        }
        return digest.digest().joinToString("") {
            (it.toInt() and 0xff).toString(16).padStart(2, '0')
        }
    }

    private fun deleteRecursively(file: File) {
        if (file.isDirectory) file.listFiles()?.forEach { deleteRecursively(it) }
        if (file.exists()) file.delete()
    }
}
