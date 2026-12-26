package io.github.wilsonnet.droidsentenceminer.dict

import org.junit.Assert.assertEquals
import org.junit.Test

class TermRankerTest {
    private val jitendexTags =
        mapOf(
            2L to
                mapOf(
                    "★" to "popular",
                    "priority\u00a0form" to "frequent",
                    "rarely\u00a0used\u00a0form" to "archaism",
                ),
        )

    private fun term(
        dictId: Long,
        priority: Int,
        expression: String,
        reading: String,
        score: Int = 0,
        defTags: String = "",
        glossary: String = "[]",
        reasons: List<String> = emptyList(),
    ): TermResult {
        val result =
            TermResult(
                dictId = dictId,
                dictionaryTitle = "dict$dictId",
                dictionaryPriority = priority,
                expression = expression,
                reading = reading,
                definitionTags = defTags,
                rules = "",
                score = score,
                glossaryJson = glossary,
                sequence = 0L,
                termTags = "",
                matchedForm = expression,
                deinflectionReasons = reasons,
            )
        return result
    }

    private fun freq(
        dict: String,
        expression: String,
        reading: String,
        value: Long,
        mode: String = "rank-based",
    ): TermMetaResult {
        val result =
            TermMetaResult(
                dictId = dict.hashCode().toLong(),
                dictionaryTitle = dict,
                expression = expression,
                mode = "freq",
                dataJson = """{"reading":"$reading","frequency":$value}""",
                frequencyMode = mode,
            )
        return result
    }

    private fun headwords(ranked: List<TermResult>): List<Pair<String, String>> =
        ranked.map { it.expression to it.reading }.distinct()

    @Test
    fun `popularity tags and scores outrank priority-0 dictionary order without frequency dicts`() {
        val terms =
            listOf(
                // Monolingual priority-0 dictionary lists readings in 50-on order, all score 0.
                term(dictId = 1, priority = 0, expression = "一人", reading = "いちじん"),
                term(dictId = 1, priority = 0, expression = "一人", reading = "いちにん"),
                term(dictId = 1, priority = 0, expression = "一人", reading = "ひとり"),
                // Jitendex priority-1 tags ひとり as popular+frequent (200) and いちにん as popular (97).
                term(dictId = 2, priority = 1, expression = "一人", reading = "いちにん", score = 97, defTags = "★"),
                term(dictId = 2, priority = 1, expression = "一人", reading = "ひとり", score = 200, defTags = "★ priority\u00a0form"),
            )
        val ranked =
            TermRanker.rank(
                surface = "一人",
                terms = terms,
                frequencies = emptyList(),
                tagCategories = jitendexTags,
                isSeparateHomographs = false,
            )
        assertEquals(listOf("一人" to "ひとり", "一人" to "いちにん", "一人" to "いちじん"), headwords(ranked))
        // Within the winning headword, priority-0 monolingual still precedes Jitendex for GlossaryMode.FIRST.
        assertEquals(listOf(0, 1), ranked.take(2).map { it.dictionaryPriority })
    }

    @Test
    fun `archaism tags sink below neutral forms even without frequency dicts`() {
        val terms =
            listOf(
                term(dictId = 1, priority = 0, expression = "風", reading = "かざ"),
                term(dictId = 1, priority = 0, expression = "風", reading = "かぜ"),
                term(dictId = 1, priority = 0, expression = "風", reading = "ふり"),
                term(dictId = 2, priority = 1, expression = "風", reading = "かぜ", score = 200, defTags = "★"),
                term(dictId = 2, priority = 1, expression = "風", reading = "ふり", score = -101, defTags = "rarely\u00a0used\u00a0form"),
            )
        val ranked =
            TermRanker.rank(
                surface = "風",
                terms = terms,
                frequencies = emptyList(),
                tagCategories = jitendexTags,
                isSeparateHomographs = false,
            )
        assertEquals(listOf("風" to "かぜ", "風" to "かざ", "風" to "ふり"), headwords(ranked))
    }

