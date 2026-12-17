package io.github.wilsonnet.droidsentenceminer.ebook

import org.junit.Assert.assertEquals
import org.junit.Test

class TapWindowTest {
    private val japanese = "吾輩は猫である。名前はまだ無い。どこで生れたかとんと見当がつかぬ。何でも薄暗いじめじめした所でニャーニャー泣いていた事だけは記憶している。"

    @Test
    fun `stops at the start of the tapped sentence`() {
        val index = japanese.indexOf("見当")
        val window = TapWindow.around(text = japanese, index = index, maxTermLength = 16)
        assertEquals("どこで生れたかとんと見当がつかぬ。何でも薄暗いじめじ", japanese.substring(window))
    }

    @Test
    fun `keeps the longest term either side of the tap inside a long sentence`() {
        val text = "ニャー".repeat(n = 20) + "泣いていた事だけは記憶している"
        val index = text.indexOf("記憶")
        val window = TapWindow.around(text = text, index = index, maxTermLength = 16)
        assertEquals(index - 16, window.first)
        assertEquals(text.length, window.last + 1)
    }

    @Test
    fun `a short paragraph is kept whole`() {
        val text = "吾輩は猫である"
        assertEquals(0 until text.length, TapWindow.around(text = text, index = 3, maxTermLength = 16))
    }

    @Test
    fun `a spaced language starts at a word`() {
        val text = "Alice was beginning to get very tired of sitting by her sister on the bank"
        val index = text.indexOf("sister")
        val window = TapWindow.around(text = text, index = index, maxTermLength = 8)
        assertEquals("by her sister o", text.substring(window))
    }
}
