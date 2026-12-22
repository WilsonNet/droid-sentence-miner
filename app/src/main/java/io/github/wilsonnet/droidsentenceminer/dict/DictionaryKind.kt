package io.github.wilsonnet.droidsentenceminer.dict

import java.text.NumberFormat

/** Whether the dictionary has kanji entries (KANJIDIC): told by its content, so any Yomitan kanji dictionary counts. */
val DictionaryEntity.isKanjiDictionary: Boolean get() = kanjiCount > 0

/** What the dictionary holds, for its row in the list: "10,384 kanji", "437,367 terms". */
fun DictionaryEntity.contentSummary(): String {
    val terms = if (termCount > 0) "${grouped(termCount)} terms" else null
    val kanji = if (isKanjiDictionary) "${grouped(kanjiCount)} kanji" else null
    // Frequency and pitch lists have no entries, only data about other dictionaries' words.
    return listOfNotNull(terms, kanji).joinToString(" · ").ifEmpty { "Data about words" }
}

/** [revision] without the dictionary's own [name] some repeat in it (`JMnedict.2026-12-21`). */
fun shortRevision(name: String, revision: String): String =
    revision.removePrefix(name).trimStart('.', ' ', '_', '-').ifEmpty { revision }

private fun grouped(count: Long): String = NumberFormat.getIntegerInstance().format(count)
