package com.nepalitts.app

import android.app.Activity
import android.content.Context
import android.media.AudioAttributes
import android.content.Intent
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.accessibility.AccessibilityEvent
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean

class MainActivity : Activity(), TextToSpeech.OnInitListener {
    private var tts: TextToSpeech? = null
    // Use the app's offline Nepali engine; leave the phone's IBM default unchanged.
    private val nepaliEnginePackage = "com.nepalitts.app"
    private lateinit var input: EditText
    private lateinit var status: TextView
    private var nepaliReady = false
    // Keep the first read request instead of rejecting it while Android binds the TTS service.
    private var pendingSpeechText: String? = null
    private var engineReady = false
    private var lastSetVoiceResult = TextToSpeech.ERROR
    private var lastSetLanguageResult = TextToSpeech.LANG_NOT_SUPPORTED
    // Announce a voice change only after Android reports that the TTS engine is ready.
    private var pendingEngineAnnouncement: String? = null
    // Prevent two large model downloads from writing to the same voice folder.
    private val modelInstallInProgress = AtomicBoolean(false)
    private val kalaWarmupScheduled = AtomicBoolean(false)
    // Keep TalkBack informed of meaningful download milestones without speaking every 1% update.
    private var lastAnnouncedDownloadPercent = -10
    private var speechVolume = 1.0f

