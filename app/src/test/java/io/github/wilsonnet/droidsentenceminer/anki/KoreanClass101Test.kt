package io.github.wilsonnet.droidsentenceminer.anki

import org.junit.Assert.assertEquals
import org.junit.Test

class KoreanClass101Test {
    private fun row(word: String, audio: String) =
        """<div class="dc-result-row"><div class="dc-result-row__checkbox"></div><audio><source src="$audio" type="audio/mp3"></audio>""" +
            """<span class="dc-vocab" lang="ko">$word</span></div>"""

    @Test
    fun `only recordings of the exact word are taken`() {
        val html = row(word = "학교", audio = "https://a/1.mp3") + row(word = "학교 가다", audio = "https://a/2.mp3")
        assertEquals(listOf("https://a/1.mp3"), KoreanClass101.parse(html = html, term = "학교"))
        assertEquals(emptyList<String>(), KoreanClass101.parse(html = html, term = "병원"))
    }

    @Test
    fun `a Hangul field name maps to Hanja`() {
        val canonicals = listOf(CardFields.EXPRESSION, CardFields.HANJA)
        val map = AnkiFieldMapper.canonicalToModelField(fieldNames = listOf("Word", "한자"), canonicals = canonicals)
        assertEquals("한자", map[CardFields.HANJA])
    }
}
