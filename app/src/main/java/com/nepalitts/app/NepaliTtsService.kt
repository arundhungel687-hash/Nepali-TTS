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
            .onFailure { Log.e(TAG, "TTS preference initialization failed", it) }

        // Kala is the selected route for this build. Warm its 77 MB ONNX
        // session off the TTS service callback thread so opening the app and
        // enumerating voices do not wait for native model construction.
        if (NepaliTtsEngine.selectedVoice in setOf(
                NepaliTtsEngine.VOICE_KALA_BARSHA,
                NepaliTtsEngine.VOICE_KALA_KALA
            ) && KalaModelInstaller.isInstalled(this)
        ) {
            Thread({
                runCatching { KalaTtsRuntime.initialize(applicationContext) }
                    .onFailure { Log.e(TAG, "Background Kala warm-up failed", it) }
            }, "Kala-TTS-warmup").apply { isDaemon = true; start() }
        }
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
            val selected = resolveInstalledVoice() ?: return TextToSpeech.LANG_MISSING_DATA
            if (selected == NepaliTtsEngine.VOICE_KALA_BARSHA || selected == NepaliTtsEngine.VOICE_KALA_KALA) {
                check(KalaModelInstaller.isInstalled(applicationContext)) { "Kala को मोडेल स्थापना भएको छैन" }
            } else {
                NepaliTtsEngine.get(selected)
            }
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
    private fun modelForVoiceName(voiceName: String?): String? =
        NepaliVoiceNames.modelFor(voiceName)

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
            if (model == NepaliTtsEngine.VOICE_KALA_BARSHA || model == NepaliTtsEngine.VOICE_KALA_KALA) {
                check(KalaModelInstaller.isInstalled(applicationContext)) { "Kala को मोडेल स्थापना भएको छैन" }
            } else {
                NepaliTtsEngine.get(model)
            }
            NepaliTtsEngine.selectedVoice = model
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
            if (NepaliTtsEngine.isAvailable(this@NepaliTtsService, NepaliTtsEngine.VOICE_KALA_BARSHA)) {
                add(Voice(NepaliVoiceNames.KALA_BARSHA, Locale("ne", "NP"), Voice.QUALITY_HIGH, Voice.LATENCY_NORMAL, false, emptySet()))
                add(Voice(NepaliVoiceNames.KALA_KALA, Locale("ne", "NP"), Voice.QUALITY_HIGH, Voice.LATENCY_NORMAL, false, emptySet()))
            }
        }
        return installed
    }

    private fun resolveInstalledVoice(): String? {
        val selected = NepaliTtsEngine.selectedVoice
        if (NepaliTtsEngine.isAvailable(this, selected)) return selected
        val fallback = listOf(NepaliTtsEngine.VOICE_CHITWAN, NepaliTtsEngine.VOICE_GOOGLE, NepaliTtsEngine.VOICE_KALA_BARSHA, NepaliTtsEngine.VOICE_KALA_KALA)
            .firstOrNull { NepaliTtsEngine.isAvailable(this, it) }
        if (fallback != null) NepaliTtsEngine.selectedVoice = fallback
        return fallback
    }

    override fun onGetDefaultVoiceNameFor(lang: String?, country: String?, variant: String?): String {
        // Never advertise a default voice that is not actually installed.
        return NepaliVoiceNames.nameFor(resolveInstalledVoice().orEmpty()) ?: ""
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
            val text = request.charSequenceText?.toString().orEmpty()
            if (text.isBlank()) {
                val rate = if (voice == NepaliTtsEngine.VOICE_KALA_BARSHA || voice == NepaliTtsEngine.VOICE_KALA_KALA) KalaModelInstaller.SAMPLE_RATE else NepaliTtsEngine.get(voice).sampleRate()
                callback.start(rate, AudioFormat.ENCODING_PCM_16BIT, 1)
                if (!cancelled.get()) callback.done()
                terminalSent = true
                return
            }
            if (voice == NepaliTtsEngine.VOICE_KALA_BARSHA || voice == NepaliTtsEngine.VOICE_KALA_KALA) {
                val speakerId = if (voice == NepaliTtsEngine.VOICE_KALA_BARSHA) 1L else 2L
                val start = callback.start(KalaModelInstaller.SAMPLE_RATE, AudioFormat.ENCODING_PCM_16BIT, 1)
                check(start == TextToSpeech.SUCCESS) { "Android ले Kala अडियो सुरु गर्न स्वीकार गरेन: $start" }
                val maxBytes = callback.maxBufferSize and -2
                check(maxBytes >= 2) { "Android TTS callback buffer is too small" }
                val volume = (request.params?.getFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, 1.0f) ?: 1.0f).coerceIn(0.0f, 1.0f)
                val total = KalaTtsRuntime.synthesize(applicationContext, text, speakerId,
                    isCancelled = { cancelled.get() || callbackFailed.get() }) { samples ->
                    if (cancelled.get() || callbackFailed.get()) false else {
                        val bytes = Pcm16Encoder.convert(samples, volume = volume, gain = 1.8f)
                        var offset = 0
                        while (offset < bytes.size && !cancelled.get() && !callbackFailed.get()) {
                            val count = minOf(maxBytes, bytes.size - offset)
                            if (count <= 0 || callback.audioAvailable(bytes, offset, count) != TextToSpeech.SUCCESS) { callbackFailed.set(true); break }
                            offset += count
                        }
                        !cancelled.get() && !callbackFailed.get()
                    }
                }
                if (callbackFailed.get()) throw IllegalStateException("Android ले Kala अडियो बफर स्वीकार गरेन")
                if (!cancelled.get()) { check(total > 0L) { "Kala ले कुनै अडियो नमुना उत्पादन गरेन" }; callback.done(); terminalSent = true }
                return
            }
            val tts = NepaliTtsEngine.get(voice)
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
                else -> 0
            }
            // The supported models use the offline Piper Nepali phonemizer.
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
            val generation = GenerationConfig(sid = speaker, speed = speed, phonemeCodepoints = phonemes)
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
