package io.github.wilsonnet.droidsentenceminer.dict

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RecommendedMatchTest {
    // Which one-tap entry an installed dictionary's title marks as Installed.
    private fun matching(title: String): List<String> {
        val matches = RecommendedDictionaries.ALL.filter { it.matches(title) }
        return matches.map { it.id }
    }

    @Test
    fun `real installed titles match exactly one recommended dictionary`() {
        assertEquals(listOf("jitendex"), matching("Jitendex.org [2026-10-03]"))
        assertEquals(listOf("supaidex"), matching("Supaidex"))
        assertEquals(listOf("jmdict"), matching("JMdict [2026-12-11]"))
        assertEquals(listOf("kanjidic"), matching("KANJIDIC [2026-345]"))
        assertEquals(listOf("jmnedict"), matching("JMnedict [2026-10-29]"))
        assertEquals(listOf("pixiv-light"), matching("Pixiv Light [2026-10-31]"))
        assertEquals(listOf("jpdb-freq"), matching("JPDBv2㋕"))
        assertEquals(listOf("jiten-freq"), matching("Jiten"))
        assertEquals(listOf("bccwj-freq"), matching("BCCWJ"))
    }

    @Test
    fun `every recommended dictionary has a description`() {
        val missing = RecommendedDictionaries.ALL.filter { it.description.isBlank() }
        assertTrue("missing descriptions: ${missing.map { it.id }}", missing.isEmpty())
    }
}
