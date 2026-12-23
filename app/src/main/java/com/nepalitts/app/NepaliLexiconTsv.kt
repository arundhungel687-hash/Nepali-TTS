package com.nepalitts.app

import java.io.InputStream
import java.io.InputStreamReader
import java.io.Reader
import java.io.StringReader
import java.nio.charset.StandardCharsets

/**
 * Reader for the pinned Ampixa candidates_lexicon.tsv format.
 *
 * The upstream default policy is first pronunciation wins for duplicate
 * spellings. This parser intentionally does not filter "candidate" rows:
 * the upstream lexicon() loader includes every row in file order.
 */
internal object NepaliLexiconTsv {
    private val phoneSeparator = Regex("\\s+")

    fun parse(content: String): Map<String, List<String>> =
        parse(StringReader(content))

    /**
     * Parses UTF-8 bytes directly. The caller owns and closes [inputStream].
     * This avoids creating a full decoded TSV String before parsing an asset.
     */
    fun parse(inputStream: InputStream): Map<String, List<String>> =
        parse(InputStreamReader(inputStream, StandardCharsets.UTF_8))

    /**
     * Parses incrementally from a Reader so callers can stream an asset or
     * decompressed resource without first allocating one large TSV String.
     * The returned lexicon itself remains in memory for fast word lookup.
     * The caller owns and closes [reader].
     */
    fun parse(reader: Reader): Map<String, List<String>> {
        val lines = reader.buffered().lineSequence().iterator()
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
                .split(phoneSeparator)
                .filter { it.isNotEmpty() }
            if (phones.isNotEmpty()) entries[spelling] = phones
        }
        return entries
    }
}
