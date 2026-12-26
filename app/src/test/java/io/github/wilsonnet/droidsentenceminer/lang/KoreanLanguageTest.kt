package io.github.wilsonnet.droidsentenceminer.lang

import io.github.wilsonnet.droidsentenceminer.lang.ko.KoreanLanguage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class KoreanLanguageTest {
    // The first way [surface] can come from [term] listed as [rules], as its popup reasons; null = not found.
    private fun reasons(surface: String, term: String, rules: String): List<String>? {
        val mask = KoreanLanguage.ruleMask(rules)
        val found =
            KoreanLanguage.deinflect(surface).firstOrNull {
                it.term == term && KoreanLanguage.termMatches(conditions = it.conditions, ruleMask = mask)
            }
        return found?.run { reasons.toList() }
    }

    private fun lengths(text: String, position: Int): List<Int> {
        val lengths = KoreanLanguage.candidateLengths(text = text, position = position, maxLength = KoreanLanguage.maxTermLength)
        return lengths.toList()
    }

    // Each case is "surface term rules"; rules may be missing.
    private fun assertFound(vararg cases: String) {
        val missing =
            cases.filter { case ->
                val parts = case.split(' ')
                reasons(surface = parts[0], term = parts[1], rules = parts.drop(2).joinToString(" ")) == null
            }
        assertEquals(emptyList<String>(), missing)
    }

    // Yomitan's own Korean tests (test/language/korean-transforms.test.js, GPL-3.0): valid, term, source, rule.
    @Test
    fun `every inflection yomitan undoes is undone`() {
        val lines =
            File("src/test/resources/korean-deinflection.tsv").readLines().filter { it.isNotBlank() }
        val cases = lines.map { it.split('\t') }.filter { it.first() == "+" }
        val missing = cases.filter { reasons(surface = it[2], term = it[1], rules = it[3]) == null }.map { it.drop(1) }
        assertTrue(cases.size > 600)
        assertEquals(emptyList<Any>(), missing)
    }

    @Test
    fun `particles stack on nouns`() {
        assertFound(
            "학교에서는 학교 n",
            "사람들에게만은 사람 n",
            "서울로 서울 n",
            "친구를 친구 n",
            "집까지도 집 n",
            "빨리도 빨리",
            "내가 나 pn",
            "이건 이것 pn",
            "누가 누구 pn",
            "3월에는 3월 n",
        )
        assertEquals(listOf("에서 (at, from)", "는 (topic)"), reasons(surface = "학교에서는", term = "학교", rules = "n"))
    }

    @Test
    fun `a particle fits the sound before it`() {
        assertNull(reasons(surface = "사과", term = "사", rules = "n"))
        assertNull(reasons(surface = "회의을", term = "회의", rules = "n"))
        assertNull(reasons(surface = "마은", term = "마", rules = "n"))
    }

    @Test
    fun `the copula comes off nouns`() {
        assertFound(
            "학생입니다 학생 n",
            "친구예요 친구 n",
            "친구였다 친구 n",
            "학생이에요 학생 n",
            "학생이라서 학생 n",
            "의사인데요 의사 n",
            "학생들이었습니다 학생 n",
        )
    }

    @Test
    fun `everyday speech is undone`() {
        assertFound(
            "하는데요 하다 v",
            "갈게요 가다 v",
            "먹기는 먹다 v",
            "해봤는데 하다 v",
            "도와주세요 돕다 v",
            "보고싶어요 보다 v",
            "먹지마 먹다 v",
            "간다는 가다 v",
            "들었어요 듣다 v",
            "추워서 춥다 adj",
            "몰라요 모르다 v",
            "그랬어 그렇다 adj",
            "구글링했어 구글링 n",
        )
    }

    @Test
    fun `verb endings never match words without a part of speech`() {
        assertNull(reasons(surface = "먹었다", term = "먹다", rules = ""))
        assertTrue(KoreanLanguage.termMatches(conditions = 0L, ruleMask = 0L))
    }

    @Test
    fun `scanning tries every length of a phrase and whole following phrases`() {
        assertEquals(listOf(1, 2, 5, 8), lengths(text = "눈이 높다 그래", position = 0))
        assertEquals(listOf(1), lengths(text = "눈이 높다", position = 1))
        assertEquals(listOf(2, 3, 4), lengths(text = "LG전자", position = 0))
        assertEquals(emptyList<Int>(), lengths(text = "LG전자", position = 1))
        assertEquals(listOf(1, 2), lengths(text = "LG전자", position = 2))
    }

    @Test
    fun `words are respelled the way they are said`() {
        val expected =
            mapOf(
                "국물" to "궁물", "같이" to "가치", "학교" to "학꾜", "독립" to "동닙", "신라" to "실라", "좋다" to "조타", "없어" to "업써",
                "못하다" to "모타다", "많아" to "마나", "축하" to "추카", "읽는" to "잉는", "앉다" to "안따", "값이" to "갑씨", "옷이" to "오시",
                "한국어" to "한구거", "굳이" to "구지", "십리" to "심니", "넓다" to "널따", "강아지" to "강아지", "설날" to "설랄",
            )
        assertEquals(
            expected,
            expected.mapValues { (word, _) ->
                KoreanLanguage.respell(word = word, isDictionaryForm = false)
            },
        )
        assertEquals("신따", KoreanLanguage.respell(word = "신다", isDictionaryForm = true))
        assertEquals("간다", KoreanLanguage.respell(word = "간다", isDictionaryForm = false))
    }

    @Test
    fun `chat jamo and spacing survive ocr clean-up`() {
        assertEquals("ㅋㅋㅋ 진짜?", KoreanLanguage.normalizeOcr("ㅋㅋㅋ  진짜 ？"))
        assertTrue(KoreanLanguage.looksLikeText("네."))
        assertFalse(KoreanLanguage.looksLikeText("Hello 123"))
        assertEquals("안녕 친구", KoreanLanguage.joinRows(previous = "안녕", next = "친구"))
    }
}
