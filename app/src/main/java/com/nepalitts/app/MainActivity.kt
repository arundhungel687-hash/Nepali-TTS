package com.nepalitts.app

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import java.util.Locale

class MainActivity : Activity(), TextToSpeech.OnInitListener {
    private var tts: TextToSpeech? = null
    private lateinit var input: EditText
    private lateinit var status: TextView
    private var nepaliReady = false
    private var engineName = "फोनको पूर्वनिर्धारित TTS"
    private var triedEspeakSelection = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        status = TextView(this).apply {
            text = "नेपाली आवाज जाँच हुँदैछ। कृपया केही क्षण पर्खनुहोस्।"
            textSize = 18f
            setPadding(0, 16, 0, 16)
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_YES
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        }
        input = EditText(this).apply {
            hint = "यहाँ नेपाली लेख्नुहोस्"
            textSize = 20f
            minLines = 4
            gravity = Gravity.TOP
            setSingleLine(false)
            contentDescription = "नेपाली पाठ लेख्ने ठाउँ"
        }

        val layout = LinearLayout(this).apply {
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
                    tts == null -> announce("TTS सेवा अझै सुरु भएको छैन। केही क्षणपछि फेरि प्रयास गर्नुहोस्।")
                    !nepaliReady -> announce("नेपाली आवाज तयार छैन। स्थिति सन्देश पढ्नुहोस् र TTS सेटिङ जाँच गर्नुहोस्।")
                    else -> {
                        val result = tts?.speak(
                            spokenText,
                            TextToSpeech.QUEUE_FLUSH,
                            null,
                            "nepali_speech"
                        ) ?: TextToSpeech.ERROR
                        if (result == TextToSpeech.SUCCESS) {
                            showStatus("नेपाली पाठ पढ्न पठाइयो।")
                        } else {
                            announce("नेपाली आवाज सुरु हुन सकेन। TTS इन्जिनले त्रुटि दिएको छ।")
                        }
                    }
                }
            }
        }

        val installButton = Button(this).apply {
            text = "नेपाली आवाज स्थापना गर्ने प्रयास गर्नुहोस्"
            textSize = 18f
            setOnClickListener {
                try {
                    startActivity(Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA))
                } catch (_: Exception) {
                    openTtsSettings()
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
            setOnClickListener {
                tts?.stop()
                announce("आवाज बन्द गरियो।")
            }
        }

        layout.addView(heading, fullWidthParams())
        layout.addView(status, fullWidthParams())
        layout.addView(input, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
        ))
        layout.addView(speakButton, fullWidthParams())
        layout.addView(installButton, fullWidthParams())
        layout.addView(settingsButton, fullWidthParams())
        layout.addView(stopButton, fullWidthParams())
        setContentView(layout)

        try {
            tts = TextToSpeech(this, this)
        } catch (_: Exception) {
            showStatus("TTS सेवा खोल्न सकिएन। फोनको Text-to-speech सेटिङ जाँच गर्नुहोस्।")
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
        try {
            startActivity(Intent("com.android.settings.TTS_SETTINGS"))
        } catch (_: Exception) {
            announce("फोनको Settings खोलेर Accessibility वा General management भित्र Text-to-speech खोज्नुहोस्।")
        }
    }

    private fun selectEspeakIfInstalled(): Boolean {
        val engine = tts ?: return false
        if (triedEspeakSelection) return false
        triedEspeakSelection = true

        val currentPackage = try { engine.defaultEngine } catch (_: Exception) { null }
        val espeak = try {
            engine.engines.firstOrNull { info ->
                info.name.contains("espeak", ignoreCase = true) ||
                    info.label.toString().contains("espeak", ignoreCase = true)
            }
        } catch (_: Exception) {
            null
        }

        if (espeak == null) {
            engineName = "हालको पूर्वनिर्धारित TTS"
            return false
        }

        if (espeak.name == currentPackage) {
            engineName = espeak.label.toString()
            return false
        }

        engineName = espeak.label.toString()
        showStatus("eSpeak NG भेटियो। नेपाली आवाजका लागि eSpeak NG खोलिँदैछ।")
        engine.stop()
        engine.shutdown()
        tts = try {
            TextToSpeech(this, this, espeak.name)
        } catch (_: Exception) {
            null
        }
        if (tts == null) {
            announce("eSpeak NG सुरु हुन सकेन। फोनको TTS सेटिङ जाँच गर्नुहोस्।")
        }
        return true
    }

    private fun findNepaliVoice(): Boolean {
        val engine = tts ?: return false
        val voices = engine.voices ?: emptySet()
        val nepaliVoice = voices.firstOrNull {
            val code = it.locale.language.lowercase(Locale.ROOT)
            code == "ne" || code == "nep"
        }
        if (nepaliVoice != null) {
            val result = engine.setVoice(nepaliVoice)
            if (result == TextToSpeech.SUCCESS) return true
        }

        val candidates = listOf(
            Locale.forLanguageTag("ne-NP"),
            Locale("ne", "NP"),
            Locale("ne")
        )
        for (locale in candidates) {
            val result = engine.setLanguage(locale)
            if (result >= TextToSpeech.LANG_AVAILABLE) return true
        }
        return false
    }

    override fun onInit(result: Int) {
        if (result != TextToSpeech.SUCCESS) {
            nepaliReady = false
            showStatus("TTS सेवा सुरु हुन सकेन। फोनको TTS सेटिङ जाँच गर्नुहोस्।")
            announce("TTS सेवा सुरु हुन सकेन।")
            return
        }

        if (selectEspeakIfInstalled()) return

        nepaliReady = findNepaliVoice()
        val engineLabel = engineName
        if (nepaliReady) {
            showStatus("नेपाली आवाज तयार छ। इन्जिन: $engineLabel। अब नेपालीमा पढ्नुहोस् थिच्नुहोस्।")
            announce("नेपाली आवाज तयार भयो। अब नेपालीमा पढ्नुहोस् थिच्नुहोस्।")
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
        } else {
            showStatus("नेपाली आवाज यो इन्जिनमा भेटिएन। इन्जिन: $engineLabel। eSpeak NG स्थापना र नेपाली भाषा डेटा जाँच गर्नुहोस्।")
            announce("नेपाली आवाज भेटिएन। eSpeak NG स्थापना र नेपाली भाषा डेटा जाँच गर्नुहोस्।")
        }
    }

    override fun onDestroy() {
        tts?.stop()
        tts?.shutdown()
        tts = null
        super.onDestroy()
    }
}
