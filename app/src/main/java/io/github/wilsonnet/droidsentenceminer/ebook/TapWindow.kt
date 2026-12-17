package io.github.wilsonnet.droidsentenceminer.ebook

/**
 * The part of a tapped paragraph worth scanning for the word under the finger. The dictionary
 * scan costs per character of its text (every position's candidate forms are deinflected and
 * queried): on the Xiaomi Pad 7 a 242-character paragraph took 709 ms, 48 characters around the
 * tap 208 ms, 32 characters 150 ms. A word covering the tap starts at most [maxTermLength] − 1
 * characters before it and ends within [maxTermLength] after, so the window is that much either
 * side, and never reaches back past the start of the tapped sentence.
 */
object TapWindow {
    private const val SENTENCE_ENDS = "。！？!?．\n"

    /** The range of [text] to scan for a tap at [index]. */
    fun around(text: String, index: Int, maxTermLength: Int): IntRange {
        val at = index.coerceIn(minimumValue = 0, maximumValue = maxOf(a = 0, b = text.length - 1))
        var start = maxOf(a = 0, b = at - maxTermLength)
        val sentence = (at - 1 downTo start).firstOrNull { text[it] in SENTENCE_ENDS }
        if (sentence != null) start = sentence + 1
        // In a spaced language a window that starts mid-word begins at the next word.
        if (sentence == null && start > 0 && !text[start - 1].isWhitespace()) {
            val space = (start until at).firstOrNull { text[it].isWhitespace() }
            if (space != null) start = space + 1
        }
        val end = minOf(a = text.length, b = at + maxTermLength)
        return start until end
    }
}
