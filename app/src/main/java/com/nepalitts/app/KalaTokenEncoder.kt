package com.nepalitts.app

import org.json.JSONArray
import org.json.JSONObject

/**
 * Exact token-ID adapter for the pinned Kala ONNX checkpoint.
 *
 * The training preprocessor maps each whole phone string through
 * config.json's phoneme_id_map, drops "." and "|", and adds "^" / "$".
 * This deliberately does not use Sherpa's codepoint tokenization.
 */
internal object KalaTokenEncoder {
    data class Vocabulary(
        val phonemeIdMap: Map<String, List<Int>>,
        val numSymbols: Int
    )

    private const val BOS = "^"
    private const val EOS = "$"
    private val ignoredFrontendMarkers = setOf(".", "|")

    /** Parse and validate the checkpoint's own config.json without guessing IDs. */
    fun vocabularyFromConfig(json: String): Vocabulary {
        val config = JSONObject(json)
        val numSymbols = config.getInt("num_symbols")
        require(numSymbols > 0) { "Checkpoint num_symbols must be positive" }

        val source = config.getJSONObject("phoneme_id_map")
        val map = LinkedHashMap<String, List<Int>>(source.length())
        val keys = source.keys()
        while (keys.hasNext()) {
            val token = keys.next()
            val raw = source.get(token)
            require(raw is JSONArray) {
                "Checkpoint token '$token' must map to an array of IDs"
            }
            val ids = List(raw.length()) { index ->
                val value = raw.get(index)
                require(value is Number) {
                    "Checkpoint token '$token' contains a non-numeric ID"
                }
                val numeric = value.toDouble()
                require(numeric.isFinite() && numeric % 1.0 == 0.0) {
                    "Checkpoint token '$token' contains a non-integer ID"
                }
                numeric.toInt()
            }
            map[token] = ids
        }

        // Validate all boundary IDs now, before the voice is offered to Android.
        singleId(BOS, map, numSymbols)
        singleId(EOS, map, numSymbols)
        return Vocabulary(map, numSymbols)
    }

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
