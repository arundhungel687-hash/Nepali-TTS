package com.nepalitts.app

import android.content.Context
import android.os.StatFs
import org.apache.commons.compress.compressors.bzip2.BZip2CompressorInputStream
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * Downloads official Sherpa-ONNX Nepali Piper archives.
 * The archive SHA-256 authenticates the exact upstream package. We deliberately
 * do not pin ONNX sizes/MD5 values copied from a different Piper conversion.
 */
object NepaliModelInstaller {
    data class Model(
        val id: String,
        val archiveUrl: String,
        val archiveBytes: Long,
        val archiveSha256: String,
        val modelFile: String,
        val requiresEspeakData: Boolean = false,
        val requiresMetadata: Boolean = true
    )

    val CHITWAN = Model(
        "chitwan",
        "https://github.com/k2-fsa/sherpa-onnx/releases/download/tts-models/vits-piper-ne_NP-chitwan-medium.tar.bz2",
        67213467L,
        "65fa157c090844bbe5b38c1c3e4321535f569fdbb526c08aaa2ad22c09d51279",
        "ne_NP-chitwan-medium.onnx"
    )
    val GOOGLE = Model(
        "google",
        "https://github.com/k2-fsa/sherpa-onnx/releases/download/tts-models/vits-piper-ne_NP-google-medium.tar.bz2",
        80242801L,
        "73c1e093451867779ec2b55cc3666de2db058019a2e7760e8c8f294a42caca2a",
        "ne_NP-google-medium.onnx"
    )

    val SETO_BAGH = Model(
        "seto-bagh",
        "https://github.com/arundhungel687-hash/Nepali-TTS/releases/download/seto-bagh-model-v1/Seto-Bagh-Sherpa-ONNX.tar.bz2",
        80424929L,
        "4991ebe1ee4e089c04a82c06028bcfc44e70378c46ab93a96745cb9caa772461",
        "ne-seto_bagh-medium.onnx",
        requiresEspeakData = true,
        requiresMetadata = false
    )

    private val markerName = ".verified_archive_sha256"

    fun isInstalled(context: Context, model: Model): Boolean {
        val dir = File(context.filesDir, "voices/${model.id}")
        val onnx = File(dir, model.modelFile)
        val tokens = File(dir, "tokens.txt")
        val metadata = File(dir, model.modelFile + ".json")
        val marker = File(dir, markerName)
        // A damaged or unreadable marker must make the model unavailable,
        // not crash Android's TTS voice discovery or TalkBack startup.
        val archiveVerified = runCatching {
            marker.isFile && marker.readText().trim() == model.archiveSha256
        }.getOrDefault(false)
        return archiveVerified &&
            onnx.isFile && onnx.length() > 0L &&
            tokens.isFile && tokens.length() > 0L &&
            (!model.requiresMetadata || (metadata.isFile && metadata.length() > 0L)) &&
            (!model.requiresEspeakData || File(dir, "espeak-ng-data/phondata").isFile)
    }

