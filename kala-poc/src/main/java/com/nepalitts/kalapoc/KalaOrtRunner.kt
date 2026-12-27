package com.nepalitts.kalapoc

import android.util.Log
import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.LongBuffer

/**
 * Direct ONNX Runtime runner for the pinned Kala graph.
 *
 * This class is confined to :kala-poc. The production Android TTS service
 * and its Sherpa/Piper runtime do not depend on this module.
 */
class KalaOrtRunner(modelPath: String) : AutoCloseable {
    private val environment = OrtEnvironment.getEnvironment()
    private val session: OrtSession

    init {
        val options = OrtSession.SessionOptions().apply {
            // Keep CPU usage predictable on software-emulated CI devices.
            setIntraOpNumThreads(2)
            setInterOpNumThreads(1)
        }
        val initStarted = System.nanoTime()
        Log.i("KalaOrtRunner", "Creating ONNX session; modelBytes=" + java.io.File(modelPath).length())
        try {
            session = environment.createSession(modelPath, options)
            Log.i("KalaOrtRunner", "ONNX session ready in " + ((System.nanoTime() - initStarted) / 1_000_000) + " ms")
        } finally {
            options.close()
        }
        val requiredInputs = setOf("input", "input_lengths", "scales", "sid")
        require(session.inputNames == requiredInputs) {
            "Unexpected Kala ONNX inputs: ${session.inputNames}"
        }
        require("output" in session.outputNames) {
            "Kala ONNX graph does not expose waveform output"
        }
    }

    /**
     * Runs one sentence. tokenIds must already be encoded using the exact
     * checkpoint phoneme_id_map, including BOS and EOS.
     */
    fun synthesize(
        tokenIds: LongArray,
        speakerId: Long,
        noiseScale: Float = 0.667f,
        lengthScale: Float = 1.0f,
        noiseW: Float = 0.8f
    ): FloatArray {
        require(tokenIds.size >= 3) { "Token sequence must contain BOS, phone(s), EOS" }
        require(speakerId in 0L..5L) { "Speaker ID is outside the six-speaker checkpoint" }
        require(noiseScale.isFinite() && lengthScale.isFinite() && noiseW.isFinite()) {
            "Inference scales must be finite"
        }
        require(noiseScale >= 0f && lengthScale > 0f && noiseW >= 0f) {
            "Inference scales are outside valid ranges"
        }

        val idsBuffer = directLongBuffer(tokenIds)
        val lengthBuffer = directLongBuffer(longArrayOf(tokenIds.size.toLong()))
        val sidBuffer = directLongBuffer(longArrayOf(speakerId))
        val scalesBuffer = directFloatBuffer(floatArrayOf(noiseScale, lengthScale, noiseW))

        OnnxTensor.createTensor(environment, idsBuffer, longArrayOf(1, tokenIds.size.toLong())).use { ids ->
            OnnxTensor.createTensor(environment, lengthBuffer, longArrayOf(1)).use { lengths ->
                OnnxTensor.createTensor(environment, scalesBuffer, longArrayOf(3)).use { scales ->
                    OnnxTensor.createTensor(environment, sidBuffer, longArrayOf(1)).use { sid ->
                        val inputs = mapOf(
                            "input" to ids,
                            "input_lengths" to lengths,
                            "scales" to scales,
                            "sid" to sid
                        )
                        val inferenceStarted = System.nanoTime()
                        Log.i("KalaOrtRunner", "Starting ONNX inference; tokens=" + tokenIds.size + ", speaker=" + speakerId)
                        session.run(inputs).use { result ->
                            Log.i("KalaOrtRunner", "ONNX inference finished in " + ((System.nanoTime() - inferenceStarted) / 1_000_000) + " ms")
                            val waveformTensor = result.get("output").orElseThrow {
                                IllegalStateException("Kala graph returned no waveform")
                            } as? OnnxTensor ?: error("Kala waveform output is not a tensor")
                            val waveformBuffer: FloatBuffer = waveformTensor.floatBuffer
                                ?: error("Kala waveform output is not FLOAT")
                            val samples = FloatArray(waveformBuffer.remaining())
                            waveformBuffer.get(samples)
                            require(samples.isNotEmpty() && samples.all { it.isFinite() }) {
                                "Kala produced empty or non-finite waveform data"
                            }
                            return samples
                        }
                    }
                }
            }
        }
    }

    override fun close() {
        session.close()
    }

    private fun directLongBuffer(values: LongArray): LongBuffer {
        val buffer = ByteBuffer.allocateDirect(values.size * Long.SIZE_BYTES)
            .order(ByteOrder.nativeOrder())
            .asLongBuffer()
        buffer.put(values)
        buffer.flip()
        return buffer
    }

    private fun directFloatBuffer(values: FloatArray): FloatBuffer {
        val buffer = ByteBuffer.allocateDirect(values.size * Float.SIZE_BYTES)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
        buffer.put(values)
        buffer.flip()
        return buffer
    }
}
