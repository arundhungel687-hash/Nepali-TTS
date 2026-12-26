package com.nepalitts.app
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
class NepaliVoiceNamesTest {
 @Test fun supportedVoicesMap() {
  assertEquals(NepaliTtsEngine.VOICE_CHITWAN,NepaliVoiceNames.modelFor(NepaliVoiceNames.CHITWAN))
  assertEquals(NepaliTtsEngine.VOICE_GOOGLE,NepaliVoiceNames.modelFor(NepaliVoiceNames.GOOGLE))
 }
 @Test fun legacySetoBaghVoicesAreNotExposed() {
  assertNull(NepaliVoiceNames.modelFor("ne-NP-seto-bagh-00"))
  assertNull(NepaliVoiceNames.modelFor("ne-NP-seto-bagh-18"))
 }
}
