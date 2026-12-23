package com.nepalitts.app

/**
 * Isolated Nepali grapheme-to-phoneme pipeline ported from the pinned
 * Ampixa frontend. This is a testable candidate only: production TTS
 * continues to use the existing Piper phonemizer until parity and device
 * audio tests explicitly approve switching.
 */
internal object NepaliG2pFrontend {
    internal data class WordResult(
        val text: String,
        val phones: List<String>,
        val source: Source
    )

    internal enum class Source { LEXICON, SUFFIX_STRIP, RULE_G2P }

    private val wordPattern = Regex("[\\u0900-\\u0963\\u0972-\\u097F]+")

    fun phonemizeText(
        text: String,
        lexicon: Map<String, List<String>>,
        normalizeNumbers: Boolean = true
    ): List<WordResult> {
        val normalized = if (normalizeNumbers) NepaliNumberNormalizer.normalize(text) else text
        return wordPattern.findAll(normalized).map { match ->
            phonemizeWord(match.value, lexicon)
        }.toList()
    }

    fun phonemizeWord(
        word: String,
        lexicon: Map<String, List<String>>
    ): WordResult {
        // Tier 1: exact lexicon match always wins.
        val exact = lexicon[word]
        if (exact != null) {
            val phones = NepaliAksharaParser.applyAnusvaraToPhoneList(exact)
            return WordResult(
                text = word,
                phones = NepaliClearStandardProfile.rewritePhones(phones),
                source = Source.LEXICON
            )
        }

        // Tier 2: longest known case suffix with a lexicon-backed root.
        val suffixMatch = NepaliAksharaParser.findLexiconSuffixMatch(word, lexicon)
        if (suffixMatch != null) {
            val (root, suffix) = suffixMatch
            val suffixPhones = rulePhones(suffix, lexicon)
            val combined = NepaliAksharaParser.combineLexiconRootAndSuffixPhones(
                lexicon[root].orEmpty(),
                suffixPhones
            )
            return WordResult(
                text = word,
                phones = NepaliClearStandardProfile.rewritePhones(combined),
                source = Source.SUFFIX_STRIP
            )
        }

        // Tier 3: complete deterministic rule fallback.
        return WordResult(
            text = word,
            phones = NepaliClearStandardProfile.rewritePhones(rulePhones(word, lexicon)),
            source = Source.RULE_G2P
        )
    }

    private fun rulePhones(
        word: String,
        lexicon: Map<String, List<String>>
    ): List<String> {
        var units = NepaliAksharaParser.parseAksharas(word)
        units = NepaliAksharaParser.applyDiphthongContraction(units)
        units = NepaliAksharaParser.applyGemination(units)
        units = NepaliAksharaParser.applyAnusvaraContext(units)
        units = NepaliAksharaParser.applyCompoundSchwa(word, units, lexicon.keys)
        units = NepaliAksharaParser.applySchwaDeletion(word, units)
        return units.flatMap { it.phones }
    }
}