    fun install(context: Context, model: Model, progress: (String) -> Unit) {
        if (isInstalled(context, model)) {
            progress("यो नेपाली आवाज पहिले नै स्थापना भएको छ")
            return
        }
        val requiredBytes = model.archiveBytes * 2L + 20L * 1024L * 1024L
        val availableBytes = StatFs(context.filesDir.absolutePath).availableBytes
        check(availableBytes >= requiredBytes) {
            "यो आवाज स्थापना गर्न कम्तीमा " + (requiredBytes / (1024 * 1024)) + " MB खाली ठाउँ चाहिन्छ"
        }

        val root = File(context.filesDir, "voices")
        check(root.exists() || root.mkdirs()) { "फोनको भण्डारणमा voice folder बनाउन सकिएन" }
        val work = File(context.cacheDir, "nepali-model-${model.id}")
        deleteRecursively(work)
        check(work.mkdirs()) { "अस्थायी folder बनाउन सकिएन" }
        val archive = File(work, "model.tar.bz2")
        val staging = File(work, "extracted")
        check(staging.mkdirs()) { "मोडेल निकाल्ने folder बनाउन सकिएन" }

        try {
            progress("डाउनलोड सुरु हुँदैछ")
            download(model, archive, progress)
            progress("डाउनलोडको सुरक्षा जाँच हुँदैछ")
            val actualArchiveHash = sha256(archive)
            check(actualArchiveHash == model.archiveSha256) {
                "डाउनलोड गरिएको मोडेलको SHA-256 मिलेन। फाइल बिग्रिएको वा फरक छ।"
            }

            progress("मोडेल फाइलहरू निकालिँदै र जाँचिँदैछन्")
            extractRequiredFiles(archive, staging, model)
            val onnx = File(staging, model.modelFile)
            val tokens = File(staging, "tokens.txt")
            val metadata = File(staging, model.modelFile + ".json")
            check(onnx.isFile && onnx.length() > 0L) { "ONNX मोडेल फाइल खाली वा अनुपस्थित छ" }
            check(tokens.isFile && tokens.length() > 0L) { "tokens.txt फाइल भेटिएन" }
            if (model.requiresMetadata) check(metadata.isFile && metadata.length() > 0L) { "मोडेल metadata भेटिएन" }
            if (model.requiresEspeakData) check(File(staging, "espeak-ng-data/phondata").isFile) {
                "Seto Bagh का लागि eSpeak डाटा अपूरो छ"
            }
            File(staging, markerName).writeText(model.archiveSha256)

            progress("मोडेल फोनमा सुरक्षित हुँदैछ")
            val target = File(root, model.id)
            val backup = File(root, "${model.id}.previous")
            deleteRecursively(backup)
            val hadPrevious = target.exists()
            if (hadPrevious) {
                check(target.renameTo(backup)) { "पुरानो आवाज सुरक्षित गर्न सकिएन" }
            }
            if (!staging.renameTo(target)) {
                if (hadPrevious) backup.renameTo(target)
                error("मोडेललाई स्थायी भण्डारणमा सार्न सकिएन")
            }
            try {
                check(isInstalled(context, model)) { "स्थापना जाँच सफल भएन" }
            } catch (error: Throwable) {
                deleteRecursively(target)
                if (hadPrevious) backup.renameTo(target)
                throw error
            }
            deleteRecursively(backup)
            progress("स्थापना सफल भयो")
        } finally {
            deleteRecursively(work)
        }
    }

    private fun download(model: Model, destination: File, progress: (String) -> Unit) {
        var lastError: Throwable? = null
        for (attempt in 1..3) {
            destination.delete()
            try {
                downloadOnce(model, destination, progress)
                return
            } catch (error: Throwable) {
                lastError = error
                destination.delete()
                if (attempt == 3) break
                progress("डाउनलोडमा समस्या आयो। " + (attempt + 1) + " औँ पटक पुनः प्रयास हुँदैछ।")
                try {
                    Thread.sleep(1500L * attempt)
                } catch (interrupted: InterruptedException) {
                    Thread.currentThread().interrupt()
                    throw IllegalStateException("डाउनलोड रोकियो", interrupted)
                }
            }
        }
        throw IllegalStateException(
            "तीन पटक प्रयास गर्दा पनि आवाज डाउनलोड भएन। इन्टरनेट जडान जाँचेर फेरि प्रयास गर्नुहोस्।",
            lastError
        )
    }

