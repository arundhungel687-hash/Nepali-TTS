package com.nepalitts.app

/** Stable Android voice-name mapping for supported Nepali voices. */
internal object NepaliVoiceNames {
    const val CHITWAN = "ne-NP-chitwan"
    const val GOOGLE = "ne-NP-google"
    fun modelFor(name: String?): String? = when (name) {
        CHITWAN -> NepaliTtsEngine.VOICE_CHITWAN
        GOOGLE -> NepaliTtsEngine.VOICE_GOOGLE
        else -> null
    }
}
