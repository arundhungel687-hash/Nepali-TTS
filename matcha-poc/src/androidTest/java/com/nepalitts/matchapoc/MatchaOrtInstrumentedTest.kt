package com.nepalitts.matchapoc

import android.os.Debug
import android.os.SystemClock
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class MatchaOrtInstrumentedTest {
    @Test
    fun loadsPinnedGraphAndSynthesizesTwoSpeakerIdsOnAndroid() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val model = File(context.cacheDir, "matcha-nepali.onnx")
        Log.i("MatchaOrtTest", "Copying model asset")
        instrumentation.context.assets.open("matcha-nepali.onnx").use { input ->
            model.outputStream().use { output -> input.copyTo(output) }
        }
        assertTrue("Model asset missing or empty", model.length() > 100_000_000L)
        logPss("after_model_copy")

        // Synthetic valid-vocabulary sequences: runtime/ABI smoke test only.
        // These are deliberately NOT represented as Nepali G2P or quality tests.
        val tokens = longArrayOf(51,0,16,0,51,0,16,0,51,0,16,0,51,0,16,0,51,0,16,0,51,0,16,0,51,0,4)
        val seen = mutableSetOf<Long>()
        try {
            MatchaOrtRunner(model.absolutePath).use { runner ->
                logPss("after_session_init")
                for (speaker in listOf(0L, 1L)) {
                    val start = SystemClock.elapsedRealtime()
                    val samples = runner.synthesize(tokens, speaker)
                    val elapsed = (SystemClock.elapsedRealtime() - start) / 1000.0
                    val audioSeconds = samples.size / 22050.0
                    Log.i("MatchaOrtTest", "MATCHA_ANDROID_METRIC speaker=$speaker inference_seconds=$elapsed audio_seconds=$audioSeconds rtf=${elapsed / audioSeconds} samples=${samples.size}")
                    logPss("after_speaker_$speaker")
                    assertTrue("Expected waveform for speaker $speaker", samples.isNotEmpty())
                    seen += speaker
                }
            }
        } finally {
            model.delete()
        }
        assertTrue("Both test speaker IDs should execute", seen == setOf(0L, 1L))
    }

    private fun logPss(stage: String) {
        val memory = Debug.MemoryInfo()
        Debug.getMemoryInfo(memory)
        Log.i("MatchaOrtTest", "MATCHA_ANDROID_MEMORY stage=$stage total_pss_kb=${memory.totalPss} dalvik_pss_kb=${memory.dalvikPss} native_pss_kb=${memory.nativePss} other_pss_kb=${memory.otherPss}")
    }
}
