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
            File(base, NepaliModelInstaller.CHITWAN.id),
            NepaliModelInstaller.CHITWAN
        )
        val google = hasVerifiedModel(
            File(base, NepaliModelInstaller.GOOGLE.id),
            NepaliModelInstaller.GOOGLE
        )
        val kala = KalaModelInstaller.isInstalled(this)
        val available = arrayListOf<String>()
        val unavailable = arrayListOf<String>()
        if (chitwan) available.add("ne-NP-chitwan") else unavailable.add("ne-NP-chitwan")
        if (google) available.add("ne-NP-google") else unavailable.add("ne-NP-google")
        if (kala) { available.add(NepaliVoiceNames.KALA_BARSHA); available.add(NepaliVoiceNames.KALA_KALA) }
        else { unavailable.add(NepaliVoiceNames.KALA_BARSHA); unavailable.add(NepaliVoiceNames.KALA_KALA) }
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
     * Use the installer model definition as the single source of truth.
     * This prevents the Android voice-data check from drifting away from
     * the archive checksum used when the model is installed.
     */
    private fun hasVerifiedModel(
        root: File,
        model: NepaliModelInstaller.Model
    ): Boolean {
        if (!root.isDirectory) return false
        val files = root.walkTopDown().filter { it.isFile }.toList()
        val modelFile = files.firstOrNull { it.name == model.modelFile }
        val tokens = files.firstOrNull { it.name == "tokens.txt" }
        val metadata = files.firstOrNull { it.name == model.modelFile + ".json" }
        val marker = File(root, ".verified_archive_sha256")
        val verified = runCatching {
            marker.isFile && marker.readText().trim() == model.archiveSha256
        }.getOrDefault(false)
        return verified &&
            modelFile != null && modelFile.length() > 0 &&
            tokens != null && tokens.length() > 0 &&
            metadata != null && metadata.length() > 0
    }
}
