package com.nepalitts.app

import android.media.AudioFormat
import android.speech.tts.SynthesisCallback
import android.speech.tts.SynthesisRequest
import android.speech.tts.TextToSpeech
import android.speech.tts.TextToSpeechService
import android.speech.tts.Voice
import android.util.Log
import com.k2fsa.sherpa.onnx.GenerationConfig
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

/**
 * Android system TTS endpoint used by TalkBack and other Android apps.
 * Cancellation is request-scoped and checked between every PCM buffer.
 */
class NepaliTtsService : TextToSpeechService() {
    private val activeRequest = AtomicReference<AtomicBoolean?>(null)

    override fun onCreate() {
        super.onCreate()
        runCatching { NepaliTtsEngine.initialize(applicationContext) }
            .onFailure { Log.e(TAG, "TTS runtime initialization failed", it) }
    }

    override fun onIsLanguageAvailable(lang: String?, country: String?, variant: String?): Int {
        return if (lang.equals("ne", true) || lang.equals("nep", true)) {
            if (country.isNullOrBlank() || country.equals("NP", true)) TextToSpeech.LANG_COUNTRY_AVAILABLE
            else TextToSpeech.LANG_AVAILABLE
        } else TextToSpeech.LANG_NOT_SUPPORTED
    }

    override fun onLoadLanguage(lang: String?, country: String?, variant: String?): Int {
        val availability = onIsLanguageAvailable(lang, country, variant)
        if (availability == TextToSpeech.LANG_NOT_SUPPORTED) return availability
        return try {
            NepaliTtsEngine.initialize(applicationContext)
            if (resolveInstalledVoice() == null) return TextToSpeech.LANG_MISSING_DATA
            NepaliTtsEngine.get(NepaliTtsEngine.selectedVoice)
            saveLoadDiagnostic("success", "मोडेल लोड सफल भयो")
            Log.i(TAG, "Nepali voice loaded: ${NepaliTtsEngine.selectedVoice}")
            availability
        } catch (error: Throwable) {
            val detail = error.javaClass.simpleName + ": " + (error.message ?: "विवरण उपलब्ध छैन")
            saveLoadDiagnostic("failed", detail)
            Log.e(TAG, "Nepali voice failed to load", error)
            TextToSpeech.LANG_MISSING_DATA
        }
    }

    /**
     * Voice names are not plain BCP-47 locale tags: they include a model suffix
     * (for example ne-NP-chitwan). Resolve them explicitly so Android does not
     * reject setVoice() while the voice is visible in onGetVoices().
     */
    private fun modelForVoiceName(voiceName: String?): String? = when {
        voiceName == "ne-NP-chitwan" -> NepaliTtsEngine.VOICE_CHITWAN
        voiceName == "ne-NP-google" -> NepaliTtsEngine.VOICE_GOOGLE
        voiceName?.matches(Regex("ne-NP-seto-bagh-[0-9]{2}")) == true -> NepaliTtsEngine.VOICE_SETO_BAGH
        else -> null
    }

    private fun speakerForVoiceName(voiceName: String?): Int? =
        if (voiceName?.startsWith("ne-NP-seto-bagh-") == true)
            voiceName.substringAfterLast("-").toIntOrNull()?.takeIf { it in 0..17 }
        else null

    private fun setoBaghVoiceName(speaker: Int = NepaliTtsEngine.setoBaghSpeakerId): String =
        "ne-NP-seto-bagh-" + speaker.coerceIn(0, 17).toString().padStart(2, '0')

    override fun onIsValidVoiceName(voiceName: String?): Int {
        val model = modelForVoiceName(voiceName)
        return if (model != null && NepaliTtsEngine.isAvailable(this, model)) {
            TextToSpeech.SUCCESS
        } else {
            TextToSpeech.ERROR
        }
    }

