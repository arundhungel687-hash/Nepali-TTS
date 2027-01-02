package com.nepalitts.matchapoc

import android.util.Log
import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.LongBuffer

/**
 * Isolated runner for the pinned Nepali Matcha end-to-end waveform graph.
 * This module is not a production TTS service and does not alter app voices.
 */
class MatchaOrtRunner(modelPath: String) : AutoCloseable {
    private val environment = OrtEnvironment.getEnvironment()
    private val session: OrtSession

    init {
        val options = OrtSession.SessionOptions().apply {
            setIntraOpNumThreads(2)
            setInterOpNumThreads(1)
        }
        val started = System.nanoTime()
        Log.i("MatchaOrtRunner", "Creating session; modelBytes=" + java.io.File(modelPath).length())
        try {
            session = environment.createSession(modelPath, options)
            Log.i("MatchaOrtRunner", "Session ready in " + ((System.nanoTime() - started) / 1_000_000) + " ms")
        } finally {
            options.close()
        }
        require(session.inputNames == setOf("x", "x_lengths", "scales", "spks")) {
            "Unexpected Matcha inputs: ${session.inputNames}"
        }
        require(session.outputNames.containsAll(setOf("wav", "wav_lengths"))) {
            "Unexpected Matcha outputs: ${session.outputNames}"
        }
    }

    fun synthesize(tokenIds: LongArray, speakerId: Long): FloatArray {
        require(tokenIds.isNotEmpty()) { "Token sequence must not be empty" }
        require(tokenIds.all { it in 0L..263L }) { "Token ID outside 264-symbol vocabulary" }
        require(speakerId >= 0L) { "Speaker ID must be non-negative" }

        val ids = directLong(tokenIds)
        val lengths = directLong(longArrayOf(tokenIds.size.toLong()))
        val speakers = directLong(longArrayOf(speakerId))
        val scales = directFloat(floatArrayOf(0.667f, 1.0f))

        OnnxTensor.createTensor(environment, ids, longArrayOf(1, tokenIds.size.toLong())).use { x ->
            OnnxTensor.createTensor(environment, lengths, longArrayOf(1)).use { xLengths ->
                OnnxTensor.createTensor(environment, scales, longArrayOf(2)).use { scaleTensor ->
                    OnnxTensor.createTensor(environment, speakers, longArrayOf(1)).use { spks ->
                        val feed = mapOf("x" to x, "x_lengths" to xLengths, "scales" to scaleTensor, "spks" to spks)
                        val started = System.nanoTime()
                        Log.i("MatchaOrtRunner", "Inference start; tokens=${tokenIds.size}; speaker=$speakerId")
                        session.run(feed).use { result ->
                            val elapsed = (System.nanoTime() - started) / 1_000_000
                            val wavTensor = result.get("wav").orElseThrow { IllegalStateException("No wav output") } as OnnxTensor
                            val lengthTensor = result.get("wav_lengths").orElseThrow { IllegalStateException("No wav_lengths output") } as OnnxTensor
                            val buffer: FloatBuffer = wavTensor.floatBuffer ?: error("wav is not FLOAT")
                            val samples = FloatArray(buffer.remaining())
                            buffer.get(samples)
                            val lengthBuffer = lengthTensor.longBuffer
                            val validLength = if (lengthBuffer != null && lengthBuffer.hasRemaining()) lengthBuffer.get().toInt() else samples.size
                            require(validLength in 1..samples.size) { "Invalid waveform length: $validLength / ${samples.size}" }
                            val trimmed = samples.copyOf(validLength)
                            require(trimmed.all { it.isFinite() }) { "Non-finite waveform samples" }
                            require(trimmed.any { kotlin.math.abs(it) > 1.0e-7f }) { "Silent waveform" }
                            Log.i("MatchaOrtRunner", "Inference done; ms=$elapsed; samples=$validLength; audio_seconds=${validLength / 22050.0}")
                            return trimmed
                        }
                    }
                }
            }
        }
    }

    override fun close() { session.close() }

    private fun directLong(values: LongArray): LongBuffer {
        val b = ByteBuffer.allocateDirect(values.size * Long.SIZE_BYTES).order(ByteOrder.nativeOrder()).asLongBuffer()
        b.put(values); b.flip(); return b
    }

    private fun directFloat(values: FloatArray): FloatBuffer {
        val b = ByteBuffer.allocateDirect(values.size * Float.SIZE_BYTES).order(ByteOrder.nativeOrder()).asFloatBuffer()
        b.put(values); b.flip(); return b
    }
}
