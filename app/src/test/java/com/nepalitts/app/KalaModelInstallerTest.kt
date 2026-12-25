package com.nepalitts.app

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class KalaModelInstallerTest {
    @Test
    fun pinnedCheckpointConfigPassesInstallerValidation() {
        val stream = javaClass.classLoader?.getResourceAsStream("kala-config.json")
            ?: error("CI must provide the pinned Kala config fixture")
        val json = stream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        assertTrue(KalaModelInstaller.validateConfigText(json))
    }

    @Test
    fun installerRejectsCorruptedConfig() {
        val stream = javaClass.classLoader?.getResourceAsStream("kala-config.json")
            ?: error("CI must provide the pinned Kala config fixture")
        val json = stream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        val corrupted = json.replace("\"num_symbols\": 173", "\"num_symbols\": 172")
            .replace("\"num_symbols\":173", "\"num_symbols\":172")
        assertFalse(KalaModelInstaller.validateConfigText(corrupted))
    }
}