    override fun onLoadVoice(voiceName: String?): Int {
        val model = modelForVoiceName(voiceName) ?: run {
            saveLoadDiagnostic("failed", "अज्ञात नेपाली आवाज: " + (voiceName ?: "null"))
            return TextToSpeech.ERROR
        }
        return try {
            NepaliTtsEngine.initialize(applicationContext)
            if (!NepaliTtsEngine.isAvailable(this, model)) {
                saveLoadDiagnostic("failed", "आवाज स्थापना भएको छैन: $model")
                return TextToSpeech.ERROR
            }
            NepaliTtsEngine.get(model)
            NepaliTtsEngine.selectedVoice = model
            speakerForVoiceName(voiceName)?.let { NepaliTtsEngine.setoBaghSpeakerId = it }
            saveLoadDiagnostic("success", "आवाज लोड सफल भयो: $voiceName")
            Log.i(TAG, "Nepali voice loaded by name: $voiceName")
            TextToSpeech.SUCCESS
        } catch (error: Throwable) {
            val detail = error.javaClass.simpleName + ": " + (error.message ?: "विवरण उपलब्ध छैन")
            saveLoadDiagnostic("failed", detail)
            Log.e(TAG, "Nepali voice load failed: $voiceName", error)
            TextToSpeech.ERROR
        }
    }

    override fun onGetLanguage(): Array<String> = arrayOf("ne", "NP", "")

    override fun onGetVoices(): List<Voice> {
        val installed = buildList {
            if (NepaliTtsEngine.isAvailable(this@NepaliTtsService, NepaliTtsEngine.VOICE_CHITWAN)) {
                add(Voice("ne-NP-chitwan", Locale("ne", "NP"), Voice.QUALITY_HIGH, Voice.LATENCY_NORMAL, false, emptySet()))
            }
            if (NepaliTtsEngine.isAvailable(this@NepaliTtsService, NepaliTtsEngine.VOICE_GOOGLE)) {
                add(Voice("ne-NP-google", Locale("ne", "NP"), Voice.QUALITY_HIGH, Voice.LATENCY_NORMAL, false, emptySet()))
            }
            if (NepaliTtsEngine.isAvailable(this@NepaliTtsService, NepaliTtsEngine.VOICE_SETO_BAGH)) {
                for (speaker in 0..17) {
                    add(Voice(setoBaghVoiceName(speaker), Locale("ne", "NP"), Voice.QUALITY_HIGH, Voice.LATENCY_NORMAL, false, emptySet()))
                }
            }
        }
        return installed
    }

    private fun resolveInstalledVoice(): String? {
        val selected = NepaliTtsEngine.selectedVoice
        if (NepaliTtsEngine.isAvailable(this, selected)) return selected
        val fallback = listOf(
            NepaliTtsEngine.VOICE_CHITWAN,
            NepaliTtsEngine.VOICE_GOOGLE,
            NepaliTtsEngine.VOICE_SETO_BAGH
        ).firstOrNull { NepaliTtsEngine.isAvailable(this, it) }
        if (fallback != null) NepaliTtsEngine.selectedVoice = fallback
        return fallback
    }

    override fun onGetDefaultVoiceNameFor(lang: String?, country: String?, variant: String?): String {
        // Never advertise a default voice that is not actually installed.
        return when (resolveInstalledVoice()) {
            NepaliTtsEngine.VOICE_GOOGLE -> "ne-NP-google"
            NepaliTtsEngine.VOICE_CHITWAN -> "ne-NP-chitwan"
            NepaliTtsEngine.VOICE_SETO_BAGH -> setoBaghVoiceName()
            else -> ""
        }
    }

    override fun onStop() {
        activeRequest.get()?.set(true)
    }

