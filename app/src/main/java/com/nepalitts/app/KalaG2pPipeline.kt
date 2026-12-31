package com.nepalitts.app

/**
 * Text -> pinned Nepali G2P -> Kala v0.4 token IDs.
 *
 * Kala v0.4 has dedicated punctuation tokens. Preserve commas, danda,
 * periods, questions and exclamations rather than silently dropping them.
 */
internal object KalaG2pPipeline {
    data class EncodedText(
        val words: List<String>,
        val phones: List<String>,
        val tokenIds: List<Long>
    )

    private val punctuationTokens = mapOf(
        "," to "<comma>",
        "،" to "<comma>",
        "।" to "<period>",
        "." to "<period>",
        "?" to "<question>",
        "!" to "<exclaim>"
    )

    fun encode(
        text: String,
        lexicon: Map<String, List<String>>,
        vocabulary: KalaTokenEncoder.Vocabulary
    ): EncodedText {
        require(text.isNotBlank()) { "नेपाली पाठ खाली छ" }

        // Expand digit groups before punctuation splitting, so a grouping comma
        // in 27,200 or २७,२०० is not mistaken for a spoken pause.
        val preparedText = NepaliNumberNormalizer.normalize(text)
        val words = mutableListOf<String>()
        val tokens = mutableListOf<String>()
        val chunks = Regex("([,،।.!?])").split(preparedText)
        val punctuation = Regex("([,،।.!?])").findAll(preparedText).map { it.value }.toList()

        for (index in chunks.indices) {
            val chunk = chunks[index]
            if (chunk.isNotBlank()) {
                val spokenWords = NepaliG2pFrontend.phonemizeText(chunk, lexicon)
                words += spokenWords.map { it.text }
                tokens += spokenWords.flatMap { it.phones }
                    .filterNot { it == "." || it == "|" }
            }
            if (index < punctuation.size) {
                val token = punctuationTokens[punctuation[index]]
                    ?: error("असमर्थित विरामचिह्न: ${punctuation[index]}")
                // Fail early if a mismatched/old checkpoint is accidentally installed.
                require(vocabulary.phonemeIdMap.containsKey(token)) {
                    "Kala v0.4 token तालिकामा '$token' उपलब्ध छैन"
                }
                tokens += token
            }
        }

        require(words.isNotEmpty()) { "नेपाली पाठबाट कुनै शब्द पहिचान भएन" }
        val spokenTokens = tokens.filterNot { it == "." || it == "|" }
        require(spokenTokens.isNotEmpty()) { "नेपाली पाठबाट कुनै ध्वनि पहिचान भएन" }

        val tokenIds = KalaTokenEncoder.encode(
            spokenTokens,
            vocabulary.phonemeIdMap,
            vocabulary.numSymbols
        )
        return EncodedText(
            words = words,
            phones = spokenTokens,
            tokenIds = tokenIds
        )
    }
}
