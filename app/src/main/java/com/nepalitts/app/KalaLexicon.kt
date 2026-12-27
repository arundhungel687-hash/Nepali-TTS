package com.nepalitts.app

import java.io.File
import java.text.Normalizer

/**
 * Parser for the pinned Ampixa Nepali candidate lexicon TSV.
 * Whole multi-character phone symbols are preserved for Kala's token map.
 */
internal object KalaLexicon {
    fun load(file: File): Map<String, List<String>> {
        require(file.isFile && file.length() > 0L) { "नेपाली शब्दकोश फाइल भेटिएन" }
        return parse(file.readText(Charsets.UTF_8))
    }

    internal fun parse(tsv: String): Map<String, List<String>> {
        val lines = tsv.lineSequence().iterator()
        require(lines.hasNext()) { "नेपाली शब्दकोशको header भेटिएन" }
        val header = lines.next().split('\t')
        val normalizedIndex = header.indexOf("normalized")
        val phonesIndex = header.indexOf("phones")
        val statusIndex = header.indexOf("status")
        require(normalizedIndex >= 0 && phonesIndex >= 0 && statusIndex >= 0) {
            "नेपाली शब्दकोशको आवश्यक column भेटिएन"
        }

        val entries = LinkedHashMap<String, List<String>>()
        while (lines.hasNext()) {
            val columns = lines.next().split('\t')
            if (columns.size <= maxOf(normalizedIndex, phonesIndex, statusIndex)) continue
            if (columns[statusIndex] != "candidate") continue
            val word = Normalizer.normalize(columns[normalizedIndex].trim(), Normalizer.Form.NFC)
            val phones = columns[phonesIndex].trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
            if (word.isNotEmpty() && phones.isNotEmpty()) entries.putIfAbsent(word, phones)
        }
        require(entries.isNotEmpty()) { "नेपाली शब्दकोशमा प्रयोगयोग्य शब्द भेटिएनन्" }
        return entries
    }
}
