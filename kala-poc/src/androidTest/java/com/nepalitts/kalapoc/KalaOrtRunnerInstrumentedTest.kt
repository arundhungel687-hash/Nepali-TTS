package com.nepalitts.kalapoc

import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.json.JSONArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class KalaOrtRunnerInstrumentedTest {
    @Test
    fun synthesizesMultipleRealNepaliSentencesWithBothKalaSpeakersOnAndroid() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val fixtureText = instrumentation.context.assets.open("kala-smoke-input.json")
            .bufferedReader(Charsets.UTF_8).use { it.readText() }
        val fixtures = JSONArray(fixtureText)
        assertEquals("Expected two sentences for two speakers", 4, fixtures.length())

        Log.i("KalaOrtTest", "Reading model asset; model copy starting")
        val modelFile = File(context.cacheDir, "kala.onnx")
        instrumentation.context.assets.open("kala.onnx").use { source ->
            modelFile.outputStream().use { output -> source.copyTo(output) }
        }

        Log.i("KalaOrtTest", "Model copy finished; bytes=" + modelFile.length())
        val seenSpeakers = mutableSetOf<Long>()
        val seenTexts = mutableSetOf<String>()
        try {
            Log.i("KalaOrtTest", "Constructing KalaOrtRunner")
            KalaOrtRunner(modelFile.absolutePath).use { runner ->
                Log.i("KalaOrtTest", "KalaOrtRunner constructed; beginning fixtures")
                for (index in 0 until fixtures.length()) {
                    val input = fixtures.getJSONObject(index)
                    val text = input.getString("text")
                    val phones = input.getJSONArray("phones")
                    val ids = input.getJSONArray("token_ids")
                    val tokenIds = LongArray(ids.length()) { ids.getLong(it) }
                    val speakerId = input.getLong("speaker_id")

                    assertTrue("Expected a non-empty Nepali sentence", text.isNotBlank())
                    assertTrue("Expected G2P to produce phones", phones.length() > 0)
                    assertTrue("Expected BOS, phones, and EOS", tokenIds.size >= 3)
                    assertTrue("Expected Barsha or Kala speaker ID", speakerId == 1L || speakerId == 2L)

                    Log.i("KalaOrtTest", "Synthesizing sentence " + (index + 1) +
                        "/" + fixtures.length() + ", speaker=" + speakerId +
                        ", phones=" + phones.length() + ", tokens=" + tokenIds.size)
                    val inferenceStartedAt = android.os.SystemClock.elapsedRealtime()
                    val samples = runner.synthesize(tokenIds = tokenIds, speakerId = speakerId)
                    val inferenceSeconds =
                        (android.os.SystemClock.elapsedRealtime() - inferenceStartedAt) / 1000.0
                    val audioSeconds = samples.size / 22050.0
                    val realTimeFactor = inferenceSeconds / audioSeconds
                    Log.i(
                        "KalaOrtTest",
                        "Inference finished: sentence=" + (index + 1) +
                            ", speaker=" + speakerId +
                            ", inference_seconds=" + inferenceSeconds +
                            ", audio_seconds=" + audioSeconds +
                            ", real_time_factor=" + realTimeFactor +
                            ", samples=" + samples.size
                    )
                    // Android instrumentation logcat is not consistently included
                    // in hosted-runner job output. Mirror metrics to stdout so CI
                    // retains per-sentence latency and RTF for device-readiness review.
                    println(
                        "KALA_INFERENCE_METRIC sentence=" + (index + 1) +
                            " speaker=" + speakerId +
                            " inference_seconds=" + inferenceSeconds +
                            " audio_seconds=" + audioSeconds +
                            " real_time_factor=" + realTimeFactor +
                            " samples=" + samples.size
                    )
                    assertTrue("Expected a non-empty waveform for " + text + " / speaker " + speakerId, samples.isNotEmpty())
                    assertTrue("Expected finite waveform samples", samples.all { it.isFinite() })
                    assertTrue("Expected non-zero waveform output", samples.any { kotlin.math.abs(it) > 1.0e-7f })

                    seenSpeakers += speakerId
                    seenTexts += text
                }
            }
            assertEquals(setOf(1L, 2L), seenSpeakers)
            assertEquals(2, seenTexts.size)
        } finally {
            modelFile.delete()
        }
        Log.i("KalaOrtTest", "Multi-sentence, two-speaker Android inference test completed")
    }
}
