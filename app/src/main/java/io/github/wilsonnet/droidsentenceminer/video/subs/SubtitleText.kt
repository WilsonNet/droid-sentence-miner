package io.github.wilsonnet.droidsentenceminer.video.subs

import io.github.wilsonnet.droidsentenceminer.lang.LanguageModule
import io.github.wilsonnet.droidsentenceminer.lang.Languages
import java.text.Normalizer

/**
 * Subtitle text as a card sentence: broadcast-caption markup (speaker labels, narration brackets,
 * music and sound-effect lines, half-width katakana) removed or normalized.
 */
object SubtitleText {
    // Unicode's Halfwidth Katakana / CJK punctuation block (｡｢｣､･ｦ…ﾟ): NFKC gives the normal forms.
    private const val HALFWIDTH_FIRST = '｡'
    private const val HALFWIDTH_LAST = 'ﾟ'

    // A leading speaker label, "(ﾕｳﾘ)竜也", "（竜也）はい", "[JOHN] Hi": short, no nested brackets.
    private val LABEL = Regex("""^\s*[(（\[［]([^()（）\[\]［］]{1,16})[)）\]］]\s*""")

    // An SDH label in capitals: "JOHN: Hi", "DR. SMITH: …".
    private val CAPS_LABEL = Regex("""^\s*\p{Lu}[\p{Lu}\d .'-]{0,24}:\s+""")

    // A dash that marks a speaker change: "- Hi." / "－はい".
    private val DASH = Regex("""^\s*[-‐－–—]\s*""")

    // Characters of a music line: notes, wave dashes, long dashes and spaces only.
    private val MUSIC_ONLY = Regex("""^[\s♪♫♬♩～〜~ー―\-・…]*$""")
    private val NOTES = Regex("""[♪♫♬♩]""")
    private val OPENERS = listOf('<', '＜', '≪', '《')
    private val CLOSERS = listOf('>', '＞', '≫', '》')

    /**
     * [text] (a cue's display text, lines separated by `\n`) as a sentence for a card: half-width
     * katakana NFKC-normalized, speaker labels at line start removed (`(ﾕｳﾘ)`, `（竜也）`, `[JOHN]`,
     * `JOHN:`), label-only and sound-effect lines (`(銃声)`) and music lines (`♬～`) dropped,
     * narration brackets (`<…>`, `＜…＞`, `≪…≫`) unwrapped, note symbols removed. Wrapped lines are
     * joined the way [language] joins rows; a speaker change becomes a space. Empty when nothing
     * spoken is left.
     */
    fun forCard(text: String, language: LanguageModule = Languages.current): String {
        val lines = normalizeHalfwidth(text).split('\n').mapNotNull { cleanLine(it) }
        var sentence = ""
        for (line in lines) {
            sentence =
                when {
                    sentence.isEmpty() -> line.text
                    line.isNewSpeaker -> "$sentence ${line.text}"
                    else -> language.joinRows(previous = sentence, next = line.text)
                }
        }
        return sentence.trim()
    }

    /**
     * True when [cue] carries no speech to sync against: ASS signs, karaoke and OP/ED styles
     * ([SubtitleCue.isSign]), music lines, songs (lines that start with a note), and lines that are
     * only labels or sound effects.
     */
    fun isNonSpeech(cue: SubtitleCue, language: LanguageModule = Languages.current): Boolean {
        val isSong =
            cue.text
                .trimStart()
                .firstOrNull()
                ?.let { NOTES.matches(it.toString()) } == true
        return cue.isSign || isSong || forCard(text = cue.text, language = language).isEmpty()
    }

    /** [text] for the screen: only half-width katakana/punctuation NFKC-normalized, line breaks kept. */
    fun forDisplay(text: String): String = normalizeHalfwidth(text)

    /** [text] with every run of half-width katakana/punctuation NFKC-normalized (ﾄﾞﾓﾝ → ドモン). */
    fun normalizeHalfwidth(text: String): String {
        if (text.none { it in HALFWIDTH_FIRST..HALFWIDTH_LAST }) return text
        val out = StringBuilder(text.length)
        var i = 0
        while (i < text.length) {
            var end = i
            while (end < text.length && text[end] in HALFWIDTH_FIRST..HALFWIDTH_LAST) end++
            if (end > i) {
                out.append(Normalizer.normalize(text.substring(startIndex = i, endIndex = end), Normalizer.Form.NFKC))
                i = end
            } else {
                out.append(text[i])
                i++
            }
        }
        return out.toString()
    }

    // One line's spoken text, or null when the line is markup only.
    private fun cleanLine(raw: String): CardLine? {
        var line = raw.trim()
        var isNewSpeaker = false
        DASH.find(line)?.let { dash ->
            line = line.substring(dash.range.last + 1)
            isNewSpeaker = true
        }
        var label = LABEL.find(line) ?: CAPS_LABEL.find(line)
        while (label != null) {
            line = line.substring(label.range.last + 1)
            isNewSpeaker = true
            label = LABEL.find(line) ?: CAPS_LABEL.find(line)
        }
        line = unwrapNarration(line).replace(NOTES, "").trim()
        return if (MUSIC_ONLY.matches(line)) null else CardLine(text = line, isNewSpeaker = isNewSpeaker)
    }

    private fun unwrapNarration(line: String): String {
        var text = line.trim()
        if (text.firstOrNull() in OPENERS) text = text.drop(1)
        if (text.lastOrNull() in CLOSERS) text = text.dropLast(1)
        return text.trim()
    }

    // A cleaned line and whether a speaker label or dash started it.
    private data class CardLine(val text: String, val isNewSpeaker: Boolean)
}
