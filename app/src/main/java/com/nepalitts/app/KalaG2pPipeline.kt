package com.nepalitts.app

/**
 * Exact Kotlin text -> Ampixa G2P -> Kala token-ID adapter.
 *
 * Sentence splitting and Android audio delivery are deliberately left to the
 * service layer. This class mirrors the pinned Python smoke-input generator:
 * normalize the text, resolve every Nepali word through the approved frontend,
 * discard word-boundary markers, then add the checkpoint BOS/EOS IDs.
 */
internal object KalaG2pPipeline {
    data class EncodedText(
        val words: List<String>,
        val phones: List<String>,
        val tokenIds: List<Long>
    )

    fun encode(
        text: String,
        lexicon: Map<String, List<String>>,
        vocabulary: KalaTokenEncoder.Vocabulary
    ): EncodedText {
        require(text.isNotBlank()) { "नेपाली पाठ खाली छ" }
        val words = NepaliG2pFrontend.phonemizeText(text, lexicon)
        require(words.isNotEmpty()) { "नेपाली पाठबाट कुनै शब्द पहिचान भएन" }

        val phones = words.flatMap { it.phones }
            .filterNot { it == "." || it == "|" }
        require(phones.isNotEmpty()) { "नेपाली पाठबाट कुनै ध्वनि पहिचान भएन" }

        val tokenIds = KalaTokenEncoder.encode(
            phones,
            vocabulary.phonemeIdMap,
            vocabulary.numSymbols
        )
        return EncodedText(
            words = words.map { it.text },
            phones = phones,
            tokenIds = tokenIds
        )
    }
}
