package io.github.wilsonnet.droidsentenceminer.dict

import org.junit.Assert.assertEquals
import org.junit.Test

class HanjaHeadwordsTest {
    private fun term(expression: String, reading: String = "", sequence: Long = 1L): TermResult {
        val result =
            TermResult(
                dictId = 1L,
                dictionaryTitle = "KRDICT EN",
                dictionaryPriority = 0,
                expression = expression,
                reading = reading,
                definitionTags = "",
                rules = "n",
                score = 0,
                glossaryJson = """["$sequence"]""",
                sequence = sequence,
                termTags = "",
                matchedForm = "사과",
                deinflectionReasons = emptyList(),
            )
        return result
    }

    private fun merged(surface: String, terms: List<TermResult>): List<Pair<String, String>> {
        val rows = HanjaHeadwords.merge(surface = surface, terms = terms)
        return rows.map { it.expression to it.reading }
    }

    @Test
    fun `a hanja row and its hangul twin become one headword`() {
        val terms =
            listOf(term("사과"), term("沙果", reading = "사과"), term("謝過", reading = "사과", sequence = 2L), term("사과", sequence = 2L))
        assertEquals(listOf("사과" to "沙果", "사과" to "謝過"), merged(surface = "사과", terms = terms))
    }

    @Test
    fun `native homographs keep their own row`() {
        val terms = listOf(term("배"), term("배", sequence = 2L), term("倍", reading = "배", sequence = 2L))
        assertEquals(listOf("배" to "", "배" to "倍"), merged(surface = "배", terms = terms))
    }

    @Test
    fun `a word looked up in hanja stays in hanja`() {
        assertEquals(listOf("沙果" to "사과"), merged(surface = "沙果", terms = listOf(term("沙果", reading = "사과"))))
    }

    @Test
    fun `the hangul row's fuller entry is the one kept`() {
        val full = term("친구").copy(glossaryJson = """["friend", "examples"]""")
        val rows = HanjaHeadwords.merge(surface = "친구", terms = listOf(term("親舊", reading = "친구"), full))
        assertEquals(listOf(full.copy(reading = "親舊")), rows)
    }
}