    @Test
    fun `primary frequency dict wins over secondary dicts while tag tier breaks ties`() {
        val terms =
            listOf(
                term(dictId = 1, priority = 0, expression = "いる", reading = "いる"),
                term(dictId = 2, priority = 1, expression = "いる", reading = "いる", score = 200, defTags = "★ priority\u00a0form"),
                term(dictId = 1, priority = 0, expression = "居る", reading = "いる"),
                term(dictId = 2, priority = 1, expression = "居る", reading = "いる", score = -101, defTags = "rarely\u00a0used\u00a0form"),
                term(dictId = 1, priority = 0, expression = "要る", reading = "いる"),
                term(dictId = 2, priority = 1, expression = "要る", reading = "いる", score = 200, defTags = "★"),
            )
        // JPDB gives both いる and 居る rank 18; BCCWJ only lists 居る (13), which must NOT beat いる's ★ priority tag.
        val freqs =
            listOf(
                freq(dict = "JPDB", expression = "いる", reading = "いる", value = 18),
                freq(dict = "JPDB", expression = "居る", reading = "いる", value = 18),
                freq(dict = "JPDB", expression = "要る", reading = "いる", value = 701),
                freq(dict = "BCCWJ", expression = "居る", reading = "いる", value = 13),
            )
        val ranked =
            TermRanker.rank(
                surface = "いる",
                terms = terms,
                frequencies = freqs,
                tagCategories = jitendexTags,
                isSeparateHomographs = false,
            )
        assertEquals(listOf("いる" to "いる", "居る" to "いる", "要る" to "いる"), headwords(ranked))
    }

    @Test
    fun `kana lookup ranks kanji headwords by primary and secondary frequencies`() {
        val terms =
            listOf(
                term(dictId = 1, priority = 0, expression = "とる", reading = "とる"),
                term(dictId = 1, priority = 0, expression = "撮る", reading = "とる"),
                term(dictId = 2, priority = 1, expression = "撮る", reading = "とる", score = 200, defTags = "★ priority\u00a0form"),
                term(dictId = 1, priority = 0, expression = "取る", reading = "とる"),
                term(dictId = 2, priority = 1, expression = "取る", reading = "とる", score = 200, defTags = "★"),
            )
        val freqs =
            listOf(
                freq(dict = "JPDB", expression = "取る", reading = "とる", value = 264),
                freq(dict = "JPDB", expression = "とる", reading = "とる", value = 431),
                freq(dict = "JPDB", expression = "撮る", reading = "とる", value = 3114),
                freq(dict = "Jiten", expression = "取る", reading = "とる", value = 247),
            )
        val ranked =
            TermRanker.rank(
                surface = "とる",
                terms = terms,
                frequencies = freqs,
                tagCategories = jitendexTags,
                isSeparateHomographs = false,
            )
        assertEquals(listOf("取る" to "とる", "とる" to "とる", "撮る" to "とる"), headwords(ranked))
    }

    @Test
    fun `secondary frequency dict breaks ties when primary has no rank`() {
        val terms =
            listOf(
                term(dictId = 1, priority = 0, expression = "風", reading = "し"),
                term(dictId = 1, priority = 0, expression = "風", reading = "かざ"),
                term(dictId = 1, priority = 0, expression = "風", reading = "かぜ"),
            )
        val freqs =
            listOf(
                freq(dict = "JPDB", expression = "風", reading = "かぜ", value = 747),
                freq(dict = "Jiten", expression = "風", reading = "かざ", value = 147_026),
            )
        val ranked =
            TermRanker.rank(
                surface = "風",
                terms = terms,
                frequencies = freqs,
                tagCategories = emptyMap(),
                isSeparateHomographs = false,
            )
        assertEquals(listOf("風" to "かぜ", "風" to "かざ", "風" to "し"), headwords(ranked))
    }

    @Test
    fun `occurrence-based frequency dict ranks higher occurrence count first`() {
        val terms =
            listOf(
                term(dictId = 1, priority = 0, expression = "風", reading = "かざ"),
                term(dictId = 1, priority = 0, expression = "風", reading = "かぜ"),
            )
        val freqs =
            listOf(
                freq(dict = "Corpus", expression = "風", reading = "かざ", value = 12, mode = "occurrence-based"),
                freq(dict = "Corpus", expression = "風", reading = "かぜ", value = 5400, mode = "occurrence-based"),
            )
        val ranked =
            TermRanker.rank(
                surface = "風",
                terms = terms,
                frequencies = freqs,
                tagCategories = emptyMap(),
                isSeparateHomographs = false,
            )
        assertEquals(listOf("風" to "かぜ", "風" to "かざ"), headwords(ranked))
    }