    override fun onSynthesizeText(request: SynthesisRequest?, callback: SynthesisCallback?) {
        if (request == null || callback == null) return
        val cancelled = AtomicBoolean(false)
        val callbackFailed = AtomicBoolean(false)
        activeRequest.getAndSet(cancelled)?.set(true)
        var terminalSent = false
        try {
            val availability = onIsLanguageAvailable(request.language, request.country, request.variant)
            if (availability == TextToSpeech.LANG_NOT_SUPPORTED) {
                callback.error()
                terminalSent = true
                return
            }
            if (cancelled.get()) return

            NepaliTtsEngine.initialize(applicationContext)
            val voice = resolveInstalledVoice()
                ?: throw IllegalStateException("कुनै नेपाली आवाज स्थापना भएको छैन")
            val tts = NepaliTtsEngine.get(voice)
            val text = request.charSequenceText?.toString().orEmpty()
            if (text.isBlank()) {
                callback.start(tts.sampleRate(), AudioFormat.ENCODING_PCM_16BIT, 1)
                if (!cancelled.get()) callback.done()
                terminalSent = true
                return
            }

            val rate = runCatching { request.speechRate }.getOrDefault(100)
            val speed = (rate / 100.0f).coerceIn(0.5f, 2.0f)
            val speaker = when (voice) {
                NepaliTtsEngine.VOICE_GOOGLE -> NepaliTtsEngine.googleSpeakerId.coerceIn(0, 17)
                NepaliTtsEngine.VOICE_SETO_BAGH -> NepaliTtsEngine.setoBaghSpeakerId.coerceIn(0, 17)
                else -> 0
            }
            // All models use the same offline Piper Nepali phonemizer. Seto Bagh's
            // token vocabulary requires symbol strings; Chitwan/Google accept codepoints.
            val phonemes = NepaliTtsEngine.phonemes(tts, text)
            if (cancelled.get()) return

            val startResult = callback.start(tts.sampleRate(), AudioFormat.ENCODING_PCM_16BIT, 1)
            check(startResult == TextToSpeech.SUCCESS) {
                "Android ले नेपाली अडियो सुरु गर्न स्वीकार गरेन: $startResult"
            }

            // PCM16 samples are two bytes each. Keep every callback chunk aligned
            // to a complete sample, including when Android reports an odd buffer size.
            val maxChunkSize = callback.maxBufferSize and -2
            check(maxChunkSize >= 2) { "Android TTS callback buffer is too small" }
            val generation = if (voice == NepaliTtsEngine.VOICE_SETO_BAGH) {
                val tokenSentences = Array(phonemes.size) { sentenceIndex ->
                    Array(phonemes[sentenceIndex].size) { tokenIndex ->
                        String(Character.toChars(phonemes[sentenceIndex][tokenIndex]))
                    }
                }
                GenerationConfig(sid = speaker, speed = speed, tokens = tokenSentences)
            } else {
                GenerationConfig(sid = speaker, speed = speed, phonemeCodepoints = phonemes)
            }
            var totalSamples = 0L
            tts.generateWithConfigAndCallback("", generation) { samples ->
                if (cancelled.get()) return@generateWithConfigAndCallback 0
                if (samples.isEmpty()) return@generateWithConfigAndCallback 1
                // Boost quiet model output gently; the soft limiter prevents harsh peaks.
                val bytes = Pcm16Encoder.convert(
                    samples,
                    volume = (request.params?.getFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, 1.0f) ?: 1.0f).coerceIn(0.0f, 1.0f),
                    gain = 1.8f
                )
                var offset = 0
                while (offset < bytes.size && !cancelled.get() && !callbackFailed.get()) {
                    val count = minOf(maxChunkSize, bytes.size - offset)
                    if (count <= 0 || callback.audioAvailable(bytes, offset, count) != TextToSpeech.SUCCESS) {
                        callbackFailed.set(true)
                        break
                    }
                    offset += count
                }
                if (!cancelled.get() && !callbackFailed.get()) totalSamples += samples.size.toLong()
                if (cancelled.get() || callbackFailed.get()) 0 else 1
            }
            if (callbackFailed.get()) {
                throw IllegalStateException("Android ले अडियो बफर स्वीकार गरेन")
            }
            if (!cancelled.get()) {
                check(totalSamples > 0L) {
                    "नेपाली मोडेलले कुनै अडियो नमुना उत्पादन गरेन"
                }
                callback.done()
                terminalSent = true
            }
        } catch (error: Throwable) {
            val detail = error.javaClass.simpleName + ": " + (error.message ?: "विवरण उपलब्ध छैन")
            saveLoadDiagnostic("failed", detail)
            Log.e(TAG, "Synthesis failed", error)
            if (!cancelled.get() && !terminalSent) {
                runCatching { callback.error() }
                terminalSent = true
            }
        } finally {
            activeRequest.compareAndSet(cancelled, null)
        }
    }


    private fun saveLoadDiagnostic(state: String, detail: String) {
        getSharedPreferences("nepali_tts_diagnostics", MODE_PRIVATE)
            .edit()
            .putString("load_state", state)
            .putString("load_detail", detail.take(500))
            .putLong("load_time", System.currentTimeMillis())
            .apply()
    }

    companion object { private const val TAG = "NepaliTtsService" }
}
