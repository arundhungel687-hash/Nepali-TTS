package com.nepalitts.app
/** Stable Android voice-name mapping for supported Nepali voices. */
internal object NepaliVoiceNames {
 const val CHITWAN = "ne-NP-chitwan"
 const val GOOGLE = "ne-NP-google"
 const val KALA_BARSHA = "ne-NP-kala-barsha"
 const val KALA_KALA = "ne-NP-kala-kala"
 fun modelFor(name: String?): String? = when (name) {
  CHITWAN -> NepaliTtsEngine.VOICE_CHITWAN
  GOOGLE -> NepaliTtsEngine.VOICE_GOOGLE
  KALA_BARSHA -> NepaliTtsEngine.VOICE_KALA_BARSHA
  KALA_KALA -> NepaliTtsEngine.VOICE_KALA_KALA
  else -> null
 }
 fun nameFor(model: String): String? = when (model) {
  NepaliTtsEngine.VOICE_CHITWAN -> CHITWAN
  NepaliTtsEngine.VOICE_GOOGLE -> GOOGLE
  NepaliTtsEngine.VOICE_KALA_BARSHA -> KALA_BARSHA
  NepaliTtsEngine.VOICE_KALA_KALA -> KALA_KALA
  else -> null
 }
}
