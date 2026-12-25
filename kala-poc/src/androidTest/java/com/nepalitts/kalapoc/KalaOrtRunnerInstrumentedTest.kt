package com.nepalitts.kalapoc

import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class KalaOrtRunnerInstrumentedTest {
    @Test
    fun loadsPinnedCheckpointAndSynthesizesRealNepaliG2pTokensOnAndroid() {
        Log.i("KalaOrtTest", "Reading pinned Python G2P token fixture")
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val fixture = instrumentation.context.assets.open("kala-smoke-input.json")
            .bufferedReader(Charsets.UTF_8).use { it.readText() }
        val input = JSONObject(fixture)
        assertEquals("चार", input.getString("text"))
        assertEquals("lexicon", input.getString("source"))
        val phones = input.getJSONArray("phones")
        assertEquals(listOf("ch", "aa", "r"), (0 until phones.length()).map { phones.getString(it) })
        val ids = input.getJSONArray("token_ids")
        val tokenIds = LongArray(ids.length()) { ids.getLong(it) }
        val speakerId = input.getLong("speaker_id")
        Log.i("KalaOrtTest", "Using phones=\u0024{phones} and \u0024{tokenIds.size} checkpoint token IDs")

        val modelFile = File(context.cacheDir, "kala.onnx")
        instrumentation.context.assets.open("kala.onnx").use { source ->
            modelFile.outputStream().use { output -> source.copyTo(output) }
        }

        Log.i("KalaOrtTest", "Checkpoint copied; creating ONNX session")
        KalaOrtRunner(modelFile.absolutePath).use { runner ->
            Log.i("KalaOrtTest", "ONNX session created; running real Nepali-token inference")
            val samples = runner.synthesize(tokenIds = tokenIds, speakerId = speakerId)
            Log.i("KalaOrtTest", "Inference returned \u0024{samples.size} samples")
            assertTrue("Expected a non-empty waveform", samples.isNotEmpty())
            assertTrue("Expected finite waveform samples", samples.all { it.isFinite() })
            assertTrue("Expected non-zero waveform output", samples.any { kotlin.math.abs(it) > 1.0e-7f })
        }

        modelFile.delete()
        Log.i("KalaOrtTest", "Kala real Nepali-token Android smoke test completed")
    }
}
