package io.github.wilsonnet.droidsentenceminer.lang

import io.github.wilsonnet.droidsentenceminer.lang.de.GermanLanguage
import io.github.wilsonnet.droidsentenceminer.lang.en.EnglishLanguage
import io.github.wilsonnet.droidsentenceminer.lang.fr.FrenchLanguage
import io.github.wilsonnet.droidsentenceminer.lang.ja.JapaneseLanguage
import io.github.wilsonnet.droidsentenceminer.lang.ko.KoreanLanguage
import io.github.wilsonnet.droidsentenceminer.ui.components.namesOf
import org.junit.Assert.assertEquals
import org.junit.Test

class LanguageGuessTest {
    private fun guess(text: String, current: LanguageModule) =
        LanguageGuess.otherLanguages(text = text, current = current).map { it.code }

    @Test
    fun `Japanese text with German set points at Japanese`() {
        assertEquals(listOf("ja"), guess(text = "何考えてるんだか", current = GermanLanguage))
        assertEquals(listOf("ja"), guess(text = "何", current = EnglishLanguage))
    }

    @Test
    fun `Latin text with Japanese set lists every Latin-script language`() {
        assertEquals(listOf("en", "de", "fr"), guess(text = "Hause", current = JapaneseLanguage))
    }

    @Test
    fun `text in the study language's script suggests nothing`() {
        assertEquals(emptyList<String>(), guess(text = "考える", current = JapaneseLanguage))
        assertEquals(emptyList<String>(), guess(text = "Mädchen", current = GermanLanguage))
        assertEquals(emptyList<String>(), guess(text = "Hause", current = FrenchLanguage))
        assertEquals(emptyList<String>(), guess(text = "123 !", current = GermanLanguage))
    }

    @Test
    fun `names join with or`() {
        assertEquals("Japanese", namesOf(listOf("Japanese")))
        assertEquals("English or German", namesOf(listOf("English", "German")))
        assertEquals("English, German or French", namesOf(listOf("English", "German", "French")))
    }

    @Test
    fun `Hangul points at Korean and Korean text at nothing else`() {
        assertEquals(listOf("ko"), guess(text = "먹었어요", current = JapaneseLanguage))
        assertEquals(emptyList<String>(), guess(text = "먹었어요", current = KoreanLanguage))
        assertEquals(listOf("ja"), guess(text = "食べた", current = KoreanLanguage))
    }
}
