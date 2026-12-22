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
     * The prefix is parsed to locate each exact consonant pair in the phone
     * list; unrelated repeated sounds elsewhere in the word are not changed.
     */
    fun applyGemination(text: String, basePhones: List<String>): List<String> {
        val matches = repeatedViramaConsonant.findAll(text).toList()
        if (matches.isEmpty()) return basePhones
        val result = basePhones.toMutableList()
        for (match in matches.asReversed()) {
            val prefix = text.substring(0, match.range.first)
            val phoneIndex = NepaliAksharaParser.parseBasePhones(prefix).size
            if (phoneIndex + 1 < result.size &&
                result[phoneIndex] == result[phoneIndex + 1]) {
                result[phoneIndex] = result[phoneIndex] + ":"
                result.removeAt(phoneIndex + 1)
            }
        }
        return result
    }
}