    private fun downloadOnce(model: Model, destination: File, progress: (String) -> Unit) {
        val connection = (URL(model.archiveUrl).openConnection() as HttpURLConnection).apply {
            connectTimeout = 45000
            readTimeout = 120000
            instanceFollowRedirects = true
            requestMethod = "GET"
            setRequestProperty("User-Agent", "NepaliTTS-Android")
        }
        try {
            val code = connection.responseCode
            if (code !in 200..299) {
                if (code == 408 || code == 429 || code >= 500) {
                    throw java.io.IOException("मोडेल डाउनलोड गर्दा अस्थायी HTTP त्रुटि: " + code)
                }
                throw IllegalStateException("मोडेल डाउनलोड गर्दा HTTP त्रुटि: " + code)
            }
            val declared = connection.contentLength.toLong()
            if (declared > 0 && declared != model.archiveBytes) {
                throw java.io.IOException("डाउनलोड फाइलको आकार अपेक्षाभन्दा फरक छ")
            }
            connection.inputStream.use { input ->
                FileOutputStream(destination).use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var total = 0L
                    var lastPercent = -1
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        total += count
                        check(total <= model.archiveBytes) { "डाउनलोड फाइल अपेक्षाभन्दा ठूलो भयो" }
                        output.write(buffer, 0, count)
                        val percent = (total * 100 / model.archiveBytes).toInt()
                        if (percent != lastPercent) {
                            lastPercent = percent
                            progress("डाउनलोड हुँदैछ: " + percent + " प्रतिशत")
                        }
                    }
                    output.fd.sync()
                    if (total != model.archiveBytes) {
                        throw java.io.IOException("डाउनलोड अपूरो भयो")
                    }
                }
            }
        } finally {
            connection.disconnect()
        }
    }

    private fun extractRequiredFiles(archive: File, destination: File, model: Model) {
        var foundModel = false
        var foundTokens = false
        var foundMetadata = false
        FileInputStream(archive).use { fileInput ->
            BZip2CompressorInputStream(BufferedInputStream(fileInput)).use { bz ->
                TarArchiveInputStream(bz).use { tar ->
                    while (true) {
                        val entry = tar.nextTarEntry ?: break
                        if (!entry.isFile) continue
                        val normalizedEntry = entry.name.removePrefix("./")
                        if (model.requiresEspeakData && normalizedEntry.startsWith("espeak-ng-data/")) {
                            val relative = normalizedEntry.removePrefix("espeak-ng-data/")
                            if (relative.isNotBlank()) {
                                val output = File(destination, "espeak-ng-data/$relative")
                                val rootPath = destination.canonicalPath + File.separator
                                check(output.canonicalPath.startsWith(rootPath)) { "Archive मा असुरक्षित path भेटियो" }
                                output.parentFile?.mkdirs()
                                FileOutputStream(output).use { stream ->
                                    var remaining = entry.size
                                    val buffer = ByteArray(64 * 1024)
                                    while (remaining > 0L) {
                                        val count = tar.read(buffer, 0, minOf(buffer.size.toLong(), remaining).toInt())
                                        if (count < 0) throw java.io.IOException("eSpeak archive entry अपूरो छ")
                                        stream.write(buffer, 0, count)
                                        remaining -= count.toLong()
                                    }
                                    stream.fd.sync()
                                }
                            }
                            continue
                        }
                        val name = normalizedEntry.substringAfterLast('/')
                        val outputName = when (name) {
                            model.modelFile -> { foundModel = true; model.modelFile }
                            "tokens.txt" -> { foundTokens = true; "tokens.txt" }
                            model.modelFile + ".json" -> {
                                foundMetadata = true
                                model.modelFile + ".json"
                            }
                            else -> null
                        } ?: continue

                        val output = File(destination, outputName)
                        var copied = 0L
                        FileOutputStream(output).use { stream ->
                            var remaining = entry.size
                            val buffer = ByteArray(64 * 1024)
                            while (remaining > 0L) {
                                val count = tar.read(buffer, 0, minOf(buffer.size.toLong(), remaining).toInt())
                                if (count < 0) {
                                    throw java.io.IOException("Archive entry अपूरो छ: " + outputName)
                                }
                                stream.write(buffer, 0, count)
                                remaining -= count.toLong()
                                copied += count.toLong()
                            }
                            stream.fd.sync()
                        }
                        check(copied == entry.size && output.length() == entry.size) {
                            "निकालिएको फाइलको आकार archive सँग मिलेन: " + outputName
                        }
                    }
                }
            }
        }
        check(foundModel && foundTokens && (!model.requiresMetadata || foundMetadata)) {
            "आवश्यक मोडेल फाइलहरू archive मा भेटिएनन्"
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
        file.delete()
    }
}
