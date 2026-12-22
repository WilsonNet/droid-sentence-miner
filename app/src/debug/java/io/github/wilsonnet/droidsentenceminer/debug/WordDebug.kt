package io.github.wilsonnet.droidsentenceminer.debug

import android.app.Application
import io.github.wilsonnet.droidsentenceminer.AppContainer
import io.github.wilsonnet.droidsentenceminer.dict.KanjiHtml
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject

/** Debug endpoints for a looked-up word's kanji pages and pronunciation. */
internal object WordDebug {
    private const val NANOS_PER_MS = 1_000_000

    /** Paths answered by [handle]. */
    val PATHS = setOf("/kanji", "/pronunciation")

    /** `/kanji?c=` or `/pronunciation?word=`. */
    fun handle(app: Application, path: String, params: Map<String, String>): JSONObject =
        if (path == "/kanji") kanji(app, params["c"].orEmpty()) else pronunciation(app, params["word"].orEmpty())

    // The kanji of [text] that are tappable in the popup, and their entries.
    private fun kanji(app: Application, text: String): JSONObject {
        val lookup = AppContainer.from(app).lookup
        return runBlocking {
            val entries = lookup.lookupKanji(KanjiHtml.characters(text))
            val rows =
                entries.map { entry ->
                    JSONObject()
                        .put("kanji", entry.character)
                        .put("dictionary", entry.dictionaryTitle)
                        .put("on", entry.onyomi)
                        .put("kun", entry.kunyomi)
                        .put("meanings", JSONArray(entry.meaningsJson))
                        .put("stats", JSONObject(entry.statsJson))
                }
            JSONObject()
                .put("ok", true)
                .put("tappable", JSONArray(lookup.lookup(text).kanji.toList()))
                .put("entries", JSONArray(rows))
        }
    }

    // What the popup's speaker plays for each headword of [word]: the source and size of its recording.
    private fun pronunciation(app: Application, word: String): JSONObject {
        val container = AppContainer.from(app)
        return runBlocking {
            val details = container.lookup.lookup(word)
            val rows =
                details.entries.indices.map { index ->
                    val entry = details.forEntry(index)
                    val started = System.nanoTime()
                    val found = container.miner.pronunciation.recordings(word = word, details = entry)
                    val clip = found.firstNotNullOfOrNull { it.load() }
                    val bytes = clip?.bytes
                    JSONObject()
                        .put("headword", entry.baseForm)
                        .put("reading", entry.reading)
                        .put("recordings", JSONArray(found.map { it.name }))
                        .put("source", clip?.source ?: JSONObject.NULL)
                        .put("bytes", bytes?.size ?: 0)
                        .put("ms", (System.nanoTime() - started) / NANOS_PER_MS)
                }
            JSONObject().put("ok", true).put("entries", JSONArray(rows))
        }
    }
}
