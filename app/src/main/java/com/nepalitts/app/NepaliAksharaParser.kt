package com.nepalitts.app

/**
 * One source-aligned Devanagari unit. Offsets use Kotlin UTF-16 indices,
 * matching String.substring and the source text consumed by this parser.
 */
internal data class NepaliAksharaUnit(
    val type: String,
    val text: String,
    val start: Int,
    val endExclusive: Int,
    val phones: MutableList<String>,
    val consonantChars: List<String> = emptyList(),
    val consonantPhones: List<String> = emptyList(),
    val modifiers: List<String> = emptyList(),
    val vowelPhoneIndex: Int? = null,
    val inherentVowel: Boolean = false,
    val finalVirama: Boolean = false
)

internal object NepaliAksharaParser {
    private const val CHANDRABINDU = "ँ"
    private const val ANUSVARA = "ं"
    private const val VISARGA = "ः"
    private const val NUKTA = "़"
    private const val VIRAMA = "्"

    private val vowels = mapOf(
        "अ" to "ax", "आ" to "aa", "इ" to "i", "ई" to "i",
        "उ" to "u", "ऊ" to "u", "ऋ" to "r i", "ऌ" to "l i",
        "ए" to "e", "ऐ" to "axj", "ओ" to "o", "औ" to "axw"
    )
    private val matras = mapOf(
        "ा" to "aa", "ि" to "i", "ी" to "i", "ु" to "u", "ू" to "u",
        "ृ" to "r i", "े" to "e", "ै" to "axj", "ो" to "o", "ौ" to "axw"
    )
    private val consonants = mapOf(
        "क" to "k", "ख" to "kh", "ग" to "g", "घ" to "gh", "ङ" to "ng",
        "च" to "ts", "छ" to "tsh", "ज" to "dz", "झ" to "dzh", "ञ" to "n",
        "ट" to "tx", "ठ" to "txh", "ड" to "dx", "ढ" to "dxh", "ण" to "n",
        "त" to "t", "थ" to "th", "द" to "d", "ध" to "dh", "न" to "n",
        "प" to "p", "फ" to "ph", "ब" to "b", "भ" to "bh", "म" to "m",
        "य" to "y", "र" to "r", "ल" to "l", "ळ" to "l", "व" to "w",
        "श" to "s", "ष" to "s", "स" to "s", "ह" to "h",
        "क़" to "k", "ख़" to "kh", "ग़" to "g", "ज़" to "z",
        "ड़" to "dx", "ढ़" to "dxh", "फ़" to "f", "य़" to "y",
        "क़" to "k", "ख़" to "kh", "ग़" to "g", "ज़" to "z",
        "ड़" to "dx", "ढ़" to "dxh", "फ़" to "f", "य़" to "y"
    )
    private val nuktaTransforms = mapOf(
        "ph" to "f", "dz" to "z", "tx" to "dx", "dx" to "dx",
        "dxh" to "dxh", "k" to "k", "kh" to "kh", "g" to "g"
    )
    private val nasalize = mapOf(
        "ax" to "axn", "aa" to "aan", "i" to "in", "u" to "un",
        "e" to "en", "o" to "o", "axj" to "axjn", "axw" to "axwn",
        "aaj" to "aajn", "aaw" to "aawn", "oj" to "ojn", "ow" to "own"
    )
    private val oralize = mapOf(
        "axn" to "ax", "aan" to "aa", "in" to "i", "un" to "u",
        "en" to "e", "axjn" to "axj", "axwn" to "axw",
        "aajn" to "aaj", "aawn" to "aaw", "ojn" to "oj", "own" to "ow"
    )
    private val placeToNasal = mapOf(
        "p" to "m", "ph" to "m", "b" to "m", "bh" to "m",
        "k" to "ng", "kh" to "ng", "g" to "ng", "gh" to "ng",
        "t" to "n", "th" to "n", "d" to "n", "dh" to "n",
        "tx" to "n", "txh" to "n", "dx" to "n", "dxh" to "n",
        "ts" to "n", "tsh" to "n", "dz" to "n", "dzh" to "n"
    )

    private fun isModifier(ch: String) =
        ch == CHANDRABINDU || ch == ANUSVARA || ch == VISARGA

