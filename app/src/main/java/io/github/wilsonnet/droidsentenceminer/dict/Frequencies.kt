package io.github.wilsonnet.droidsentenceminer.dict

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull

/**
 * One frequency row of a Yomitan frequency dictionary (JPDB, BCCWJ, Jiten…) for a headword.
 *
 * @property dictionary The dictionary's title, as Yomitan's `{frequencies}` names it.
 * @property value The number Yomitan sorts and averages by (0 when the row has none).
 * @property display What the dictionary wants shown (`"1234㋕"`), else [value].
 * @property isOccurrenceBased Whether the dictionary counts occurrences (higher = more common) instead of ranking.
 */
data class Frequency(val dictionary: String, val value: Long, val display: String, val isOccurrenceBased: Boolean)

/**
 * Yomitan's frequency handling: which `freq` meta rows belong to a headword, how a row's value is
 * read (`translator.js` `_getFrequencyInfo`), the `{frequencies}` card list and the
 * `{frequency-harmonic-rank}` sort number (`anki-note-data-creator.js`).
 */
object Frequencies {
    /** Yomitan's `{frequency-harmonic-rank}` when no dictionary ranks the word. */
    const val NO_RANK = 9_999_999L

    private const val OCCURRENCE_BASED = "occurrence-based"
    private const val VALUE_SEPARATOR = """<span class="dsm-freq-sep">,</span> """
    private val leadingNumber = Regex("""^\d+""")
    private val anyNumber = Regex("""[+-]?(\d+(\.\d*)?|\.\d+)([eE][+-]?\d+)?""")
    private val valueMark = Regex("""^(\d[\d,.]*)(.*)$""")
    private val json = Json { isLenient = true }

    /**
     * The frequency rows of [metas] for headword [expression] read [reading], in [metas]' order
     * (dictionary priority). A row with its own reading only counts for that reading.
     */
    fun forHeadword(metas: List<TermMetaResult>, expression: String, reading: String?): List<Frequency> {
        val headwordReading = reading?.takeIf { it.isNotBlank() } ?: expression
        val rows = metas.filter { it.mode == "freq" && it.expression == expression }
        return rows.mapNotNull { parse(meta = it, reading = headwordReading) }.distinct()
    }

    /** [meta]'s frequency for a headword read [reading]; null for another reading or an unreadable row. */
    fun parse(meta: TermMetaResult, reading: String): Frequency? {
        val data = runCatching { json.parseToJsonElement(meta.dataJson) }.getOrNull()
        val rowReading = ((data as? JsonObject)?.get("reading") as? JsonPrimitive)?.takeIf { it.isString }?.content
        val frequency = if (rowReading != null) (data as JsonObject)["frequency"] else data
        val isOtherReading = rowReading != null && kanaKey(rowReading) != kanaKey(reading)
        val info = if (isOtherReading) null else info(frequency)
        return info?.let { (value, display) ->
            Frequency(
                dictionary = meta.dictionaryTitle,
                value = value,
                display = display ?: value.toString(),
                isOccurrenceBased = meta.frequencyMode == OCCURRENCE_BASED,
            )
        }
    }

    /**
     * Yomitan's `{frequency-harmonic-rank}`: the harmonic mean of each rank-based dictionary's first
     * value (a display value's leading number wins), [NO_RANK] when there is none.
     */
    fun harmonicRank(frequencies: List<Frequency>): Long {
        val ranks =
            frequencies
                .asSequence()
                .filter { !it.isOccurrenceBased }
                .distinctBy { it.dictionary }
                .mapNotNull { rankOf(it) }
                .toList()
        val rank = if (ranks.isEmpty()) NO_RANK else (ranks.size / ranks.sumOf { 1.0 / it }).toLong()
        return rank
    }

    /** Yomitan's `{frequencies}` field: `<ul style="text-align: left;"><li>JPDBv2㋕: 1234</li>…</ul>`; empty when none. */
    fun cardHtml(frequencies: List<Frequency>): String {
        if (frequencies.isEmpty()) return ""
        val items = frequencies.joinToString(separator = "", transform = ::cardItem)
        return """<ul style="text-align: left;">$items</ul>"""
    }

    /**
     * The popup's frequency row: one chip per dictionary (its title, then its values), the number
     * set apart from a trailing mark like JPDB's ㋕ (kana reading). Empty when none.
     */
    fun popupHtml(frequencies: List<Frequency>): String {
        if (frequencies.isEmpty()) return ""
        val chips =
            frequencies.groupBy { it.dictionary }.entries.joinToString(separator = "") { (dictionary, rows) ->
                val values = rows.joinToString(separator = VALUE_SEPARATOR) { valueHtml(it.display) }
                """<span class="dsm-freq"><span class="dsm-freq-dict">${GlossaryHtml.escape(dictionary)}</span>""" +
                    """<span class="dsm-freq-value">$values</span></span>"""
            }
        return """<div class="dsm-freqs">$chips</div>"""
    }

    /**
     * [frequencies] from the dictionaries cards get: [titles] are base titles
     * ([YomitanImporter.baseDictionaryTitle], so an updated Jiten stays picked); null = all.
     */
    fun forCard(frequencies: List<Frequency>, titles: Set<String>?): List<Frequency> {
        if (titles == null) return frequencies
        val picked = frequencies.filter { YomitanImporter.baseDictionaryTitle(it.dictionary) in titles }
        return picked
    }

    /** The popup's chips for headword [expression] read [reading] ([popupHtml] of [forHeadword]). */
    fun popupFor(metas: List<TermMetaResult>, expression: String, reading: String?): String =
        popupHtml(forHeadword(metas = metas, expression = expression, reading = reading))

    // One `{frequencies}` line.
    private fun cardItem(frequency: Frequency): String =
        "<li>${GlossaryHtml.escape(frequency.dictionary)}: ${GlossaryHtml.escape(frequency.display)}</li>"

    // A value with its trailing mark (㋕, "(84)") in a quieter span.
    private fun valueHtml(display: String): String {
        val match = valueMark.find(display.trim())
        val mark = match?.run { groupValues[2] }.orEmpty()
        val html =
            if (match == null || mark.isBlank()) {
                GlossaryHtml.escape(display)
            } else {
                GlossaryHtml.escape(match.groupValues[1]) + """<span class="dsm-freq-mark">${GlossaryHtml.escape(mark)}</span>"""
            }
        return html
    }

    // Yomitan's getFrequencyNumbers: a display value's leading number, else the value; positive only.
    private fun rankOf(frequency: Frequency): Long? {
        val leading = leadingNumber.find(frequency.display)?.value
        val fromDisplay = leading?.toLongOrNull()?.takeIf { it > 0 }
        return fromDisplay ?: frequency.value.takeIf { it > 0 }
    }

    // _getFrequencyInfo: a number, a string (its first number is the value) or {value, displayValue}.
    private fun info(frequency: JsonElement?): Pair<Long, String?>? {
        val result =
            when (frequency) {
                is JsonObject -> {
                    val value = (frequency["value"] as? JsonPrimitive)?.takeIf { !it.isString }?.doubleOrNull
                    val display = (frequency["displayValue"] as? JsonPrimitive)?.takeIf { it.isString }?.content
                    (value?.toLong() ?: 0L) to display
                }

                is JsonPrimitive if frequency.isString -> {
                    val number = anyNumber.find(frequency.content)?.run { value.toDoubleOrNull() }
                    (number?.toLong() ?: 0L) to frequency.content
                }

                is JsonPrimitive -> {
                    frequency.doubleOrNull?.let { it.toLong() to null }
                }

                is JsonArray, null -> {
                    null
                }
            }
        return result
    }
}
