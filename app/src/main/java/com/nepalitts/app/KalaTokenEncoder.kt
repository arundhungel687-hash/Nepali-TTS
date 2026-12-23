package com.nepalitts.app

/**
 * Exact token-ID adapter for the isolated Kala ONNX proof of concept.
 *
 * The pinned training preprocessor maps each whole phone string through
 * config.json's phoneme_id_map, drops "." and "|", and adds "^" / "$".
 * This deliberately does not use Sherpa's codepoint tokenization.
 */
internal object KalaTokenEncoder {
    private const val BOS = "^"
    private const val EOS = "$"
    private val ignoredFrontendMarkers = setOf(".", "|")

    fun encode(
        phones: List<String>,
        phonemeIdMap: Map<String, List<Int>>,
        numSymbols: Int
    ): List<Long> {
        require(numSymbols > 0) { "numSymbols must be positive" }

        val bosId = singleId(BOS, phonemeIdMap, numSymbols)
        val eosId = singleId(EOS, phonemeIdMap, numSymbols)
        val encoded = ArrayList<Long>(phones.size + 2)
        encoded += bosId.toLong()

        for (phone in phones) {
            if (phone in ignoredFrontendMarkers) continue
            require(phone != BOS && phone != EOS) {
                "Frontend phone sequence must not contain reserved BOS/EOS markers"
            }
            encoded += singleId(phone, phonemeIdMap, numSymbols).toLong()
        }

        require(encoded.size > 1) { "Frontend produced no encodable phones" }
        encoded += eosId.toLong()
        return encoded
    }

    private fun singleId(
        token: String,
        phonemeIdMap: Map<String, List<Int>>,
        numSymbols: Int
    ): Int {
        val ids = phonemeIdMap[token]
            ?: throw IllegalArgumentException("Checkpoint token map is missing '$token'")
        require(ids.size == 1) {
            "Checkpoint token '$token' must map to exactly one ID; found ${ids.size}"
        }
        val id = ids.single()
        require(id in 0 until numSymbols) {
            "Checkpoint token '$token' has out-of-range ID $id (numSymbols=$numSymbols)"
        }
        return id
    }
}