    // Give TalkBack priority as soon as the user swipes to an accessible control.
    // This prevents app speech from masking the screen reader's announcement.
    private inner class TalkBackAwareLayout(context: Context) : LinearLayout(context) {
        override fun onRequestSendAccessibilityEvent(
            child: View,
            event: AccessibilityEvent
        ): Boolean {
            if (event.eventType == AccessibilityEvent.TYPE_VIEW_ACCESSIBILITY_FOCUSED &&
                tts?.isSpeaking == true
            ) {
                tts?.stop()
                showStatus("नेपाली आवाज रोकियो ताकि TalkBack ले नियन्त्रण पढ्न सकोस्।")
            }
            return super.onRequestSendAccessibilityEvent(child, event)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        status = TextView(this).apply {
            text = "नेपाली आवाज जाँच हुँदैछ। कृपया केही क्षण पर्खनुहोस्।"
            textSize = 18f
            setPadding(0, 16, 0, 16)
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_YES
        }
        speechVolume = getSharedPreferences("nepali_tts_settings", Context.MODE_PRIVATE)
            .getFloat("speech_volume", 1.0f).coerceIn(0.0f, 1.0f)
        input = EditText(this).apply {
            hint = "यहाँ नेपाली लेख्नुहोस्"
            textSize = 20f
            minLines = 4
            gravity = Gravity.TOP
            setSingleLine(false)
            contentDescription = "नेपाली पाठ लेख्ने ठाउँ"
        }

        val layout = TalkBackAwareLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(24, 24, 24, 24)
        }
        val heading = TextView(this).apply {
            text = "नेपाली TTS"
            textSize = 28f
            gravity = Gravity.CENTER
            contentDescription = "नेपाली TTS एप"
        }

        val volumeLabel = TextView(this).apply {
            text = "नेपाली आवाजको स्तर"
            textSize = 18f
            contentDescription = "नेपाली आवाजको स्तर मिलाउने नियन्त्रण"
        }
        val volumeSlider = SeekBar(this).apply {
            max = 100
            progress = (speechVolume * 100).toInt()
            contentDescription = "नेपाली आवाजको स्तर " + progress + " प्रतिशत"
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                    speechVolume = (progress / 100.0f).coerceIn(0.0f, 1.0f)
                    contentDescription = "नेपाली आवाजको स्तर " + progress + " प्रतिशत"
                }
                override fun onStartTrackingTouch(seekBar: SeekBar?) {}
                override fun onStopTrackingTouch(seekBar: SeekBar?) {
                    getSharedPreferences("nepali_tts_settings", Context.MODE_PRIVATE)
                        .edit().putFloat("speech_volume", speechVolume).apply()
                    announce("नेपाली आवाजको स्तर " + (speechVolume * 100).toInt() + " प्रतिशतमा राखियो।")
                }
            })
        }

        val pronunciationTestButton = Button(this).apply {
            text = "उच्चारण परीक्षण पाठ राख्नुहोस्"
            textSize = 18f
            contentDescription = "नेपाली उच्चारण जाँच गर्न नमुना पाठ लेख्ने ठाउँमा राख्नुहोस्"
            setOnClickListener {
                input.setText(PRONUNCIATION_TEST_TEXT)
                input.setSelection(input.text.length)
                announce("उच्चारण परीक्षणका लागि नमुना पाठ राखियो। अब नेपालीमा पढ्नुहोस् थिच्नुहोस्।")
            }
        }

        val speakButton = Button(this).apply {
            text = "नेपालीमा पढ्नुहोस्"
            textSize = 20f
            contentDescription = "नेपालीमा पढ्नुहोस्"
            setOnClickListener {
                val spokenText = input.text.toString().trim()
                when {
                    spokenText.isEmpty() -> {
                        input.error = "कृपया पहिले नेपाली पाठ लेख्नुहोस्"
                        input.requestFocus()
                        announce("कृपया पहिले नेपाली पाठ लेख्नुहोस्")
                    }
                    isKalaVoiceSelected() && (modelInstallInProgress.get() || kalaWarmupScheduled.get()) -> {
                        // Keep the request while the downloaded model is being loaded
                        // and the Android TTS service is rebound. Do not wait for a
                        // discarded speaker warm-up; onInit will play this exact text.
                        pendingSpeechText = spokenText
                        showStatus("Kala आवाज तयार हुँदैछ। तयार भएपछि तपाईंको पाठ स्वतः पढिनेछ।")
                    }
                    !engineReady || tts == null -> {
                        pendingSpeechText = spokenText
                        announce("TTS सेवा तयार हुँदैछ। तयार भएपछि नेपाली पाठ पढिनेछ।")
                    }
                    !nepaliReady -> {
                        // Android can briefly return an incomplete voice list just after a service bind.
                        // Re-check once on the user's first tap before reporting that Nepali is unavailable.
                        nepaliReady = findNepaliVoice()
                        if (nepaliReady && !(isKalaVoiceSelected() && kalaWarmupScheduled.get())) {
                            speakNepaliText(spokenText)
                        } else if (nepaliReady) {
                            pendingSpeechText = spokenText
                            showStatus("Kala आवाजको पहिलो तयारी हुँदैछ। तयार भएपछि पाठ स्वतः पढिनेछ।")
                        } else {
                            announce("नेपाली आवाज अझै उपलब्ध भएन। केही क्षणपछि फेरि प्रयास गर्नुहोस्।")
                        }
                    }
                    else -> speakNepaliText(spokenText)
                }
            }
        }

        val diagnosticButton = Button(this).apply {
            text = "TTS जाँच विवरण पढ्नुहोस्"
            textSize = 18f
            setOnClickListener { announce(buildTtsDiagnostics()) }
        }
        val installChitwanButton = Button(this).apply {
            text = "पुरुष आवाज स्थापना गर्नुहोस्"
            textSize = 18f
            contentDescription = "चितवन नेपाली पुरुष आवाज डाउनलोड र स्थापना गर्नुहोस्"
            setOnClickListener { installVoiceModel(NepaliModelInstaller.CHITWAN) }
        }
        val installGoogleButton = Button(this).apply {
            text = "महिला आवाज स्थापना गर्नुहोस्"
            textSize = 18f
            contentDescription = "Google नेपाली महिला स्वर मोडेल डाउनलोड र स्थापना गर्नुहोस्"
            setOnClickListener { installVoiceModel(NepaliModelInstaller.GOOGLE) }
        }
        val installKalaButton = Button(this).apply {
            text = "Kala का दुई नयाँ आवाज स्थापना गर्नुहोस्"
            textSize = 18f
            contentDescription = "Kala नेपालीका दुई आवाजका लागि मोडेल र शब्दकोश डाउनलोड गर्नुहोस्"
            setOnClickListener { installKalaModel() }
        }
        val kalaOneButton = Button(this).apply {
            text = "Kala आवाज १ चयन गर्नुहोस्"; textSize = 18f
            setOnClickListener { selectKalaVoice(NepaliTtsEngine.VOICE_KALA_BARSHA, "Kala आवाज १ चयन भयो।") }
        }
        val kalaTwoButton = Button(this).apply {
            text = "Kala आवाज २ चयन गर्नुहोस्"; textSize = 18f
            setOnClickListener { selectKalaVoice(NepaliTtsEngine.VOICE_KALA_KALA, "Kala आवाज २ चयन भयो।") }
        }
        val maleVoiceButton = Button(this).apply {
            text = "पुरुष आवाज चयन गर्नुहोस्"
            textSize = 18f
            setOnClickListener {
                if (!NepaliTtsEngine.isAvailable(this@MainActivity, NepaliTtsEngine.VOICE_CHITWAN)) {
                    announce("चितवन पुरुष आवाज पहिले स्थापना गर्नुहोस्।")
                } else {
                    NepaliTtsEngine.selectedVoice = NepaliTtsEngine.VOICE_CHITWAN
                    restartNepaliEngine("चितवन पुरुष आवाज चयन भयो। इन्जिन तयार भएपछि सूचना दिइनेछ।")
                }
            }
        }
        val femaleVoiceButton = Button(this).apply {
            text = "महिला Google आवाज चयन गर्नुहोस्"
            textSize = 18f
            setOnClickListener {
                if (!NepaliTtsEngine.isAvailable(this@MainActivity, NepaliTtsEngine.VOICE_GOOGLE)) {
                    announce("Google महिला स्वर पहिले स्थापना गर्नुहोस्।")
                } else {
                    NepaliTtsEngine.selectedVoice = NepaliTtsEngine.VOICE_GOOGLE
                    restartNepaliEngine("नेपाली Google आवाज चयन भयो। इन्जिन तयार भएपछि सूचना दिइनेछ।")
                }
            }
        }
        val googleVariantButton = Button(this).apply {
            text = "Google आवाजको अर्को स्वर छान्नुहोस्"
            textSize = 18f
            contentDescription = "Google नेपाली आवाजका १८ विकल्पमध्ये अर्को विकल्प चयन गर्नुहोस्"
            setOnClickListener {
                if (!NepaliTtsEngine.isAvailable(this@MainActivity, NepaliTtsEngine.VOICE_GOOGLE)) {
                    announce("Google नेपाली आवाज पहिले स्थापना गर्नुहोस्।")
                } else {
                    val nextSpeaker = (NepaliTtsEngine.googleSpeakerId + 1) % 18
                    NepaliTtsEngine.googleSpeakerId = nextSpeaker
                    NepaliTtsEngine.selectedVoice = NepaliTtsEngine.VOICE_GOOGLE
                    restartNepaliEngine(
                        "Google नेपाली आवाजको विकल्प " + (nextSpeaker + 1) +
                            " चयन भयो। अब नेपालीमा पढ्नुहोस् थिचेर सुन्नुहोस्।"
                    )
                }
            }
        }

        val settingsButton = Button(this).apply {
            text = "फोनको TTS सेटिङ खोल्नुहोस्"
            textSize = 18f
            setOnClickListener { openTtsSettings() }
        }
        val stopButton = Button(this).apply {
            text = "आवाज बन्द गर्नुहोस्"
            textSize = 20f
            contentDescription = "नेपाली आवाज तुरुन्त बन्द गर्नुहोस्"
            isFocusable = true
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_YES
            setOnClickListener {
                tts?.stop()
                announce("आवाज बन्द गरियो।")
            }
        }

        layout.addView(heading, fullWidthParams())
        // Put the stop control first in TalkBack traversal, before changing status text.
        layout.addView(stopButton, fullWidthParams())
        layout.addView(status, fullWidthParams())
        layout.addView(input, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
        ))
        layout.addView(volumeLabel, fullWidthParams())
        layout.addView(volumeSlider, fullWidthParams())
        layout.addView(pronunciationTestButton, fullWidthParams())
        layout.addView(speakButton, fullWidthParams())
        layout.addView(diagnosticButton, fullWidthParams())
        layout.addView(installChitwanButton, fullWidthParams())
        layout.addView(installGoogleButton, fullWidthParams())
        layout.addView(installKalaButton, fullWidthParams())
        layout.addView(kalaOneButton, fullWidthParams())
        layout.addView(kalaTwoButton, fullWidthParams())
        layout.addView(maleVoiceButton, fullWidthParams())
        layout.addView(femaleVoiceButton, fullWidthParams())
        layout.addView(googleVariantButton, fullWidthParams())
        layout.addView(settingsButton, fullWidthParams())
        val developerCredit = TextView(this).apply {
            text = "App Develop by: arun dhungel"
            textSize = 14f
            gravity = Gravity.CENTER
            setPadding(0, 20, 0, 12)
            contentDescription = "App Develop by: arun dhungel"
        }
        layout.addView(developerCredit, fullWidthParams())
        // Keep every control reachable on small phones and with large accessibility text.
        val scrollView = ScrollView(this).apply {
            isFillViewport = true
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_YES
            addView(
                layout,
                ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )
            )
        }
        input.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            (140 * resources.displayMetrics.density).toInt()
        )
        setContentView(scrollView)

        try {
            showStatus("नेपाली TTS इन्जिन सुरु हुँदैछ।")
            tts = TextToSpeech(this, this, nepaliEnginePackage)
            // Warm the selected Kala speaker in the background after the app opens.
            // The first user request is queued until this one-time inference finishes.
            scheduleKalaWarmup()
        } catch (_: Exception) {
            showStatus("TTS सेवा खोल्न सकिएन। फोनको Text-to-speech सेटिङ जाँच गर्नुहोस्।")
        }
    }

    // Quick accessible stop shortcut: press the phone's Volume Down key while speech is playing.
    override fun dispatchKeyEvent(event: android.view.KeyEvent): Boolean {
        if (event.action == android.view.KeyEvent.ACTION_DOWN &&
            event.keyCode == android.view.KeyEvent.KEYCODE_VOLUME_DOWN &&
            tts?.isSpeaking == true
        ) {
            tts?.stop()
            showStatus("नेपाली आवाज बन्द गरियो।")
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    private fun installVoiceModel(model: NepaliModelInstaller.Model) {
        if (!modelInstallInProgress.compareAndSet(false, true)) {
            announce("अर्को नेपाली आवाज स्थापना हुँदैछ। कृपया त्यो पूरा भएपछि मात्र फेरि प्रयास गर्नुहोस्।")
            return
        }
        announce("नेपाली आवाज डाउनलोड सुरु हुँदैछ। डाउनलोड पूरा नभएसम्म एप बन्द नगर्नुहोस्।")
        Thread {
            try {
                lastAnnouncedDownloadPercent = -10
                NepaliModelInstaller.install(this, model) { message ->
                    runOnUiThread {
                        showStatus(message)
                        val percent = Regex("डाउनलोड हुँदैछ: (\\d+) प्रतिशत")
                            .find(message)?.groupValues?.getOrNull(1)?.toIntOrNull()
                        if (percent != null &&
                            percent >= lastAnnouncedDownloadPercent + 10 &&
                            percent <= 100
                        ) {
                            lastAnnouncedDownloadPercent = percent
                            status.announceForAccessibility("नेपाली आवाज डाउनलोड " + percent + " प्रतिशत पूरा भयो।")
                        } else if (message != "डाउनलोड सुरु हुँदैछ" &&
                            message != "डाउनलोड हुँदैछ: 0 प्रतिशत" &&
                            !message.startsWith("डाउनलोड हुँदैछ:")
                        ) {
                            // Announce stage changes such as checksum verification and extraction.
                            status.announceForAccessibility(message)
                        }
                    }
                }
                runOnUiThread {
                    NepaliTtsEngine.selectedVoice = model.id
                    restartNepaliEngine("नेपाली आवाज स्थापना भयो र TTS इन्जिन तयार भयो। अब इन्टरनेटबिना परीक्षण गर्न सकिन्छ।")
                }
            } catch (error: Throwable) {
                runOnUiThread {
                    announce("नेपाली आवाज स्थापना हुन सकेन। " + (error.message ?: "त्रुटि"))
                }
            } finally {
                modelInstallInProgress.set(false)
            }
        }.start()
    }

    private fun scheduleKalaWarmup() {
        if (!kalaWarmupScheduled.compareAndSet(false, true)) return
        android.os.Handler(mainLooper).postDelayed({
            if (isFinishing || isDestroyed) {
                kalaWarmupScheduled.set(false)
                return@postDelayed
            }
            if (!KalaModelInstaller.isInstalled(applicationContext)) {
                kalaWarmupScheduled.set(false)
                return@postDelayed
            }
            val selected = NepaliTtsEngine.selectedVoice
            val speakerId = when (selected) {
                NepaliTtsEngine.VOICE_KALA_BARSHA -> 1L
                NepaliTtsEngine.VOICE_KALA_KALA -> 2L
                else -> {
                    kalaWarmupScheduled.set(false)
                    return@postDelayed
                }
            }
            Thread({
                try {
                    android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_DEFAULT)
                    val startedAt = android.os.SystemClock.elapsedRealtime()
                    KalaTtsRuntime.prewarm(applicationContext, speakerId)
                    android.util.Log.i(
                        "NepaliTTS",
                        "Kala speaker $speakerId background warm-up completed in " +
                            (android.os.SystemClock.elapsedRealtime() - startedAt) + " ms"
                    )
                    kalaWarmupScheduled.set(false)
                    runOnUiThread { speakPendingSpeechIfReady() }
                } catch (error: Throwable) {
                    kalaWarmupScheduled.set(false)
                    android.util.Log.w("NepaliTTS", "Kala background warm-up failed", error)
                    // A failed optional warm-up must not leave the user's queued text stuck.
                    runOnUiThread { speakPendingSpeechIfReady() }
                }
            }, "Kala-TTS-prewarm").start()
        }, 0L)
    }

    private fun isKalaVoiceSelected(): Boolean =
        NepaliTtsEngine.selectedVoice == NepaliTtsEngine.VOICE_KALA_BARSHA ||
            NepaliTtsEngine.selectedVoice == NepaliTtsEngine.VOICE_KALA_KALA

    /** Start queued text only after background warm-up and Android TTS binding are both ready. */
    private fun speakPendingSpeechIfReady() {
        if (!engineReady || (isKalaVoiceSelected() && kalaWarmupScheduled.get())) return
        val queued = pendingSpeechText ?: return
        if (!nepaliReady) nepaliReady = findNepaliVoice()
        if (!nepaliReady) return
        pendingSpeechText = null
        speakNepaliText(queued)
    }

    private fun installKalaModel() {
        if (!modelInstallInProgress.compareAndSet(false, true)) { announce("अर्को नेपाली आवाज स्थापना हुँदैछ। कृपया त्यो पूरा भएपछि मात्र फेरि प्रयास गर्नुहोस्।"); return }
        announce("Kala का दुई नेपाली आवाज स्थापना सुरु हुँदैछ। मोडेल र शब्दकोश डाउनलोड हुँदैछन्।")
        Thread {
            try {
                KalaModelInstaller.install(this) { message -> runOnUiThread { showStatus(message); status.announceForAccessibility(message) } }
                // Load and validate the model after download, but do not synthesize
                // a discarded "नमस्कार" warm-up utterance here. The user's first
                // requested sentence should be the first inference after installation.
                // This removes an unnecessary extra inference before the first read.
                NepaliTtsEngine.selectedVoice = NepaliTtsEngine.VOICE_KALA_BARSHA
                val loadStartedAt = android.os.SystemClock.elapsedRealtime()
                KalaTtsRuntime.initialize(applicationContext)
                android.util.Log.i(
                    "NepaliTTS",
                    "Kala model loaded after install in " +
                        (android.os.SystemClock.elapsedRealtime() - loadStartedAt) + " ms"
                )
                runOnUiThread {
                    restartNepaliEngine("Kala का दुई आवाज स्थापना भए। अहिले Kala आवाज १ तयार छ।")
                    // Finish one hidden inference before the user’s first playback.
                    // This moves the model's cold-start cost out of the first sentence.
                    scheduleKalaWarmup()
                }
            } catch (error: Throwable) {
                runOnUiThread { announce("Kala आवाज स्थापना हुन सकेन। " + (error.message ?: "त्रुटि")) }
            } finally { modelInstallInProgress.set(false) }
        }.start()
    }

    private fun selectKalaVoice(model: String, announcement: String) {
        if (!KalaModelInstaller.isInstalled(this)) {
            announce("पहिले Kala का दुई आवाज स्थापना गर्नुहोस्।")
            return
        }
        if (model != NepaliTtsEngine.VOICE_KALA_BARSHA &&
            model != NepaliTtsEngine.VOICE_KALA_KALA
        ) {
            announce("चयन गरिएको Kala आवाज उपलब्ध छैन।")
            return
        }
        // Selecting a speaker only changes its ID. Do not synthesize a discarded
        // sample first; the user's next text is the first utterance to be generated.
        NepaliTtsEngine.selectedVoice = model
        restartNepaliEngine(announcement + " अब नेपालीमा पढ्नुहोस् थिच्नुहोस्।")
        scheduleKalaWarmup()
    }

    private fun speakNepaliText(spokenText: String) {
        val speechParams = Bundle().apply {
            putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, speechVolume)
        }
        val result = tts?.speak(
            spokenText,
            TextToSpeech.QUEUE_FLUSH,
            speechParams,
            "nepali_speech"
        ) ?: TextToSpeech.ERROR
        if (result == TextToSpeech.SUCCESS) {
            showStatus("नेपाली पाठ पढ्न पठाइयो।")
        } else {
            announce("नेपाली आवाज सुरु हुन सकेन। TTS इन्जिनले त्रुटि दिएको छ। TTS जाँच विवरण पढ्नुहोस्।")
        }
    }

    private fun restartNepaliEngine(announcement: String) {
        try {
            engineReady = false
            nepaliReady = false
            pendingEngineAnnouncement = announcement
            tts?.stop()
            tts?.shutdown()
            tts = TextToSpeech(this, this, nepaliEnginePackage)
        } catch (_: Exception) {
            pendingEngineAnnouncement = null
            announce("नेपाली TTS इन्जिन पुनः सुरु हुन सकेन।")
        }
    }

    private fun fullWidthParams() = LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
    )

    private fun showStatus(message: String) {
        if (!::status.isInitialized) return
        status.text = message
        status.contentDescription = message
    }

    private fun announce(message: String) {
        showStatus(message)
        if (::status.isInitialized) status.announceForAccessibility(message)
    }

    private fun openTtsSettings() {
        // Keep users from accidentally selecting this Nepali-only service as
        // the phone-wide default before multilingual TalkBack fallback exists.
        android.app.AlertDialog.Builder(this)
            .setTitle("TalkBack सुरक्षासम्बन्धी सूचना")
            .setMessage(
                "यो संस्करणले अहिले नेपाली भाषा मात्र बोल्छ। " +
                    "यसलाई फोनको पूर्वनिर्धारित TTS इन्जिन बनाएमा TalkBack ले " +
                    "अंग्रेजी वा अन्य भाषा माग्दा बोल्न छोड्न सक्छ। " +
                    "हाल IBM Eloquence लाई पूर्वनिर्धारित राख्नुहोस्। " +
                    "नेपाली आवाजलाई यस एपभित्र मात्र परीक्षण गर्नुहोस्। " +
                    "TalkBack सुरक्षित हुने बहुभाषिक व्यवस्था तयार नभएसम्म " +
                    "यस एपबाट फोनको TTS सेटिङ खोल्ने सुविधा रोकिएको छ।"
            )
            .setPositiveButton("बुझें", null)
            .show()
    }

    private fun buildTtsDiagnostics(): String {
        val engine = tts ?: return "TTS सेवा अहिले उपलब्ध छैन।"
        val defaultName = try { engine.defaultEngine ?: "पहिचान भएन" } catch (_: Exception) { "पढ्न सकिएन" }
        val installed = try {
            engine.engines.joinToString(separator = "। ") { info ->
                "${info.label} प्याकेज ${info.name}"
            }.ifBlank { "कुनै इन्जिन सूचीमा आएन" }
        } catch (_: Exception) {
            "इन्स्टल भएका इन्जिन पढ्न सकिएन"
        }
        val voiceList = try {
            engine.voices.orEmpty()
                .map { voice -> "${voice.name}, भाषा ${voice.locale.toLanguageTag()}" }
                .distinct()
                .joinToString(separator = "। ")
                .ifBlank { "हालको इन्जिनले आवाजको सूची दिएन" }
        } catch (_: Exception) {
            "हालको इन्जिनको आवाज सूची पढ्न सकिएन"
        }
        val languageState = if (nepaliReady) "नेपाली भाषा उपलब्ध देखियो" else "नेपाली भाषा उपलब्ध देखिएन"
        val loadPrefs = getSharedPreferences("nepali_tts_diagnostics", Context.MODE_PRIVATE)
        val loadState = loadPrefs.getString("load_state", "अहिलेसम्म सेवा लोड विवरण दिएको छैन")
        val loadDetail = loadPrefs.getString("load_detail", "विवरण छैन")
        val selected = NepaliTtsEngine.selectedVoice
        return "TTS जाँच विवरण। फोनको पूर्वनिर्धारित इन्जिन: $defaultName। एपले प्रयोग गर्न खोजेको इन्जिन: $nepaliEnginePackage। चयन गरिएको मोडेल: $selected।  इन्स्टल भएका इन्जिन: $installed। चयन गरिएको नेपाली TTS इन्जिनका आवाज: $voiceList। setVoice नतिजा: $lastSetVoiceResult। setLanguage नतिजा: $lastSetLanguageResult। मोडेल लोड अवस्था: $loadState। मोडेल लोड विवरण: $loadDetail। निष्कर्ष: $languageState।"
    }

    private fun findNepaliVoice(): Boolean {
        val engine = tts ?: return false
        val voices = engine.voices.orEmpty()
        val desiredVoiceName = NepaliVoiceNames.nameFor(NepaliTtsEngine.selectedVoice) ?: NepaliVoiceNames.CHITWAN
        val nepaliVoice = voices.firstOrNull { it.name == desiredVoiceName }
            ?: voices.firstOrNull {
                val code = it.locale.language.lowercase(Locale.ROOT)
                code == "ne" || code == "nep"
            }
        if (nepaliVoice != null) {
            lastSetVoiceResult = runCatching { engine.setVoice(nepaliVoice) }
                .getOrDefault(TextToSpeech.ERROR)
            if (lastSetVoiceResult == TextToSpeech.SUCCESS) return true
        }

        // Some Android TTS implementations expose a Voice in getVoices()
        // but reject setVoice(). Fall back to the standard locale API; the
        // service still verifies and loads the selected offline model.
        lastSetLanguageResult = runCatching {
            engine.setLanguage(Locale("ne", "NP"))
        }.getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED)
        return lastSetLanguageResult == TextToSpeech.LANG_AVAILABLE ||
            lastSetLanguageResult == TextToSpeech.LANG_COUNTRY_AVAILABLE ||
            lastSetLanguageResult == TextToSpeech.LANG_COUNTRY_VAR_AVAILABLE
    }

    override fun onInit(result: Int) {
        if (result != TextToSpeech.SUCCESS) {
            engineReady = false
            nepaliReady = false
            pendingSpeechText = null
            announce("TTS सेवा सुरु हुन सकेन। फोनको TTS सेटिङ जाँच गर्नुहोस्।")
            return
        }

        engineReady = true
        // Use Android's accessibility audio usage so screen-reader speech can coordinate with app speech.
        tts?.setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_ACCESSIBILITY)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build()
        )
        nepaliReady = findNepaliVoice()
        if (nepaliReady) {
            val queuedSpeech = pendingSpeechText
            val message = pendingEngineAnnouncement
            pendingEngineAnnouncement = null
            if (queuedSpeech == null) {
                showStatus("नेपाली आवाज उपलब्ध देखियो। अब नेपालीमा पढ्नुहोस् थिच्नुहोस्।")
                announce(message ?: "नेपाली आवाज तयार भयो।")
            } else {
                // The user is already waiting for speech. Do not play a readiness
                // announcement first; start the exact requested text immediately.
                showStatus("नेपाली पाठ पढ्न सुरु हुँदैछ।")
            }
        } else {
            pendingEngineAnnouncement = null
            showStatus("हालको TTS इन्जिनमा नेपाली आवाज उपलब्ध देखिएन। TTS जाँच विवरण पढ्नुहोस्।")
            announce("नेपाली आवाज उपलब्ध देखिएन। TTS जाँच विवरण पढ्नुहोस्।")
        }

        tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                runOnUiThread { showStatus("नेपाली पाठ पढिँदैछ।") }
            }
            override fun onDone(utteranceId: String?) {
                runOnUiThread { showStatus("नेपाली पाठ पढेर सकियो।") }
            }
            override fun onError(utteranceId: String?) {
                runOnUiThread { announce("नेपाली आवाज पढ्दा त्रुटि आयो। TTS इन्जिन वा नेपाली आवाज जाँच गर्नुहोस्।") }
            }
            override fun onError(utteranceId: String?, errorCode: Int) {
                onError(utteranceId)
            }
        })

        // If the user pressed Read during Android's initial bind, play that request
        // as soon as the service and Nepali voice are both ready.
        val queuedSpeech = pendingSpeechText
        if (queuedSpeech != null && nepaliReady && !kalaWarmupScheduled.get()) {
            pendingSpeechText = null
            status.post { speakNepaliText(queuedSpeech) }
        } else if (queuedSpeech != null && nepaliReady) {
            // Keep the user's text queued; the background speaker warm-up will
            // release it through speakPendingSpeechIfReady().
            showStatus("Kala आवाज तयार हुँदैछ। तपाईंको पाठ स्वतः पढिनेछ।")
        } else if (queuedSpeech != null) {
            pendingSpeechText = null
            announce("नेपाली आवाज उपलब्ध भएन। TTS जाँच विवरण पढ्नुहोस्।")
        }
    }

    companion object {
        /**
         * A repeatable Nepali pronunciation sample covering common conjuncts,
         * retroflex/aspirated sounds, nasal forms, punctuation and numerals.
         * This is a user-facing listening check, not a claim of perfect output.
         */
        private const val PRONUNCIATION_TEST_TEXT =
            "आज चितवनको भरतपुरमा बिहान घाम लागेको छ। " +
            "क्षेत्र, ज्ञान, श्रम, शिक्षा र स्वास्थ्य हाम्रो जीवनका महत्त्वपूर्ण आधार हुन्। " +
            "कृपया आफ्नो पुस्तक खोल्नुहोस्, प्रश्न ध्यानपूर्वक पढ्नुहोस् र उत्तर स्पष्टसँग लेख्नुहोस्। " +
            "त्रिशूली नदी, दृष्टिविहीन विद्यार्थी, सञ्चार प्रविधि र प्राकृतिक वातावरणबारे चर्चा गरौँ। " +
            "नेपालमा ७ प्रदेश र ७७ जिल्ला छन्। " +
            "२२ विद्यार्थी, २७,२०० रुपैयाँ, २,७२,००० जनसङ्ख्या र १०० वटा पुस्तकको उदाहरण पढौँ। धन्यवाद!"
    }

    override fun onDestroy() {
        tts?.stop()
        tts?.shutdown()
        tts = null
        super.onDestroy()
    }
}
