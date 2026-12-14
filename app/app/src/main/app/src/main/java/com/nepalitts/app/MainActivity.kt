package com.nepalitts.app

import android.app.Activity
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import java.util.Locale

class MainActivity : Activity(), TextToSpeech.OnInitListener {

private var tts: TextToSpeech? = null
private lateinit var input: EditText
private lateinit var status: android.widget.TextView

override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)

    tts = TextToSpeech(this, this)

    val layout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER
        setPadding(24, 32, 24, 32)
        contentDescription = "नेपाली TTS मुख्य स्क्रिन"
    }

    val heading = android.widget.TextView(this).apply {
        text = "नेपाली TTS"
        textSize = 30f
        gravity = Gravity.CENTER
        contentDescription = "नेपाली TTS"
    }

    status = android.widget.TextView(this).apply {
        text = "नेपाली आवाज तयार हुँदैछ"
        textSize = 18f
        contentDescription = text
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
            val text = input.text.toString().trim()
            if (text.isNotEmpty()) {
                tts?.speak(
                    text,
                    TextToSpeech.QUEUE_FLUSH,
                    null,
                    "nepali_speech"
                )
            } else {
                input.error = "कृपया पहिले नेपाली लेख्नुहोस्"
            }
        }
    }

    val stopButton = Button(this).apply {
        text = "आवाज बन्द गर्नुहोस्"
        textSize = 20f
        contentDescription = "आवाज बन्द गर्नुहोस्"
        setOnClickListener {
            tts?.stop()
        }
    }

    layout.addView(heading)
    layout.addView(status)
    layout.addView(input, LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,
        220
    ))
    layout.addView(speakButton)
    layout.addView(stopButton)

    setContentView(layout)
}

override fun onInit(result: Int) {
    if (result == TextToSpeech.SUCCESS) {
        val languageResult = tts?.setLanguage(
            Locale.forLanguageTag("ne-NP")
        )

        status.text = if (
            languageResult == TextToSpeech.LANG_MISSING_DATA ||
            languageResult == TextToSpeech.LANG_NOT_SUPPORTED
        ) {
            "यस मोबाइलमा नेपाली आवाज उपलब्ध छैन"
        } else {
            "TTS सेवा तयार छ"
        }
    } else {
        status.text = "TTS सेवा सुरु हुन सकेन"
    }
}

override fun onDestroy() {
    tts?.stop()
    tts?.shutdown()
    super.onDestroy()
}

}
