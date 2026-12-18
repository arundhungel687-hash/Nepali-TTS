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
 * Downloads and installs one official Sherpa-ONNX Nepali Piper model at a time.
 * Only the ONNX file, its JSON metadata, and tokens.txt are extracted.
 */
object NepaliModelInstaller {
    data class Model(
        val id: String,
        val archiveUrl: String,
        val archiveBytes: Long,
        val modelFile: String,
        val modelBytes: Long,
        val modelMd5: String
    )

    val CHITWAN = Model(
        "chitwan",
        "https://github.com/k2-fsa/sherpa-onnx/releases/download/tts-models/vits-piper-ne_NP-chitwan-medium.tar.bz2",
        67213467L,
        "ne_NP-chitwan-medium.onnx",
        63221984L,
        "be7be4a128aa3d0f12514dd31cd0742b"
    )
    val GOOGLE = Model(
        "google",
        "https://github.com/k2-fsa/sherpa-onnx/releases/download/tts-models/vits-piper-ne_NP-google-medium.tar.bz2",
        80242801L,
        "ne_NP-google-medium.onnx",
        76786611L,
        "f358cf460cf4aeff392666ef975cd458"
    )

    fun isInstalled(context: Context, model: Model): Boolean {
        val dir = File(context.filesDir, "voices/${model.id}")
        val onnx = File(dir, model.modelFile)
        val tokens = File(dir, "tokens.txt")
        val metadata = File(dir, model.modelFile + ".json")
        return onnx.isFile && onnx.length() == model.modelBytes &&
            md5(onnx) == model.modelMd5 && tokens.isFile && tokens.length() > 0 &&
            metadata.isFile && metadata.length() > 0
    }

    fun install(context: Context, model: Model, progress: (String) -> Unit) {
        if (isInstalled(context, model)) {
            progress("यो नेपाली आवाज पहिले नै स्थापना भएको छ")
            return
        }
        val requiredBytes = model.archiveBytes + model.modelBytes + 20L * 1024L * 1024L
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
            progress("मोडेल फाइलहरू जाँच हुँदैछन्")
            extractRequiredFiles(archive, staging, model)
            val onnx = File(staging, model.modelFile)
            val tokens = File(staging, "tokens.txt")
            val metadata = File(staging, model.modelFile + ".json")
            check(onnx.isFile) { "ONNX मोडेल फाइल भेटिएन" }
            val actualModelBytes = onnx.length()
            val actualModelMd5 = md5(onnx)
            check(actualModelBytes == model.modelBytes) {
                "ONNX आकार मिलेन। प्राप्त: " + actualModelBytes +
                    " bytes, अपेक्षित: " + model.modelBytes +
                    " bytes। MD5: " + actualModelMd5
            }
            check(actualModelMd5 == model.modelMd5) {
                "ONNX checksum मिलेन। प्राप्त MD5: " + actualModelMd5
            }
            check(tokens.isFile && tokens.length() > 0) { "tokens.txt फाइल भेटिएन" }
            check(metadata.isFile && metadata.length() > 0) { "मोडेल metadata भेटिएन" }

            progress("मोडेल फोनमा सुरक्षित हुँदैछ")
            val target = File(root, model.id)
            val backup = File(root, "${model.id}.previous")
            deleteRecursively(backup)
            val hadPrevious = target.exists()
            if (hadPrevious) {
                check(target.renameTo(backup)) { "पुरानो आवाज सुरक्षित गर्न सकिएन" }
            }
            val installed = staging.renameTo(target)
            if (!installed) {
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
                        val name = entry.name.substringAfterLast('/')
                        val outputName = when (name) {
                            model.modelFile -> { foundModel = true; model.modelFile }
                            "tokens.txt" -> { foundTokens = true; "tokens.txt" }
                            model.modelFile + ".json" -> { foundMetadata = true; model.modelFile + ".json" }
                            else -> null
                        } ?: continue
                        val output = File(destination, outputName)
                        FileOutputStream(output).use { stream ->
                            // Copy only this TAR entry. copyTo() would continue
                            // through later entries and corrupt the extracted ONNX file.
                            var remaining = entry.size
                            val buffer = ByteArray(64 * 1024)
                            while (remaining > 0L) {
                                val count = tar.read(buffer, 0, minOf(buffer.size.toLong(), remaining).toInt())
                                if (count < 0) {
                                    throw java.io.IOException("Archive entry अपूरो छ: " + outputName)
                                }
                                stream.write(buffer, 0, count)
                                remaining -= count.toLong()
                            }
                            stream.fd.sync()
                        }
                    }
                }
            }
        }
        check(foundModel && foundTokens && foundMetadata) { "आवश्यक मोडेल फाइलहरू archive मा भेटिएनन्" }
    }

    private fun md5(file: File): String {
        val digest = MessageDigest.getInstance("MD5")
        FileInputStream(file).use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                digest.update(buffer, 0, count)
            }
        }
        return digest.digest().joinToString("") { (it.toInt() and 0xff).toString(16).padStart(2, '0') }
    }

    private fun deleteRecursively(file: File) {
        if (file.isDirectory) file.listFiles()?.forEach { deleteRecursively(it) }
        file.delete()
    }
}
