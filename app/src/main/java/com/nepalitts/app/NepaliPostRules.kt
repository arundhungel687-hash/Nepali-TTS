package com.nepalitts.app

/**
 * Small, independently tested post-phonemization rules.
 *
 * This is not the complete Ampixa word-level G2P pipeline. Rules are kept
 * separate so they can be validated before being connected to speech output.
 */
internal object NepaliPostRules {
    private val repeatedViramaConsonant = Regex("([\\u0900-\\u0939][\\u093C]?)्\\1")

    /**
     * Collapse identical consonants joined by virama into a length-marked
     * phone (for example क्क: k k ax -> k: ax).
     *
     * Only a directly repeated orthographic consonant across virama triggers
     * this rule; repeated phones elsewhere in a word are left untouched.
     */
    fun applyGemination(text: String, basePhones: List<String>): List<String> {
        if (!repeatedViramaConsonant.containsMatchIn(text)) return basePhones
        val result = basePhones.toMutableList()
        var i = 0
        while (i + 1 < result.size) {
            if (result[i] == result[i + 1] && result[i] != "." &&
                result[i].isNotBlank()) {
                result[i] = result[i] + ":"
                result.removeAt(i + 1)
                i++
            } else {
                i++
            }
        }
        return result
    }
}
