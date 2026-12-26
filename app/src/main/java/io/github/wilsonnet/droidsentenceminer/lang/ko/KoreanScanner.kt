package io.github.wilsonnet.droidsentenceminer.lang.ko

import io.github.wilsonnet.droidsentenceminer.lang.kit.LatinText
import java.text.Normalizer

/**
 * Scanning and text clean-up. Spaces separate phrases (eojeol: a word with everything glued to it),
 * not dictionary words, so from the start of an eojeol every length is tried, then whole following
 * eojeols for idioms and phrases (눈이 높다); from inside one, only its rest (대한민국|헌법).
 */
internal object KoreanScanner {
    private const val MAX_EOJEOLS = 4
    private const val MIN_SCORE = 3.0
    private const val WIDE_FIRST = '！'
    private const val WIDE_LAST = '～'
    private const val WIDE_OFFSET = 0xFEE0
    private val SPACES = Regex("[\\s\u00A0\u202F\u3000]+")
    private val SPACE_BEFORE_MARK = Regex(" (?=[,.!?;:…])")
    private val EMPTY = IntArray(0)

    /** Lengths to look up at [position] of [text], shortest first, up to [maxLength]. */
    fun candidateLengths(text: String, position: Int, maxLength: Int): IntArray {
        val before = text.getOrNull(position - 1)
        val isInsideAlphabet = before != null && isAlphanumeric(before) && isAlphanumeric(text[position])
        if (!text[position].isLetterOrDigit() || isInsideAlphabet) return EMPTY
        val limit = minOf(a = text.length, b = position + maxLength)
        val lengths = ArrayList<Int>()
        val end = eojeolEnd(text = text, from = position)
        // A run of Latin letters or digits is not cut (LG전자: LG, LG전, LG전자).
        val first =
            (position + 1..end).first {
                it == end || !isAlphanumeric(text[it]) || !isAlphanumeric(text[it - 1])
            }
        (first..minOf(a = end, b = limit)).mapTo(lengths) { it - position }
        if (before == null || !before.isLetterOrDigit()) addPhrases(text = text, position = position, limit = limit, out = lengths)
        return lengths.toIntArray()
    }

    // Ends of the next eojeols, one space apart.
    private fun addPhrases(text: String, position: Int, limit: Int, out: MutableList<Int>) {
        var end = eojeolEnd(text = text, from = position)
        var count = 1
        while (count < MAX_EOJEOLS && isJoined(text = text, at = end, limit = limit)) {
            end = eojeolEnd(text = text, from = end + 1)
            if (end <= limit) out += end - position
            count++
        }
    }

    private fun isJoined(text: String, at: Int, limit: Int): Boolean =
        at + 1 < limit && text[at] == ' ' && text[at + 1].isLetterOrDigit()

    private fun eojeolEnd(text: String, from: Int): Int {
        var end = from
        while (end < text.length && text[end].isLetterOrDigit()) end++
        return end
    }

    /** A Hangul syllable or jamo. */
    fun isHangul(c: Char): Boolean = Character.UnicodeScript.of(c.code) == Character.UnicodeScript.HANGUL

    // Latin letters and digits, whose runs are one word.
    private fun isAlphanumeric(c: Char): Boolean = c.isDigit() || LatinText.isLatinLetter(c)

    /** Whether [text] reads as Korean; one syllable is a line of its own (네. 뭐?). */
    fun looksLikeText(text: String): Boolean =
        text.any(HangulJamo::isSyllable) && LatinText.score(text = text, isTarget = ::isHangul) >= MIN_SCORE

    /**
     * Composed syllables, half-width ASCII and single spaces. Not NFKC: it turns the ㅋㅋ and ㅠㅠ
     * of chats and comics into other code points that no dictionary or font expects.
     */
    fun normalizeOcr(text: String): String {
        val composed = Normalizer.normalize(text, Normalizer.Form.NFC)
        val narrow = composed.map { if (it in WIDE_FIRST..WIDE_LAST) it - WIDE_OFFSET else it }.joinToString("")
        return narrow.replace(SPACES, " ").replace(SPACE_BEFORE_MARK, "").trim()
    }
}
