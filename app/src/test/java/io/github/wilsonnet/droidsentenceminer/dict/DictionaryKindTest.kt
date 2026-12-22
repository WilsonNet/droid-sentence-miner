package io.github.wilsonnet.droidsentenceminer.dict

import org.junit.Assert.assertEquals
import org.junit.Test

class DictionaryKindTest {
    @Test
    fun `a revision loses the dictionary's name, and nothing else`() {
        assertEquals("2026-12-21", shortRevision(name = "JMnedict", revision = "JMnedict.2026-12-21"))
        assertEquals("26-12-20", shortRevision(name = "Jiten", revision = "Jiten 26-12-20"))
        assertEquals("2026.11.23.0", shortRevision(name = "Jitendex.org", revision = "2026.11.23.0"))
        assertEquals("Jiten", shortRevision(name = "Jiten", revision = "Jiten"))
    }

    @Test
    fun `a dictionary without entries isn't summed up as zero terms`() {
        val frequencies = DictionaryEntity(title = "BCCWJ", revision = "1")
        assertEquals("Data about words", frequencies.contentSummary())
        assertEquals("999 kanji", frequencies.copy(kanjiCount = 999).contentSummary())
    }
}
