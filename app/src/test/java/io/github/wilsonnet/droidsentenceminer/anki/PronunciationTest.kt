package io.github.wilsonnet.droidsentenceminer.anki

import org.junit.Assert.assertEquals
import org.junit.Test

class PronunciationTest {
    @Test
    fun `recordings of one source are numbered, pitches tell themselves apart`() {
        val names = listOf("nhk16 クマ＼ [2]", "nhk16 ク＼マ [1]", "jpod", "jpod", "jpod")
        val expected = listOf("nhk16 クマ＼ [2]", "nhk16 ク＼マ [1]", "jpod", "jpod 2", "jpod 3")
        assertEquals(expected, Pronunciation.numbered(names))
    }
}