    @Test
    fun `high score in lower-priority dict does not override higher-priority dict scores`() {
        val terms =
            listOf(
                // Pixiv Light (priority 3) assigns huge article-count scores (e.g. 50000).
                term(dictId = 2, priority = 1, expression = "日本", reading = "にっぽん", score = 199, defTags = "★ priority\u00a0form"),
                term(dictId = 3, priority = 3, expression = "日本", reading = "にっぽん", score = 50_000),
                term(dictId = 2, priority = 1, expression = "日本", reading = "にほん", score = 200, defTags = "★ priority\u00a0form"),
                term(dictId = 3, priority = 3, expression = "日本", reading = "にほん", score = 100),
            )
        val ranked =
            TermRanker.rank(
                surface = "日本",
                terms = terms,
                frequencies = emptyList(),
                tagCategories = jitendexTags,
                isSeparateHomographs = false,
            )
        assertEquals(listOf("日本" to "にほん", "日本" to "にっぽん"), headwords(ranked))
    }

    @Test
    fun `exact match beats deinflected match from a higher-priority dictionary`() {
        val terms =
            listOf(
                term(dictId = 1, priority = 0, expression = "行い", reading = "おこない", reasons = listOf("adverbial stem")),
                term(dictId = 2, priority = 1, expression = "行く", reading = "いく", score = 200, defTags = "★"),
            )
        val ranked =
            TermRanker.rank(
                surface = "行く",
                terms = terms,
                frequencies = emptyList(),
                tagCategories = jitendexTags,
                isSeparateHomographs = false,
            )
        assertEquals(listOf("行く" to "いく", "行い" to "おこない"), headwords(ranked))
    }

    @Test
    fun `exact case wins and separate homographs are preserved`() {
        val terms =
            listOf(
                term(dictId = 1, priority = 0, expression = "macht", reading = "", glossary = "[\"make\"]"),
                term(dictId = 1, priority = 0, expression = "Macht", reading = "", glossary = "[\"power\"]"),
                term(dictId = 1, priority = 0, expression = "Macht", reading = "", glossary = "[\"might\"]"),
            )
        val ranked =
            TermRanker.rank(
                surface = "Macht",
                terms = terms,
                frequencies = emptyList(),
                tagCategories = emptyMap(),
                isSeparateHomographs = true,
            )
        assertEquals(
            listOf("Macht" to "[\"power\"]", "Macht" to "[\"might\"]", "macht" to "[\"make\"]"),
            ranked.map { it.expression to it.glossaryJson },
        )
    }

    // Ranks for [words] as [surface], the common word first; deinflected words are listed with "+".
    private fun frequencyFirst(surface: String, ranks: Map<String, Long>, vararg words: String): List<String> {
        val terms =
            words.map { word ->
                val reasons = if (word.startsWith("+")) listOf("ending") else emptyList()
                term(dictId = 1, priority = 0, expression = word.removePrefix("+"), reading = "", reasons = reasons)
            }
        val ranked =
            TermRanker.rank(
                surface = surface,
                terms = terms,
                frequencies =
                ranks.map { (word, rank) ->
                    freq(dict = "subs", expression = word, reading = word, value = rank)
                },
                tagCategories = emptyMap(),
                isSeparateHomographs = true,
                isFrequencyFirst = true,
            )
        return ranked.map { it.expression }
    }

    @Test
    fun `frequency first puts a common inflected word above a rare exact one`() {
        assertEquals(listOf("배", "배가"), frequencyFirst(surface = "배가", ranks = mapOf("배" to 700L), "배가", "+배"))
        val ranks = mapOf("먹다" to 115L, "먹지" to 30_565L)
        assertEquals(listOf("먹다", "먹지"), frequencyFirst(surface = "먹지", ranks = ranks, "먹지", "+먹다"))
    }

    @Test
    fun `frequency first keeps an exact word that is about as common`() {
        val ranks = mapOf("같이" to 120L, "같다" to 31L)
        assertEquals(listOf("같이", "같다"), frequencyFirst(surface = "같이", ranks = ranks, "같이", "+같다"))
        assertEquals(listOf("배가", "배"), frequencyFirst(surface = "배가", ranks = emptyMap(), "+배", "배가"))
    }
}
