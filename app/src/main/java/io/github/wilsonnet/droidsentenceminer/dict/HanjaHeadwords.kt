package io.github.wilsonnet.droidsentenceminer.dict

/**
 * [io.github.wilsonnet.droidsentenceminer.lang.LookupFeature.HANJA_HEADWORDS]: Korean dictionaries list a
 * Sino-Korean word twice, as 가격 and as 價格 read 가격. The popup and the card want one entry, 가격 with
 * 價格 beside it: the Hanja row's expression and reading swap places and its Hangul twin goes. The
 * Hanja then stands where a reading does, so 사과 沙果 (apple) and 사과 謝過 (apology) stay apart.
 */
internal object HanjaHeadwords {
    private const val SEPARATOR = "·"

    private data class RowKey(val dictId: Long, val sequence: Long, val word: String, val glossary: String)

    /** [terms] found for [surface], merged; unchanged when [surface] itself is written in Hanja. */
    fun merge(surface: String, terms: List<TermResult>): List<TermResult> {
        if (hasHanja(surface)) return terms
        val hanja =
            terms
                .filter { hasHanja(it.expression) && it.reading.isNotBlank() && !hasHanja(it.reading) }
                .groupBy(keySelector = { keyOf(it, word = it.reading) }, valueTransform = { it.expression })
        // The Hangul row wins: KRDICT leaves examples and synonyms out of the Hanja one.
        val spelledOut = terms.filter { !hasHanja(it.expression) }.map { keyOf(it, word = it.expression) }.toSet()
        val seen = HashSet<RowKey>()
        val merged =
            terms.mapNotNull { term ->
                val isHanjaRow = hasHanja(term.expression) && term.reading.isNotBlank()
                val word = if (isHanjaRow) term.reading else term.expression
                val key = keyOf(term, word = word)
                val spellings = hanja[key]
                when {
                    spellings == null -> term
                    isHanjaRow && key in spelledOut -> null
                    seen.add(key) -> term.copy(expression = word, reading = spellings.distinct().joinToString(SEPARATOR))
                    else -> null
                }
            }
        return shareSpellings(merged)
    }

    // Dictionaries spell a word's Hanja differently (沙果 / 沙果·砂果) or leave it out (Wiktionary): all take the
    // first one's spelling, unless a dictionary with Hanja also lists a native homograph (배, 배 倍).
    private fun shareSpellings(terms: List<TermResult>): List<TermResult> {
        val known = HashMap<String, MutableList<String>>()
        val unified =
            terms.map { term ->
                val spelling = if (hasHanja(term.reading)) known.getOrPut(term.expression, ::mutableListOf).spelling(term.reading) else ""
                if (spelling.isEmpty()) term else term.copy(reading = spelling)
            }
        val (spelled, bare) = unified.partition { hasHanja(it.reading) }
        val listed = spelled.map { it.dictId to it.expression }.toSet()
        val native = bare.map { it.dictId to it.expression }.filter { it in listed }
        val homographs = native.map { (_, word) -> word }.toSet()
        return unified.map { term ->
            val only = known[term.expression]?.singleOrNull()
            if (only != null && term.reading.isBlank() && term.expression !in homographs) term.copy(reading = only) else term
        }
    }

    // The spelling already in this list that shares one with [reading], or [reading] itself, added.
    private fun MutableList<String>.spelling(reading: String): String {
        val own = reading.split(SEPARATOR).toSet()
        return firstOrNull { it.split(SEPARATOR).any(own::contains) } ?: reading.also(::add)
    }

    /** Whether [text] has a Chinese character. */
    fun hasHanja(text: String): Boolean = text.any { Character.isIdeographic(it.code) }

    // Wiktionary numbers every row 0; there only equal glossaries are the same word.
    private fun keyOf(term: TermResult, word: String): RowKey {
        val glossary = if (term.sequence == 0L) term.glossaryJson else ""
        return RowKey(dictId = term.dictId, sequence = term.sequence, word = word, glossary = glossary)
    }
}
