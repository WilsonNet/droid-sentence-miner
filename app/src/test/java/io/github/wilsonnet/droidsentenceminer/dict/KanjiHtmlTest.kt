package io.github.wilsonnet.droidsentenceminer.dict

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class KanjiHtmlTest {
    private val eat =
        KanjiResult(
            dictId = 1,
            dictionaryTitle = "KANJIDIC",
            character = "食",
            onyomi = "ショク ジキ",
            kunyomi = "た.べる は.む",
            tags = "jouyou",
            meaningsJson = """["eat", "food <b>"]""",
            statsJson = """{"grade": "2", "strokes": "9", "jlpt": "4", "freq": "328", "heisig": "1472", "ucs": "98df"}""",
        )
    private val heisig =
        TagEntity(dictId = 1, name = "heisig", category = "index", order = 0, notes = "Remembering The Kanji", score = 0)

    private fun page(entry: KanjiResult): String =
        KanjiHtml.page(entries = listOf(entry), tags = mapOf(1L to listOf(heisig)), isDark = false).substringAfter("<body>")

    @Test
    fun `only kanji with an entry are tappable`() {
        val html = KanjiHtml.headword(expression = "食べ物", known = setOf("食"))
        assertEquals("""<span class="dsm-kanji" role="button" data-kanji="食">食</span>べ物""", html)
    }

    @Test
    fun `a kanji outside the BMP stays one character`() {
        assertEquals(listOf("𠮟", "る"), KanjiHtml.characters("𠮟る"))
    }

    @Test
    fun `page shows meanings, readings and facts`() {
        val html = page(eat)
        assertTrue(html.contains("eat, food &lt;b&gt;"))
        assertTrue(html.contains("<li>ショク</li><li>ジキ</li>"))
        assertTrue(html.contains("""<li>た<span class="k-okurigana">べる</span></li>"""))
        assertTrue(html.contains("<dt>School</dt><dd>Grade 2</dd>"))
        assertTrue(html.contains("<dt>Old JLPT</dt><dd>Level 4 (4 is easiest)</dd>"))
    }

    @Test
    fun `other stats are folded, named by the dictionary's tags`() {
        val folded = page(eat).substringAfter("<details")
        assertTrue(folded.contains("<dt>Remembering The Kanji</dt><dd>1472</dd>"))
        assertTrue(folded.contains("<dt>ucs</dt><dd>98df</dd>"))
        assertFalse(folded.contains("Strokes"))
    }

    @Test
    fun `missing or broken data leaves its rows out`() {
        val html = page(eat.copy(kunyomi = "", meaningsJson = "oops", statsJson = "{}"))
        assertFalse(html.contains("<dt>Kun</dt>"))
        assertFalse(html.contains("k-meanings"))
        assertFalse(html.contains("<details"))
    }

    @Test
    fun `a dictionary is a kanji dictionary by its content`() {
        val words = DictionaryEntity(title = "Words", revision = "1", termCount = 5)
        val kanji = DictionaryEntity(title = "Any name", revision = "1", kanjiCount = 7)
        assertFalse(words.isKanjiDictionary)
        assertTrue(kanji.isKanjiDictionary)
        assertEquals("5 terms", words.contentSummary())
        assertEquals("7 kanji", kanji.contentSummary())
    }
}
