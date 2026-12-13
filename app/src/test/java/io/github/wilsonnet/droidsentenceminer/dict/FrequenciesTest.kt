package io.github.wilsonnet.droidsentenceminer.dict

import io.github.wilsonnet.droidsentenceminer.anki.AnkiFieldMapper
import io.github.wilsonnet.droidsentenceminer.anki.CardFields
import io.github.wilsonnet.droidsentenceminer.anki.CardValues
import io.github.wilsonnet.droidsentenceminer.anki.FrequencyPlacement
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

internal fun meta(dictionary: String, expression: String, data: String, mode: String? = "rank-based"): TermMetaResult {
    val result =
        TermMetaResult(
            dictId = dictionary.hashCode().toLong(),
            dictionaryTitle = dictionary,
            expression = expression,
            mode = "freq",
            dataJson = data,
            frequencyMode = mode,
        )
    return result
}

class FrequenciesTest {
    // Row shapes from the three dictionaries Yomitan recommends.
    private val metas =
        listOf(
            meta(dictionary = "JPDBv2㋕", expression = "方", data = """{"reading":"かた","frequency":{"value":521,"displayValue":"521"}}"""),
            meta(dictionary = "JPDBv2㋕", expression = "方", data = """{"reading":"ほう","frequency":{"value":67,"displayValue":"67"}}"""),
            meta(dictionary = "Jiten", expression = "方", data = """{"reading":"ほう","frequency":{"value":80,"displayValue":"80㋕"}}"""),
            meta(dictionary = "BCCWJ", expression = "方", data = """{"reading":"ほう","frequency":120}""", mode = null),
            meta(dictionary = "BCCWJ", expression = "方", data = """{"reading":"ほう","frequency":300}""", mode = null),
            meta(dictionary = "Occurrences", expression = "方", data = "5000", mode = "occurrence-based"),
            meta(dictionary = "JPDBv2㋕", expression = "方々", data = """{"value":9,"displayValue":"9"}"""),
        )

    @Test
    fun `keeps only rows of the headword's reading`() {
        val rows = Frequencies.forHeadword(metas = metas, expression = "方", reading = "ほう")
        assertEquals(listOf("67", "80㋕", "120", "300", "5000"), rows.map { it.display })
        val other = Frequencies.forHeadword(metas = metas, expression = "方", reading = "かた")
        assertEquals(listOf("521", "5000"), other.map { it.display })
    }

    @Test
    fun `reads numbers, strings and value objects like Yomitan`() {
        val string = Frequencies.parse(meta = meta(dictionary = "X", expression = "x", data = "\"1234 (5)\""), reading = "x")
        assertEquals(1234L, string?.value)
        assertEquals("1234 (5)", string?.display)
        val plain = Frequencies.parse(meta = meta(dictionary = "X", expression = "x", data = "42"), reading = "x")
        assertEquals("42", plain?.display)
    }

    @Test
    fun `harmonic rank uses each rank-based dictionary's first value`() {
        val rows = Frequencies.forHeadword(metas = metas, expression = "方", reading = "ほう")
        // 3 / (1/67 + 1/80 + 1/120): the occurrence-based dictionary and BCCWJ's second value are left out.
        assertEquals(83L, Frequencies.harmonicRank(rows))
        assertEquals(Frequencies.NO_RANK, Frequencies.harmonicRank(emptyList()))
    }

    @Test
    fun `card list matches Yomitan's frequencies field`() {
        val rows = Frequencies.forHeadword(metas = metas.take(3), expression = "方", reading = "ほう")
        assertEquals("""<ul style="text-align: left;"><li>JPDBv2㋕: 67</li><li>Jiten: 80㋕</li></ul>""", Frequencies.cardHtml(rows))
        assertEquals("", Frequencies.cardHtml(emptyList()))
    }

    @Test
    fun `popup groups a dictionary's values in one chip and sets the mark apart`() {
        val html = Frequencies.popupFor(metas = metas, expression = "方", reading = "ほう")
        assertEquals(4, Regex("""class="dsm-freq"""").findAll(html).count())
        assertTrue(html.contains("""80<span class="dsm-freq-mark">㋕</span>"""))
        assertTrue(html.contains("""120<span class="dsm-freq-sep">,</span> 300"""))
        assertEquals("", Frequencies.popupFor(metas = metas, expression = "無い", reading = "ない"))
    }

    @Test
    fun `Lapis fields match by name and the list can join the glossary`() {
        val fields = listOf("Expression", "MainDefinition", "Frequency", "FreqSort")
        val mapping = AnkiFieldMapper.automaticAssignment(fields)
        assertEquals(CardFields.FREQUENCY, mapping["Frequency"])
        assertEquals(CardFields.FREQ_SORT, mapping["FreqSort"])
        assertEquals(CardFields.MEANING, mapping["MainDefinition"])
        val values = mapOf(CardFields.MEANING to "<div>gloss</div>", CardFields.SENTENCE to "s")
        val before = FrequencyPlacement(target = CardFields.MEANING, isBefore = true)
        val placed = CardValues.withFrequency(values = values, html = "<ul></ul>", placement = before)
        assertEquals("<ul></ul><div>gloss</div>", placed[CardFields.MEANING])
        assertEquals(values, CardValues.withFrequency(values = values, html = "<ul></ul>", placement = FrequencyPlacement.NONE))
    }

    @Test
    fun `cards keep only the picked dictionaries, by base title`() {
        val rows = Frequencies.forHeadword(metas = metas, expression = "方", reading = "ほう")
        val jpdbOnly = Frequencies.forCard(frequencies = rows, titles = setOf("JPDBv2㋕"))
        assertEquals(listOf("67"), jpdbOnly.map { it.display })
        assertEquals(67L, Frequencies.harmonicRank(jpdbOnly))
        val dated = listOf(rows.first().copy(dictionary = "Jiten [2026-12-08]"))
        assertEquals(dated, Frequencies.forCard(frequencies = dated, titles = setOf("Jiten")))
        assertEquals(rows, Frequencies.forCard(frequencies = rows, titles = null))
    }

    @Test
    fun `matches katakana and hiragana readings equivalently`() {
        val hiraganaRow = meta(dictionary = "JPDBv2㋕", expression = "取る", data = """{"reading":"とる","frequency":264}""")
        val matched = Frequencies.forHeadword(metas = listOf(hiraganaRow), expression = "取る", reading = "トル")
        assertEquals(listOf("264"), matched.map { it.display })
    }
}