    /** Parse source-aligned akshara units before word-level post-rules. */
    fun parseAksharas(text: String): List<NepaliAksharaUnit> {
        val out = mutableListOf<NepaliAksharaUnit>()
        var i = 0
        while (i < text.length) {
            val start = i
            val ch = text.substring(i, i + 1)
            val independent = vowels[ch]
            if (independent != null) {
                val phones = independent.split(" ").toMutableList()
                i++
                val modifiers = mutableListOf<String>()
                while (i < text.length && isModifier(text.substring(i, i + 1))) {
                    modifiers += text.substring(i, i + 1)
                    i++
                }
                val vowelIndex = phones.lastIndex.takeIf { it >= 0 }
                if (modifiers.any { it == CHANDRABINDU || it == ANUSVARA } && vowelIndex != null) {
                    phones[vowelIndex] = nasalize[phones[vowelIndex]] ?: phones[vowelIndex]
                }
                if (VISARGA in modifiers) phones += "h"
                out += NepaliAksharaUnit("vowel", text.substring(start, i), start, i,
                    phones, modifiers = modifiers, vowelPhoneIndex = vowelIndex)
                continue
            }

            if (consonants.containsKey(ch)) {
                val chars = mutableListOf<String>()
                val consPhones = mutableListOf<String>()
                var finalVirama = false
                while (i < text.length) {
                    val current = text.substring(i, i + 1)
                    if (!consonants.containsKey(current)) break
                    i++
                    val hasNukta = i < text.length && text.substring(i, i + 1) == NUKTA
                    if (hasNukta) i++
                    chars += current + if (hasNukta) NUKTA else ""
                    val base = consonants[current] ?: "?"
                    consPhones += if (hasNukta) nuktaTransforms[base] ?: base else base
                    if (i < text.length && text.substring(i, i + 1) == VIRAMA) {
                        if (i + 1 < text.length && consonants.containsKey(text.substring(i + 1, i + 2))) {
                            i++
                            continue
                        }
                        i++
                        finalVirama = true
                        break
                    }
                    break
                }

                val phones = consPhones.toMutableList()
                var vowelIndex: Int? = null
                var inherent = false
                if (!finalVirama) {
                    val matra = if (i < text.length) matras[text.substring(i, i + 1)] else null
                    val vowelPhones = if (matra != null) {
                        i++
                        matra.split(" ")
                    } else {
                        inherent = true
                        listOf("ax")
                    }
                    vowelIndex = phones.size + vowelPhones.lastIndex
                    phones += vowelPhones
                }

                val modifiers = mutableListOf<String>()
                while (i < text.length && isModifier(text.substring(i, i + 1))) {
                    modifiers += text.substring(i, i + 1)
                    i++
                }
                if (modifiers.any { it == CHANDRABINDU || it == ANUSVARA } && vowelIndex != null) {
                    phones[vowelIndex] = nasalize[phones[vowelIndex]] ?: phones[vowelIndex]
                }
                if (VISARGA in modifiers) phones += "h"
                out += NepaliAksharaUnit("syllable", text.substring(start, i), start, i,
                    phones, chars, consPhones, modifiers, vowelIndex, inherent, finalVirama)
                continue
            }

            val type = when {
                isModifier(ch) -> "sign"
                ch == "।" || ch == "॥" -> "punct"
                ch in "०१२३४५६७८९" -> "digit"
                else -> "other"
            }
            out += NepaliAksharaUnit(type, ch, start, start + 1, mutableListOf())
            i++
        }
        return out
    }

    /** Raw base-map phone stream; punctuation and unsupported symbols are omitted. */
    fun parseBasePhones(text: String): List<String> =
        parseAksharas(text).flatMap { it.phones }


    // Pinned Ampixa case suffix inventory, ordered longest-first.
    private val nepaliCaseSuffixes = listOf(
        "हरूको", "हरूले", "हरूमा", "हरूका", "हरूलाई", "हरूबाट", "हरूसँग",
        "लाई", "बाट", "सँग", "हरू", "मा", "को", "का", "की", "ले"
    )

