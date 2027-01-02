package com.nepalitts.app

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.LongBuffer

/**
 * Direct ONNX Runtime adapter for Kala's integer-token graph.
 *
 * Sherpa's phonemeCodepoints path cannot represent Kala's multi-character
 * phones. This runner accepts the exact integer IDs produced by
 * KalaTokenEncoder and deliberately owns no text/G2P policy.
 */
internal class KalaOrtRunner(modelPath: String) : AutoCloseable {
    private val environment = OrtEnvironment.getEnvironment()
    private val session: OrtSession

    init {
        val options = OrtSession.SessionOptions().apply {
            setIntraOpNumThreads(2)
            setInterOpNumThreads(1)
        }
        try {
            session = environment.createSession(modelPath, options)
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
     * Run one already-tokenized sentence and return mono float PCM at 22.05 kHz.
     * A slightly lower latent-noise scale than the checkpoint default is used
     * to reduce breathy/grainy variation while retaining the trained voice.
     */
    fun synthesize(
        tokenIds: LongArray,
        speakerId: Long,
        noiseScale: Float = 0.20f,
        lengthScale: Float = 1.0f,
        noiseW: Float = 0.45f
    ): FloatArray {
        require(tokenIds.size >= 3) { "Kala token sequence must contain BOS, phone(s), EOS" }
        require(speakerId in 0L..5L) { "Kala speaker ID is outside the checkpoint" }
        require(noiseScale.isFinite() && lengthScale.isFinite() && noiseW.isFinite())
        require(noiseScale >= 0f && lengthScale > 0f && noiseW >= 0f)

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
                        session.run(inputs).use { result ->
                            val waveform = result.get("output").orElseThrow {
                                IllegalStateException("Kala graph returned no waveform")
                            } as? OnnxTensor ?: error("Kala waveform output is not a tensor")
                            val buffer: FloatBuffer = waveform.floatBuffer
                                ?: error("Kala waveform output is not FLOAT")
                            val samples = FloatArray(buffer.remaining())
                            buffer.get(samples)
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
            .order(ByteOrder.nativeOrder()).asLongBuffer()
        buffer.put(values)
        buffer.flip()
        return buffer
    }

    private fun directFloatBuffer(values: FloatArray): FloatBuffer {
        val buffer = ByteBuffer.allocateDirect(values.size * Float.SIZE_BYTES)
            .order(ByteOrder.nativeOrder()).asFloatBuffer()
        buffer.put(values)
        buffer.flip()
        return buffer
    }
}
