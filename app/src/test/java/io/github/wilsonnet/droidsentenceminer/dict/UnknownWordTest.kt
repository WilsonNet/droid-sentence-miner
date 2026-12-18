package io.github.wilsonnet.droidsentenceminer.dict

import io.github.wilsonnet.droidsentenceminer.lang.de.GermanLanguage
import org.junit.Assert.assertEquals
import org.junit.Test

class UnknownWordTest {
    private val german: (Char) -> Boolean = GermanLanguage::isTargetChar

    private fun selected(text: String, index: Int, isWordChar: ((Char) -> Boolean)?): String {
        val range = UnknownWord.rangeAt(text = text, index = index, isWordChar = isWordChar)
        return text.substring(startIndex = range.first, endIndex = range.last + 1)
    }

    @Test
    fun `a German compound no dictionary lists is taken whole`() {
        assertEquals("Donaudampfschiff", selected(text = "Das Donaudampfschiff fährt.", index = 8, isWordChar = german))
    }

    @Test
    fun `Japanese text tapped with German set selects one character, not the line`() {
        // Regression: a video subtitle tap looked up 何考えてるんだか (kana are letters).
        assertEquals("考", selected(text = "まったく 何考えてるんだか", index = 6, isWordChar = german))
    }

    @Test
    fun `without compound splitting only the tapped character`() {
        assertEquals("o", selected(text = "Donau", index = 1, isWordChar = null))
    }
}
