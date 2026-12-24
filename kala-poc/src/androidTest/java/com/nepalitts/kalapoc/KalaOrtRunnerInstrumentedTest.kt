package com.nepalitts.kalapoc

import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class KalaOrtRunnerInstrumentedTest {
    @Test
    fun loadsPinnedCheckpointAndProducesFiniteWaveformOnAndroid() {
        Log.i("KalaOrtTest", "Starting checkpoint asset copy")
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val modelFile = File(context.cacheDir, "kala.onnx")
        instrumentation.context.assets.open("kala.onnx").use { input ->
            modelFile.outputStream().use { output -> input.copyTo(output) }
        }

        Log.i("KalaOrtTest", "Checkpoint copied; creating ONNX session")
        KalaOrtRunner(modelFile.absolutePath).use { runner ->
            Log.i("KalaOrtTest", "ONNX session created; starting inference")
            // Valid in-range IDs exercise the graph/runtime path. Full Nepali
            // phonemizer parity is a separate gate before production integration.
            val samples = runner.synthesize(
                tokenIds = longArrayOf(1L, 17L, 2L),
                speakerId = 2L
            )
            Log.i("KalaOrtTest", "Inference returned ${samples.size} samples")
            assertTrue("Expected a non-empty waveform", samples.isNotEmpty())
            assertTrue("Expected finite waveform samples", samples.all { it.isFinite() })
            assertTrue("Expected audible non-zero output", samples.any { kotlin.math.abs(it) > 1.0e-7f })
        }

        modelFile.delete()
        Log.i("KalaOrtTest", "Kala inference instrumentation test completed")
    }
}
