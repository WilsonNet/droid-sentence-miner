package io.github.wilsonnet.droidsentenceminer.lang.ja

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class JapaneseKanaTest {
    @Test
    fun `katakana written for effect gets a hiragana variant`() {
        assertEquals(listOf("ハナシ", "はなし"), JapaneseKana.variants("ハナシ"))
        assertEquals("かわいい", JapaneseKana.toHiragana("カワイイ"))
    }

    @Test
    fun `hiragana gets a katakana variant`() {
        assertEquals(listOf("てれび", "テレビ"), JapaneseKana.variants("てれび"))
    }

    @Test
    fun `kanji only text has no variant`() {
        assertEquals(listOf("話"), JapaneseKana.variants("話"))
    }

    @Test
    fun `prolonged mark is spelled out like Yomitan`() {
        assertEquals("そうだ", JapaneseKana.toHiragana("ソーダ"))
        assertEquals("すごうい", JapaneseKana.toHiragana("スゴーイ"))
        assertEquals("らあめん", JapaneseKana.toHiragana("ラーメン"))
        assertEquals("のー", JapaneseKana.toHiragana("ノー"))
        assertEquals("ーあ", JapaneseKana.toHiragana("ーア"))
    }

    @Test
    fun `small ka and ke stay katakana`() {
        assertEquals("いっヶげつ", JapaneseKana.toHiragana("イッヶゲツ"))
    }

    @Test
    fun `katakana inflections deinflect through the hiragana variant`() {
        val terms = JapaneseLanguage.deinflect("ハナシテ").map { it.term }
        assertTrue("はなす" in terms)
        assertTrue("ハナシテ" in terms)
    }

    @Test
    fun `mixed kanji and katakana converts only the kana`() {
        assertTrue("話す" in JapaneseLanguage.deinflect("話シテ").map { it.term })
    }

    @Test
    fun `original surface candidates come first`() {
        assertEquals("ハナシ", JapaneseLanguage.deinflect("ハナシ").first().term)
    }

    @Test
    fun `hiragana loanword is looked up as katakana`() {
        assertTrue("テレビ" in JapaneseLanguage.deinflect("てれび").map { it.term })
    }
}
