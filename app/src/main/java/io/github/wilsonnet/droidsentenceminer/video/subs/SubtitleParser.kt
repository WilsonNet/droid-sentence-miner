package io.github.wilsonnet.droidsentenceminer.video.subs

/**
 * Reads SRT, ASS/SSA and WebVTT subtitles into [SubtitleTrack]s. Forgiving on purpose: broadcast
 * and fan subtitles break numbering, repeat indices, mix line endings and start with a BOM.
 */
object SubtitleParser {
    private val ASS_SNIFF = Regex("""(?m)^\s*(\[Script Info]|\[Events]|Dialogue\s*:)""")
    private val VTT_SNIFF = Regex("""^\s*WEBVTT""")
    private const val FORMAT_SRT = "srt"
    private const val FORMAT_ASS = "ass"
    private const val FORMAT_VTT = "vtt"
    private const val BOM = '\uFEFF'

    /**
     * Parses [content] (already decoded, see [SubtitleFiles.decode]). The format comes from the
     * extension of [fileName] (`.srt`, `.ass`, `.ssa`, `.vtt`), else from the content. Cues are
     * sorted by start; empty and zero-length lines are dropped.
     */
    fun parse(content: String, fileName: String): SubtitleTrack {
        val text = content.trimStart(BOM).replace(oldValue = "\r\n", newValue = "\n").replace(oldChar = '\r', newChar = '\n')
        val format = formatOf(text = text, fileName = fileName)
        val cues =
            when (format) {
                FORMAT_ASS -> AssParser.parse(text)
                FORMAT_VTT -> VttParser.parse(text)
                else -> SrtParser.parse(text)
            }
        val kept = cues.filter { it.text.isNotBlank() && it.endMs > it.startMs }
        return SubtitleTrack(cues = kept.sortedBy { it.startMs }, format = format)
    }

    private fun formatOf(text: String, fileName: String): String {
        val extension = fileName.substringAfterLast('.', missingDelimiterValue = "").lowercase()
        return when {
            extension == "ass" || extension == "ssa" -> FORMAT_ASS
            extension == "vtt" -> FORMAT_VTT
            extension == "srt" -> FORMAT_SRT
            VTT_SNIFF.containsMatchIn(text) -> FORMAT_VTT
            ASS_SNIFF.containsMatchIn(text) -> FORMAT_ASS
            else -> FORMAT_SRT
        }
    }
}

/** SubRip reader: timing lines anchor the cues, so numbering may be missing, wrong or repeated. */
internal object SrtParser {
    // Formatting tags SRT players honour. Anything else in angle brackets is text (Japanese
    // broadcast captions write narration as <…>).
    private val TAGS = Regex("""</?(?:i|b|u|s)>|<font\b[^>]*>|</font>""", RegexOption.IGNORE_CASE)

    // ASS override blocks that some SRT files carry ({\an8}).
    private val OVERRIDES = Regex("""\{\\[^}]*\}""")
    private val INDEX = Regex("""^\s*\d+\s*$""")

    /** Cues of an SRT document with `\n` line endings. */
    fun parse(text: String): List<SubtitleCue> {
        val lines = text.split('\n')
        val cues = ArrayList<SubtitleCue>()
        var timing: Pair<Long, Long>? = null
        val body = ArrayList<String>()
        for ((i, line) in lines.withIndex()) {
            val next = SubtitleTimestamps.parseArrow(line)
            val isIndexBeforeTiming =
                INDEX.matches(line) &&
                    lines.getOrNull(i + 1)?.let {
                        SubtitleTimestamps.parseArrow(it)
                    } != null
            when {
                next != null -> {
                    timing?.let { cues += cue(timing = it, body = body) }
                    timing = next
                    body.clear()
                }

                isIndexBeforeTiming -> {
                    // The next cue's number: not text.
                }

                timing != null -> {
                    body += line
                }
            }
        }
        timing?.let { cues += cue(timing = it, body = body) }
        return cues
    }

    private fun cue(timing: Pair<Long, Long>, body: List<String>): SubtitleCue {
        val text =
            body
                .map { it.replace(TAGS, "").replace(OVERRIDES, "").trim() }
                .filter { it.isNotEmpty() }
                .joinToString("\n")
        return SubtitleCue(startMs = timing.first, endMs = timing.second, text = text)
    }
}
