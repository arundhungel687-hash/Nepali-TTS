package com.nepalitts.app

/** Stable Android voice-name mapping shared by service discovery and tests. */
internal object NepaliVoiceNames {
    const val CHITWAN = "ne-NP-chitwan"
    const val GOOGLE = "ne-NP-google"
    private const val SETO_BAGH_PREFIX = "ne-NP-seto-bagh-"

    fun modelFor(name: String?): String? = when {
        name == CHITWAN -> NepaliTtsEngine.VOICE_CHITWAN
        name == GOOGLE -> NepaliTtsEngine.VOICE_GOOGLE
        speakerFor(name) != null -> NepaliTtsEngine.VOICE_SETO_BAGH
        else -> null
    }

    fun speakerFor(name: String?): Int? {
        if (name == null || !name.startsWith(SETO_BAGH_PREFIX)) return null
        val suffix = name.removePrefix(SETO_BAGH_PREFIX)
        if (suffix.length != 2 || suffix.any { !it.isDigit() }) return null
        return suffix.toIntOrNull()?.takeIf { it in 0..17 }
    }

    fun setoBaghName(speaker: Int): String =
        SETO_BAGH_PREFIX + speaker.coerceIn(0, 17).toString().padStart(2, '0')
}
