package io.github.wilsonnet.droidsentenceminer.video.subs

/**
 * WebVTT reader: header, `NOTE`/`STYLE`/`REGION` blocks and cue identifiers skipped, cue settings
 * after the end time ignored, `<c.x>`/`<v Name>`/`<i>`/timestamp tags stripped, `<rt>` ruby text
 * dropped, HTML entities decoded.
 */
internal object VttParser {
    private val RUBY_TEXT = Regex("""<rt>.*?</rt>""", RegexOption.IGNORE_CASE)
    private val TAG = Regex("""<[^>]*>""")
    private val ENTITIES =
        mapOf(
            "&amp;" to "&",
            "&lt;" to "<",
            "&gt;" to ">",
            "&nbsp;" to " ",
            "&lrm;" to "",
            "&rlm;" to "",
            "&quot;" to "\"",
            "&apos;" to "'",
        )
    private val SKIPPED_BLOCKS = listOf("NOTE", "STYLE", "REGION")

    /** Cues of a WebVTT document with `\n` line endings. */
    fun parse(text: String): List<SubtitleCue> {
        val cues = ArrayList<SubtitleCue>()
        for (block in text.split(Regex("""\n\s*\n"""))) {
            val lines = block.split('\n').filter { it.isNotBlank() }
            val timingAt = lines.indexOfFirst { SubtitleTimestamps.parseArrow(it) != null }
            val first = lines.firstOrNull().orEmpty().trim()
            val isSkipped = SKIPPED_BLOCKS.any { first == it || first.startsWith("$it ") }
            if (timingAt >= 0 && !isSkipped) {
                val timing = SubtitleTimestamps.parseArrow(lines[timingAt])
                val rest = lines.subList(fromIndex = timingAt + 1, toIndex = lines.size)
                val body = rest.map { cleanLine(it) }.filter { it.isNotEmpty() }
                timing?.let {
                    cues += SubtitleCue(startMs = it.first, endMs = it.second, text = body.joinToString("\n"))
                }
            }
        }
        return cues
    }

    private fun cleanLine(line: String): String {
        var text = line.replace(RUBY_TEXT, "").replace(TAG, "")
        for ((entity, value) in ENTITIES) text = text.replace(oldValue = entity, newValue = value)
        return text.trim()
    }
}
