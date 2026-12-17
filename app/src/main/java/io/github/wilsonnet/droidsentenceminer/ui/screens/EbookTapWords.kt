package io.github.wilsonnet.droidsentenceminer.ui.screens

import io.github.wilsonnet.droidsentenceminer.dict.TermLookup
import io.github.wilsonnet.droidsentenceminer.ebook.TapWindow
import io.github.wilsonnet.droidsentenceminer.lang.Languages
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async

/**
 * The dictionary word under a tap on the book, started when the finger lands: the page reports
 * the press ([prefetch]) and the tap ([wordAt]) separately, and the scan (100–200 ms) runs during
 * the 80–120 ms a finger rests on the glass. A press that turns into a drag only costs a scan in
 * the background. Main thread only.
 */
internal class EbookTapWords(private val lookup: TermLookup, private val scope: CoroutineScope) {
    private var key: Pair<String, Int>? = null
    private var pending: Deferred<IntRange>? = null

    /** Starts finding the word at [index] of [text] (the press under the finger). */
    fun prefetch(text: String, index: Int) {
        val pressed = text to index
        if (pressed != key) {
            key = pressed
            pending = scope.async { find(text = text, index = index) }
        }
    }

    /** The range of [text] to look up for a tap at [index]; empty when there is nothing. */
    suspend fun wordAt(text: String, index: Int): IntRange {
        val started = pending?.takeIf { key == text to index }
        return started?.await() ?: find(text = text, index = index)
    }

    // Only the text near the tap: scanning a whole paragraph cost ~0.7 s per tap.
    private suspend fun find(text: String, index: Int): IntRange {
        val window = TapWindow.around(text = text, index = index, maxTermLength = Languages.current.maxTermLength)
        val local = lookup.wordAtTap(text = text.substring(window), index = index - window.first)
        val range =
            if (local.isEmpty()) {
                local
            } else {
                IntRange(start = local.first + window.first, endInclusive = local.last + window.first)
            }
        return range
    }
}
