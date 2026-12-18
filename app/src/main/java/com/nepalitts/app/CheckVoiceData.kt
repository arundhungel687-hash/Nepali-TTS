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
        val chitwan = hasVerifiedModel(
            File(base, "chitwan"),
            "ne_NP-chitwan-medium.onnx",
            "65fa157c090844bbe5b38c1c3e4321535f569fdbb526c08aaa2ad22c09d51279"
        )
        val google = hasVerifiedModel(
            File(base, "google"),
            "ne_NP-google-medium.onnx",
            "73c1e093451867779ec2b55cc3666de2db058019a2e7760e8c8f294a42caca2a"
        )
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

    /**
     * Android's voice-data check must use the same integrity marker as the installer.
     * Merely finding non-empty files can incorrectly advertise a partial/corrupt download
     * as an installed voice to TalkBack and other TTS clients.
     */
    private fun hasVerifiedModel(root: File, modelName: String, expectedArchiveSha256: String): Boolean {
        if (!root.isDirectory) return false
        val files = root.walkTopDown().filter { it.isFile }.toList()
        val model = files.firstOrNull { it.name == modelName }
        val tokens = files.firstOrNull { it.name == "tokens.txt" }
        val metadata = files.firstOrNull { it.name == "$modelName.json" }
        val marker = File(root, ".verified_archive_sha256")
        val verified = runCatching { marker.isFile && marker.readText().trim() == expectedArchiveSha256 }
            .getOrDefault(false)
        return verified &&
            model != null && model.length() > 0 &&
            tokens != null && tokens.length() > 0 &&
            metadata != null && metadata.length() > 0
    }
}
