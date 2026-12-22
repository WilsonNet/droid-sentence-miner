package io.github.wilsonnet.droidsentenceminer.dict

/**
 * The popup's kanji page: a kanji's entry in each kanji dictionary (KANJIDIC), and the tappable
 * kanji of a headword that open it.
 */
object KanjiHtml {
    /** Marks a headword's kanji that have a page; `data-kanji` holds the character. */
    const val KANJI_CLASS = "dsm-kanji"

    private const val PAGE_CSS = """
.k-meanings { font-size: 1.2em; font-weight: 600; line-height: 1.4; margin: 2px 0 12px; }
.k-facts { display: grid; grid-template-columns: max-content 1fr; column-gap: 16px; row-gap: 8px; margin: 0; align-items: baseline; }
.k-facts dt { font-size: 0.85em; opacity: 0.75; }
.k-facts dd { margin: 0; min-width: 0; }
.k-readings { display: flex; flex-wrap: wrap; gap: 2px 16px; list-style: none; margin: 0; padding: 0; font-size: 1.1em; }
.k-readings li { margin: 0; }
.k-okurigana { opacity: 0.7; }
.k-more { margin-top: 14px; }
.k-more summary { color: var(--accent); font-size: 0.9em; font-weight: 600; padding: 10px 0; cursor: pointer; }
.k-more .k-facts { grid-template-columns: 1fr max-content; font-size: 0.9em; row-gap: 5px; }
.k-more dd { font-variant-numeric: tabular-nums; }
"""

    /** [expression] with every character of [known] (the kanji that have an entry) marked as tappable. */
    fun headword(expression: String, known: Set<String>): String {
        val html = StringBuilder()
        for (character in characters(expression)) {
            val text = GlossaryHtml.escape(character)
            if (character in known) {
                html.append("""<span class="$KANJI_CLASS" role="button" data-kanji="$text">$text</span>""")
            } else {
                html.append(text)
            }
        }
        return html.toString()
    }

    /** [text] split into characters: a kanji outside the BMP (𠮟) stays whole. */
    fun characters(text: String): List<String> {
        val characters = mutableListOf<String>()
        var index = 0
        while (index < text.length) {
            val end = text.offsetByCodePoints(index, 1)
            characters += text.substring(startIndex = index, endIndex = end)
            index = end
        }
        return characters
    }

    /** The page for one kanji: its [entries], one per dictionary, with the names in [tags] (by dictionary id). */
    fun page(entries: List<KanjiResult>, tags: Map<Long, List<TagEntity>>, isDark: Boolean): String {
        val body = entries.joinToString("") { entry -> section(entry = entry, tags = tags[entry.dictId].orEmpty()) }
        return GlossaryHtml.wrapDocument(bodyHtml = body, styles = PAGE_CSS, darkMode = isDark)
    }

    private fun section(entry: KanjiResult, tags: List<TagEntity>): String {
        val names = tags.associate { it.name to it.notes }
        val stats = KanjiFacts.stats(entry.statsJson)
        val main = KanjiFacts.main(stats)
        val rest = stats - KanjiFacts.MAIN_STATS.toSet()
        val meanings = GlossaryHtml.escape(KanjiFacts.meanings(entry.meaningsJson).joinToString(", "))
        val html = StringBuilder()
        html.append("""<div class="gloss-dictionary">${GlossaryHtml.escape(entry.dictionaryTitle)}</div>""")
        if (meanings.isNotEmpty()) html.append("""<div class="k-meanings">$meanings</div>""")
        html.append("""<dl class="k-facts">""")
        html.append(readings(label = "On", readings = entry.onyomi))
        html.append(readings(label = "Kun", readings = entry.kunyomi))
        main.forEach { (label, value) -> html.append(fact(label = label, value = value)) }
        html.append("</dl>")
        if (rest.isNotEmpty()) {
            html.append("""<details class="k-more"><summary>Codes and book numbers</summary><dl class="k-facts">""")
            rest.forEach { (key, value) ->
                html.append(fact(label = names[key].orEmpty().ifBlank { key }, value = value))
            }
            html.append("</dl></details>")
        }
        return html.toString()
    }

    private fun fact(label: String, value: String): String =
        "<dt>${GlossaryHtml.escape(label)}</dt><dd>${GlossaryHtml.escape(value)}</dd>"

    // One list item per reading, so a tap on た.べる looks up たべる and not the readings after it.
    private fun readings(label: String, readings: String): String {
        val items = readings.split(' ').filter { it.isNotBlank() }
        val list = items.joinToString("") { "<li>${reading(it)}</li>" }
        return if (items.isEmpty()) "" else """<dt>$label</dt><dd lang="ja"><ul class="k-readings">$list</ul></dd>"""
    }

    // KANJIDIC writes okurigana after a dot (た.べる): dimmed here instead.
    private fun reading(text: String): String {
        val stem = GlossaryHtml.escape(text.substringBefore('.'))
        val okurigana = GlossaryHtml.escape(text.substringAfter(delimiter = '.', missingDelimiterValue = ""))
        return if (okurigana.isEmpty()) stem else """$stem<span class="k-okurigana">$okurigana</span>"""
    }
}
