package io.github.wilsonnet.droidsentenceminer.dict

/** Whether the dictionary has kanji entries (KANJIDIC): told by its content, so any Yomitan kanji dictionary counts. */
val DictionaryEntity.isKanjiDictionary: Boolean get() = kanjiCount > 0

/** What the dictionary holds, for its row in the list: "10384 kanji", "437367 terms". */
fun DictionaryEntity.contentSummary(): String {
    val terms = if (termCount > 0 || !isKanjiDictionary) "$termCount terms" else null
    val kanji = if (isKanjiDictionary) "$kanjiCount kanji" else null
    return listOfNotNull(terms, kanji).joinToString(" · ")
}
