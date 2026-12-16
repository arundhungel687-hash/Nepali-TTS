package com.nepalitts.app

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.view.Gravity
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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tts = TextToSpeech(this, this)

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
        status = TextView(this).apply {
            text = "नेपाली आवाज जाँच हुँदैछ"
            textSize = 18f
            contentDescription = text
            setPadding(0, 16, 0, 16)
        }
        input = EditText(this).apply {
            hint = "यहाँ नेपाली लेख्नुहोस्"
            textSize = 20f
            minLines = 4
            gravity = Gravity.TOP
            setSingleLine(false)
            contentDescription = "नेपाली पाठ लेख्ने ठाउँ"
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
                    }
                    !nepaliReady -> status.text =
                        "नेपाली आवाज उपलब्ध छैन। पहिले TTS सेटिङबाट नेपाली आवाज खोजेर स्थापना गर्नुहोस्।"
                    else -> tts?.speak(
                        spokenText,
                        TextToSpeech.QUEUE_FLUSH,
                        null,
                        "nepali_speech"
                    )
                }
                status.contentDescription = status.text
            }
        }
        val installButton = Button(this).apply {
            text = "नेपाली आवाज स्थापना गर्ने प्रयास गर्नुहोस्"
            textSize = 18f
            contentDescription = "नेपाली आवाज स्थापना गर्ने प्रयास गर्नुहोस्"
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
            contentDescription = "फोनको TTS सेटिङ खोल्नुहोस्"
            setOnClickListener { openTtsSettings() }
        }
        val stopButton = Button(this).apply {
            text = "आवाज बन्द गर्नुहोस्"
            textSize = 20f
            contentDescription = "आवाज बन्द गर्नुहोस्"
            setOnClickListener { tts?.stop() }
        }

        layout.addView(heading, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ))
        layout.addView(status)
        layout.addView(input, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
        ))
        layout.addView(speakButton, fullWidthParams())
        layout.addView(installButton, fullWidthParams())
        layout.addView(settingsButton, fullWidthParams())
        layout.addView(stopButton, fullWidthParams())
        setContentView(layout)
    }

    private fun fullWidthParams() = LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
    )

    private fun openTtsSettings() {
        try {
            startActivity(Intent("com.android.settings.TTS_SETTINGS"))
        } catch (_: Exception) {
            status.text = "फोनको Settings खोलेर Accessibility वा General management भित्र Text-to-speech खोज्नुहोस्।"
            status.contentDescription = status.text
        }
    }

    override fun onInit(result: Int) {
        if (result == TextToSpeech.SUCCESS) {
            val languageResult = tts?.setLanguage(Locale.forLanguageTag("ne-NP"))
            nepaliReady = languageResult != null && languageResult >= TextToSpeech.LANG_AVAILABLE
            status.text = if (nepaliReady) {
                "नेपाली आवाज उपलब्ध छ। अब नेपालीमा पढ्नुहोस् थिच्नुहोस्।"
            } else {
                "यस मोबाइलमा नेपाली आवाज उपलब्ध छैन। तलको TTS सेटिङबाट नेपाली आवाज खोज्नुहोस्।"
            }
        } else {
            nepaliReady = false
            status.text = "TTS सेवा सुरु हुन सकेन। फोनको TTS सेटिङ जाँच गर्नुहोस्।"
        }
        status.contentDescription = status.text
    }

    override fun onDestroy() {
        tts?.stop()
        tts?.shutdown()
        super.onDestroy()
    }
}
