package com.nepalitts.app

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.speech.tts.TextToSpeech
import java.io.File

class CheckVoiceData : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val base = File(filesDir, "voices")
        val chitwan = hasModel(File(base, "chitwan"), "ne_NP-chitwan-medium.onnx")
        val google = hasModel(File(base, "google"), "ne_NP-google-medium.onnx")
        val available = arrayListOf<String>()
        val unavailable = arrayListOf<String>()
        if (chitwan) available.add("ne-NP-chitwan") else unavailable.add("ne-NP-chitwan")
        if (google) available.add("ne-NP-google") else unavailable.add("ne-NP-google")
        val result = Intent().apply {
            putStringArrayListExtra(TextToSpeech.Engine.EXTRA_AVAILABLE_VOICES, available)
            putStringArrayListExtra(TextToSpeech.Engine.EXTRA_UNAVAILABLE_VOICES, unavailable)
        }
        setResult(
            if (available.isNotEmpty()) TextToSpeech.Engine.CHECK_VOICE_DATA_PASS
            else TextToSpeech.Engine.CHECK_VOICE_DATA_FAIL,
            result
        )
        finish()
    }

    private fun hasModel(root: File, modelName: String): Boolean {
        if (!root.isDirectory) return false
        val files = root.walkTopDown().filter { it.isFile }.toList()
        val model = files.firstOrNull { it.name == modelName }
        val tokens = files.firstOrNull { it.name == "tokens.txt" }
        val metadata = files.firstOrNull { it.name == "$modelName.json" }
        return model != null && model.length() > 0 &&
            tokens != null && tokens.length() > 0 &&
            metadata != null && metadata.length() > 0
    }
}