    /**
     * Find a lexicon-backed case suffix when the complete spelling misses.
     * Returns (bare root, suffix); suffix phones are parsed separately by
     * the caller, exactly as in the reference frontend.
     */
    fun findLexiconSuffixMatch(
        spelling: String,
        lexicon: Map<String, List<String>>
    ): Pair<String, String>? {
        if (spelling in lexicon) return null
        for (suffix in nepaliCaseSuffixes) {
            if (spelling.length <= suffix.length || !spelling.endsWith(suffix)) continue
            val root = spelling.dropLast(suffix.length)
            if (root in lexicon) return root to suffix
        }
        return null
    }

    /**
     * Join lexicon phones for a known root with rule-generated suffix phones.
     * Mirrors the pinned frontend: remove a trailing root boundary, then add
     * exactly one boundary between non-empty root and suffix phone streams.
     */
    fun combineLexiconRootAndSuffixPhones(
        rootPhones: List<String>,
        suffixPhones: List<String>
    ): List<String> {
        val root = rootPhones.toMutableList()
        if (root.lastOrNull() == ".") root.removeAt(root.lastIndex)
        if (root.isEmpty()) return suffixPhones.toList()
        if (suffixPhones.isEmpty()) return root
        root += "."
        root += suffixPhones
        return root
    }

    private val diphthongPairs = mapOf(
        ("ax" to "i") to "axj",
        ("ax" to "u") to "axw",
        ("aa" to "i") to "aaj",
        ("aa" to "u") to "aaw",
        ("o" to "i") to "oj",
        ("e" to "u") to "ew",
        ("o" to "u") to "ow",
        ("axn" to "i") to "axjn",
        ("axn" to "u") to "axwn",
        ("aan" to "i") to "aajn",
        ("aan" to "u") to "aawn",
        ("on" to "i") to "ojn",
        ("on" to "u") to "own"
    )

    /**
     * Contract only the vowel + independent i/u sequences explicitly
     * listed by the pinned Ampixa frontend. Other vowel sequences remain
     * separate to avoid speculative pronunciation changes.
     */
    fun applyDiphthongContraction(
        units: List<NepaliAksharaUnit>
    ): List<NepaliAksharaUnit> {
        val out = mutableListOf<NepaliAksharaUnit>()
        var i = 0
        while (i < units.size) {
            val current = units[i]
            val next = units.getOrNull(i + 1)
            val nextPhone = next?.phones?.singleOrNull()
            val lastPhone = current.phones.lastOrNull()
            val diphthong = if (next?.type == "vowel" && nextPhone != null && nextPhone in listOf("i", "u") &&
                lastPhone != null) diphthongPairs[lastPhone to nextPhone] else null
            if (next != null && diphthong != null) {
                val mergedPhones = current.phones.toMutableList()
                mergedPhones[mergedPhones.lastIndex] = diphthong
                out += current.copy(
                    text = current.text + next.text,
                    endExclusive = next.endExclusive,
                    phones = mergedPhones
                )
                i += 2
            } else {
                out += current
                i++
            }
        }
        return out
    }

    /**
     * Resolve anusvara before a following plosive/affricate to its
     * homorganic nasal. Chandrabindu remains vowel nasalization.
     */
    fun applyAnusvaraContext(units: List<NepaliAksharaUnit>): List<NepaliAksharaUnit> {
        for (index in 0 until (units.size - 1)) {
            val current = units[index]
            val next = units[index + 1]
            if (ANUSVARA !in current.modifiers || CHANDRABINDU in current.modifiers) continue
            val vowelIndex = current.vowelPhoneIndex ?: continue
            val nasalized = current.phones.getOrNull(vowelIndex) ?: continue
            val oral = oralize[nasalized] ?: continue
            val nextOnset = next.consonantPhones.firstOrNull() ?: continue
            val nasal = placeToNasal[nextOnset] ?: continue
            current.phones[vowelIndex] = oral
            current.phones.add(vowelIndex + 1, nasal)
        }
        return units
    }


    private val schwaVerbEndings = listOf(
        "्छ", "्छन्", "्छिन्", "्छस्", "्दैन", "्दिन",
        "हुन्छ", "हो", "थियो", "थिए", "थिएन",
        "्न", "्ने", "्दा", "्दै", "्नुस्", "्नुहोस्"
    )
    private val schwaRetainingWords = setOf(
        "अब", "आज", "भोलि", "हिजो", "पर्सि", "अहिले",
        "यहाँ", "त्यहाँ", "जहाँ", "कहाँ", "तर", "अनि",
        "तब", "जब", "किनभने", "धेरै", "थोरै", "केही",
        "कोही", "साथ", "बिना", "लागि", "जस्तो"
    )

