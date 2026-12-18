package com.nepalitts.app

import android.content.Context
import com.github.csukuangfj.piper.phonemize.piperPhonemizeInitialize
import com.github.csukuangfj.piper.phonemize.piperPhonemizeText
import com.k2fsa.sherpa.onnx.OfflineTts
import com.k2fsa.sherpa.onnx.OfflineTtsConfig
import com.k2fsa.sherpa.onnx.OfflineTtsModelConfig
import com.k2fsa.sherpa.onnx.OfflineTtsVitsModelConfig
import com.k2fsa.sherpa.onnx.GenerationConfig
import java.io.File

/**
 * Process-wide, file-backed Sherpa runtime. Models are deliberately kept out
 * of the APK; the companion app's model installer places them under filesDir.
 */
internal object NepaliTtsEngine {
    private val lock = Any()
    private var context: Context? = null
    private val engines = mutableMapOf<String, OfflineTts>()
    private var phonemizerReady = false
    @Volatile var selectedVoice: String = VOICE_CHITWAN
    @Volatile var googleSpeakerId: Int = 0

    const val VOICE_CHITWAN = "chitwan"
    const val VOICE_GOOGLE = "google"

    fun initialize(appContext: Context) = synchronized(lock) {
        if (context == null) context = appContext.applicationContext
        if (!phonemizerReady) {
            piperPhonemizeInitialize(context!!)
            phonemizerReady = true
        }
    }

    fun isAvailable(appContext: Context, model: String): Boolean {
        val base = File(appContext.filesDir, "voices/$model")
        val onnxName = if (model == VOICE_CHITWAN)
            "ne_NP-chitwan-medium.onnx" else "ne_NP-google-medium.onnx"
        val onnx = findFile(base, onnxName)
        val tokens = findFile(base, "tokens.txt")
        val metadata = findFile(base, "$onnxName.json")
        return onnx?.isFile == true && onnx.length() > 0 &&
            tokens?.isFile == true && tokens.length() > 0 &&
            metadata?.isFile == true && metadata.length() > 0
    }

    fun get(model: String): OfflineTts = synchronized(lock) {
        engines[model]?.let { return@synchronized it }
        val base = File(context!!.filesDir, "voices/$model")
        val onnxName = if (model == VOICE_CHITWAN)
            "ne_NP-chitwan-medium.onnx" else "ne_NP-google-medium.onnx"
        val onnx = findFile(base, onnxName)
            ?: error("Nepali voice model is not installed: $model")
        val tokens = findFile(base, "tokens.txt")
            ?: error("Nepali voice tokens are missing: $model")
        val modelDir = onnx.parentFile ?: error("Invalid model directory")
        require(tokens.parentFile == modelDir) { "Model and tokens must be in the same directory" }

        val config = OfflineTtsConfig(
            model = OfflineTtsModelConfig(
                vits = OfflineTtsVitsModelConfig(
                    model = onnx.absolutePath,
                    tokens = tokens.absolutePath
                ),
                numThreads = 2,
                provider = "cpu"
            )
        )
        OfflineTts(assetManager = null, config = config).also { engines[model] = it }
    }

    fun phonemes(engine: OfflineTts, text: String): Array<IntArray> {
        // Piper's model locale is ne_NP, but its eSpeak phonemizer voice key
        // is the language family code "ne" (from the model JSON: espeak.voice).
        val language = "ne"
        val result = piperPhonemizeText(text, language)
            ?: error("Piper Nepali phonemizer failed for language $language")
        return try {
            Array(result.numSentences) { index -> result.getPhonemes(index) }
        } finally {
            result.close()
        }
    }

    fun release() = synchronized(lock) {
        engines.values.forEach { runCatching { it.free() } }
        engines.clear()
    }

    private fun findFile(root: File, name: String): File? {
        if (!root.exists()) return null
        return root.walkTopDown().firstOrNull { it.isFile && it.name == name }
    }
}
