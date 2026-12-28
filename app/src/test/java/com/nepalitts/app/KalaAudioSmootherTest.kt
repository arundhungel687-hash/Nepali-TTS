package com.nepalitts.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertTrue
import org.junit.Test

class KalaAudioSmootherTest {
    @Test
    fun fadeEdgesSoftensOnlyTheBoundariesAndDoesNotMutateInput() {
        val input = FloatArray(1000) { 0.5f }
        val output = KalaAudioSmoother.fadeEdges(input, sampleRate = 22000)

        assertNotSame(input, output)
        assertEquals(0.5f, input.first(), 0f)
        assertTrue(output.first() > 0f && output.first() < 0.5f)
        assertEquals(0.5f, output[100], 0f)
        assertTrue(output.last() > 0f && output.last() < 0.5f)
    }

    @Test
    fun sentencePauseIsExactlyOneHundredMillisecondsOfSilence() {
        val pause = KalaAudioSmoother.sentencePause(22050)
        assertEquals(2205, pause.size)
        assertTrue(pause.all { it == 0f })
    }
}
