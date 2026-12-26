package com.nepalitts.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NepaliVoiceNamesTest {
    @Test
    fun mapsExistingVoices() {
        assertEquals(NepaliTtsEngine.VOICE_CHITWAN, NepaliVoiceNames.modelFor(NepaliVoiceNames.CHITWAN))
        assertEquals(NepaliTtsEngine.VOICE_GOOGLE, NepaliVoiceNames.modelFor(NepaliVoiceNames.GOOGLE))
    }

    @Test
    fun mapsAllEighteenSetoBaghSpeakersAndRoundTripsNames() {
        for (speaker in 0..17) {
            val name = NepaliVoiceNames.setoBaghName(speaker)
            assertEquals(NepaliTtsEngine.VOICE_SETO_BAGH, NepaliVoiceNames.modelFor(name))
            assertEquals(speaker, NepaliVoiceNames.speakerFor(name))
        }
    }

    @Test
    fun rejectsMalformedOrOutOfRangeSetoBaghNames() {
        assertNull(NepaliVoiceNames.modelFor(null))
        assertNull(NepaliVoiceNames.modelFor("ne-NP-seto-bagh-18"))
        assertNull(NepaliVoiceNames.speakerFor("ne-NP-seto-bagh-1"))
        assertNull(NepaliVoiceNames.speakerFor("ne-NP-seto-bagh-xx"))
        assertNull(NepaliVoiceNames.modelFor("ne-NP-unknown"))
    }
}
