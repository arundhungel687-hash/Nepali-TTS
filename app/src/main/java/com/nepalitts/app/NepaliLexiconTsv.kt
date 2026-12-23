package com.nepalitts.app

/**
 * Reader for the pinned Ampixa candidates_lexicon.tsv format.
 *
 * The upstream default policy is first pronunciation wins for duplicate
 * spellings. This parser intentionally does not filter "candidate" rows:
 * the upstream lexicon() loader includes every row in file order.
 */
internal object NepaliLexiconTsv {
    fun parse(content: String): Map<String, List<String>> {
        if (content.isEmpty()) return emptyMap()

        val lines = content.lineSequence().iterator()
        if (!lines.hasNext()) return emptyMap()

        val header = lines.next().removePrefix("\uFEFF").split('\t')
        val textColumn = header.indexOf("text")
        val phonesColumn = header.indexOf("phones")
        if (textColumn < 0 || phonesColumn < 0) {
            throw IllegalArgumentException("Lexicon TSV must contain text and phones columns")
        }

        val requiredColumn = maxOf(textColumn, phonesColumn)
        val entries = linkedMapOf<String, List<String>>()
        while (lines.hasNext()) {
            val row = lines.next()
            if (row.isBlank()) continue
            val columns = row.split('\t')
            if (columns.size <= requiredColumn) continue
            val spelling = columns[textColumn].trim()
            if (spelling.isEmpty() || spelling in entries) continue
            val phones = columns[phonesColumn].trim()
                .split(Regex("\\s+"))
                .filter { it.isNotEmpty() }
            if (phones.isNotEmpty()) entries[spelling] = phones
        }
        return entries
    }
}
