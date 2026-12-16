package com.nepalitts.app

import android.app.Activity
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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tts = TextToSpeech(this, this)

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(24, 32, 24, 32)
        }
        val heading = TextView(this).apply {
            text = "नेपाली TTS"
            textSize = 28f
            gravity = Gravity.CENTER
            contentDescription = "नेपाली TTS एप"
        }
        status = TextView(this).apply {
            text = "नेपाली आवाज तयार हुँदैछ"
            textSize = 18f
            contentDescription = text
            setPadding(0, 20, 0, 20)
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
                if (spokenText.isEmpty()) {
                    input.error = "कृपया पहिले नेपाली पाठ लेख्नुहोस्"
                    input.requestFocus()
                } else if (tts != null) {
                    tts?.speak(spokenText, TextToSpeech.QUEUE_FLUSH, null, "nepali_speech")
                }
            }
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
        layout.addView(speakButton, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ))
        layout.addView(stopButton, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ))
        setContentView(layout)
    }

    override fun onInit(result: Int) {
        if (result == TextToSpeech.SUCCESS) {
            val languageResult = tts?.setLanguage(Locale.forLanguageTag("ne-NP"))
            status.text = if (
                languageResult == TextToSpeech.LANG_MISSING_DATA ||
                languageResult == TextToSpeech.LANG_NOT_SUPPORTED
            ) {
                "यस मोबाइलमा नेपाली आवाज उपलब्ध छैन। TTS सेटिङमा नेपाली आवाज स्थापना गर्नुहोस्।"
            } else {
                "TTS सेवा तयार छ"
            }
            status.contentDescription = status.text
        } else {
            status.text = "TTS सेवा सुरु हुन सकेन"
            status.contentDescription = status.text
        }
    }

    override fun onDestroy() {
        tts?.stop()
        tts?.shutdown()
        super.onDestroy()
    }
}
