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
import java.text.Normalizer

/** Canonicalize equivalent Unicode spellings without changing the intended text. */
internal fun normalizeNepaliText(text: String): String =
    Normalizer.normalize(text, Normalizer.Form.NFC)

/**
 * Process-wide, file-backed Sherpa runtime. Models are deliberately kept out
 * of the APK; the companion app's model installer places them under filesDir.
 */
internal object NepaliTtsEngine {
    private val lock = Any()
    @Volatile private var context: Context? = null
    private val engines = mutableMapOf<String, OfflineTts>()
    private var phonemizerReady = false
    @Volatile private var selectedVoiceValue: String = VOICE_CHITWAN
    @Volatile private var googleSpeakerIdValue: Int = 0
    @Volatile private var setoBaghSpeakerIdValue: Int = 0

    /** Persist voice selection so Android/TalkBack engine restarts keep the user's choice. */
    var selectedVoice: String
        get() = selectedVoiceValue
        set(value) {
            if (value !in setOf(VOICE_CHITWAN, VOICE_GOOGLE, VOICE_KALA_BARSHA, VOICE_KALA_KALA)) return
            selectedVoiceValue = value
            context?.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
                ?.edit()?.putString(KEY_SELECTED_VOICE, value)?.apply()
        }

    /** Google model speaker IDs are zero-based; persist the selected female voice variant. */
    var googleSpeakerId: Int
        get() = googleSpeakerIdValue
        set(value) {
            val safeValue = value.coerceIn(0, 17)
            googleSpeakerIdValue = safeValue
            context?.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
                ?.edit()?.putInt(KEY_GOOGLE_SPEAKER, safeValue)?.apply()
        }

    const val VOICE_CHITWAN = "chitwan"
    const val VOICE_GOOGLE = "google"
    const val VOICE_KALA_BARSHA = "kala-barsha"
    const val VOICE_KALA_KALA = "kala-kala"
    const val VOICE_SETO_BAGH = "seto-bagh"

    /** Seto Bagh has 18 speaker IDs, persisted independently of the model choice. */
    var setoBaghSpeakerId: Int
        get() = setoBaghSpeakerIdValue
        set(value) {
            val safeValue = value.coerceIn(0, 17)
            setoBaghSpeakerIdValue = safeValue
            context?.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
                ?.edit()?.putInt(KEY_SETO_BAGH_SPEAKER, safeValue)?.apply()
        }

    fun initialize(appContext: Context) = synchronized(lock) {
        if (context == null) {
            context = appContext.applicationContext
            val preferences = context!!.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
            selectedVoiceValue = preferences.getString(KEY_SELECTED_VOICE, VOICE_CHITWAN)
                ?.takeIf { it in setOf(VOICE_CHITWAN, VOICE_GOOGLE, VOICE_KALA_BARSHA, VOICE_KALA_KALA) }
                ?: VOICE_CHITWAN
            googleSpeakerIdValue = preferences.getInt(KEY_GOOGLE_SPEAKER, 0).coerceIn(0, 17)
            setoBaghSpeakerIdValue = preferences.getInt(KEY_SETO_BAGH_SPEAKER, 0).coerceIn(0, 17)
        }
    }

    /** Load the native Piper frontend only when a Piper voice actually needs it. */
    private fun ensurePhonemizerReady() = synchronized(lock) {
        check(context != null) { "Nepali TTS engine preferences are not initialized" }
        if (!phonemizerReady) {
            piperPhonemizeInitialize(context!!)
            phonemizerReady = true
        }
    }

    fun isAvailable(appContext: Context, model: String): Boolean {
        // Use the same authenticated-install check as the installer and Android
        // voice-data checker. A partial or old unverified model must not be
        // advertised to Android/TalkBack as an available voice.
        return when (model) {
            VOICE_CHITWAN -> NepaliModelInstaller.isInstalled(
                appContext, NepaliModelInstaller.CHITWAN
            )
            VOICE_GOOGLE -> NepaliModelInstaller.isInstalled(
                appContext, NepaliModelInstaller.GOOGLE
            )
            VOICE_SETO_BAGH -> NepaliModelInstaller.isInstalled(
                appContext, NepaliModelInstaller.SETO_BAGH
            )
            VOICE_KALA_BARSHA, VOICE_KALA_KALA -> KalaModelInstaller.isInstalled(appContext)
            else -> false
        }
    }

    fun get(model: String): OfflineTts = synchronized(lock) {
        engines[model]?.let { return@synchronized it }
        val base = File(context!!.filesDir, "voices/$model")
        val onnxName = when (model) {
            VOICE_CHITWAN -> "ne_NP-chitwan-medium.onnx"
            VOICE_GOOGLE -> "ne_NP-google-medium.onnx"
            VOICE_SETO_BAGH -> "ne-seto_bagh-medium.onnx"
            else -> error("Unknown Nepali voice model: $model")
        }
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
                    tokens = tokens.absolutePath,
                    dataDir = if (model == VOICE_SETO_BAGH) File(base, "espeak-ng-data").absolutePath else ""
                ),
                numThreads = 2,
                provider = "cpu"
            )
        )
        OfflineTts(assetManager = null, config = config).also { engines[model] = it }
    }

    fun phonemes(engine: OfflineTts, text: String): Array<IntArray> {
        ensurePhonemizerReady()
        // Piper's model locale is ne_NP, but its eSpeak phonemizer voice key
        // is the language family code "ne" (from the model JSON: espeak.voice).
        val language = "ne"

        // Normalize canonically equivalent Unicode sequences before phonemizing.
        // NFC preserves the user's words and punctuation while making equivalent
        // Devanagari input sequences consistent for the Nepali phonemizer.
        val normalizedText = normalizeNepaliText(text)
        val result = piperPhonemizeText(normalizedText, language)
            ?: error("Piper Nepali phonemizer failed for language $language")
        return try {
            // Piper may emit empty trailing sentences (for example after punctuation).
            // Sherpa's phoneme-codepoint API requires each supplied sentence to be non-empty.
            val sentences = Array(result.numSentences) { index -> result.getPhonemes(index) }
                .filter { it.isNotEmpty() }
                .toTypedArray()
            check(sentences.isNotEmpty()) { "Piper ले नेपाली पाठका phoneme उत्पादन गरेन" }
            sentences
        } finally {
            result.close()
        }
    }

    fun release() = synchronized(lock) {
        engines.values.forEach { runCatching { it.free() } }
        engines.clear()
    }

    private const val PREFERENCES = "nepali_tts_preferences"
    private const val KEY_SELECTED_VOICE = "selected_voice"
    private const val KEY_GOOGLE_SPEAKER = "google_speaker_id"
    private const val KEY_SETO_BAGH_SPEAKER = "seto_bagh_speaker_id"

    private fun findFile(root: File, name: String): File? {
        if (!root.exists()) return null
        return root.walkTopDown().firstOrNull { it.isFile && it.name == name }
    }
}
