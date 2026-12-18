package io.github.wilsonnet.droidsentenceminer.dict

/** The range a tap selects when no dictionary word covers the tapped character. */
internal object UnknownWord {
    /**
     * The run of [isWordChar] characters around [index] (a compound the dictionaries don't list),
     * or just the tapped character. [isWordChar] is the study language's script, not any letter:
     * with German set, a tap in Japanese text took the whole kana/kanji run as one "word" (every
     * kana is a letter), so a subtitle tap looked up the entire line.
     */
    fun rangeAt(text: String, index: Int, isWordChar: ((Char) -> Boolean)?): IntRange {
        val range =
            if (isWordChar == null || !isWordChar(text[index])) {
                index until index + 1
            } else {
                var start = index
                while (start > 0 && isWordChar(text[start - 1])) start--
                var end = index
                while (end < text.length && isWordChar(text[end])) end++
                start until end
            }
        return range
    }
}