    /**
     * Delete a medial inherent schwa only at a verified compound boundary.
     * Both the left and right components must be present in the supplied
     * lexicon and contain at least two pronounced akshara units, matching
     * the pinned Ampixa frontend's conservative compound rule.
     */
    fun applyCompoundSchwa(
        text: String,
        units: List<NepaliAksharaUnit>,
        lexicon: Set<String>
    ): List<NepaliAksharaUnit> {
        if (units.isEmpty() || lexicon.isEmpty()) return units
        val pronounced = units.indices.filter {
            units[it].type == "syllable" || units[it].type == "vowel"
        }
        if (pronounced.size < 4) return units
        for (index in units.indices) {
            val unit = units[index]
            if (unit.type != "syllable" || !unit.inherentVowel ||
                unit.phones.lastOrNull() != "ax") continue
            val leftCount = pronounced.count { it <= index }
            val rightCount = pronounced.size - leftCount
            if (leftCount < 2 || rightCount < 2) continue
            val prefix = text.substring(0, unit.endExclusive)
            val suffix = text.substring(unit.endExclusive)
            if (prefix !in lexicon || suffix !in lexicon) continue
            unit.phones.removeAt(unit.phones.lastIndex)
        }
        return units
    }

    /**
     * Conservative word-final inherent-schwa rule ported from the pinned
     * Ampixa spoken-Nepali frontend. Exact lexicon hits must be handled
     * before this fallback rule by the caller.
     */
    fun applySchwaDeletion(
        text: String,
        units: List<NepaliAksharaUnit>
    ): List<NepaliAksharaUnit> {
        val final = units.lastOrNull { it.type == "syllable" || it.type == "vowel" }
            ?: return units
        if (final.type != "syllable" || !final.inherentVowel ||
            final.phones.lastOrNull() != "ax") return units
        val isConjunct = final.consonantChars.size > 1
        val isVerb = schwaVerbEndings.any { text.endsWith(it) }
        if (isConjunct || isVerb || text in schwaRetainingWords) return units
        final.phones.removeAt(final.phones.lastIndex)
        return units
    }


    /**
     * Resolve lexicon-encoded anusvara across an explicit syllable boundary.
     * The pinned frontend stores some entries as nasalized-vowel + "." +
     * stop (for example axn . g ax); spoken output requires oral vowel +
     * homorganic nasal + "." + stop. This operation is idempotent.
     */
    fun applyAnusvaraToPhoneList(phones: List<String>): List<String> {
        val out = mutableListOf<String>()
        var i = 0
        while (i < phones.size) {
            val current = phones[i]
            val next = phones.getOrNull(i + 1)
            val onset = phones.getOrNull(i + 2)
            if (current in oralize.keys && oralize[current] != current &&
                next == "." && onset != null && onset in placeToNasal.keys) {
                out += oralize.getValue(current)
                out += placeToNasal.getValue(onset!!)
                out += "."
                out += onset
                i += 3
            } else {
                out += current
                i++
            }
        }
        return out
    }

    /** Apply virama-linked identical-consonant length marking within each unit. */
    fun applyGemination(units: List<NepaliAksharaUnit>): List<NepaliAksharaUnit> {
        for (unit in units) {
            if (unit.consonantChars.size < 2) continue
            val out = mutableListOf<String>()
            var i = 0
            while (i < unit.consonantPhones.size) {
                if (i + 1 < unit.consonantPhones.size &&
                    unit.consonantChars[i] == unit.consonantChars[i + 1] &&
                    unit.consonantPhones[i] == unit.consonantPhones[i + 1]) {
                    out += unit.consonantPhones[i] + ":"
                    i += 2
                } else {
                    out += unit.consonantPhones[i]
                    i++
                }
            }
            val oldConsonantCount = unit.consonantPhones.size
            val suffix = unit.phones.drop(oldConsonantCount)
            unit.phones.clear()
            unit.phones.addAll(out)
            unit.phones.addAll(suffix)
        }
        return units
    }
}
