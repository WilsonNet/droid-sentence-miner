package io.github.wilsonnet.droidsentenceminer.video.subs

/**
 * ASS/SSA reader. Field order comes from the `[Events]` section's `Format:` line (SSA and ASS
 * differ, and some tools reorder); `Comment:` lines are dropped, override blocks `{…}` stripped,
 * drawing-mode (`{\p1}`) text removed, `\N` → line break, `\n` and `\h` → space.
 */
internal object AssParser {
    // ASS (v4+) default, used when a file has no Format line before its first Dialogue.
    private val DEFAULT_FORMAT =
        listOf("layer", "start", "end", "style", "name", "marginl", "marginr", "marginv", "effect", "text")
    private val DIALOGUE = Regex("""^\s*Dialogue\s*:\s*(.*)$""", RegexOption.IGNORE_CASE)
    private val FORMAT = Regex("""^\s*Format\s*:\s*(.*)$""", RegexOption.IGNORE_CASE)
    private val SECTION = Regex("""^\s*\[(.+)]\s*$""")
    private val OVERRIDE_BLOCK = Regex("""\{([^}]*)\}""")
    private val DRAWING = Regex("""\\p(\d+)""")
    private val KARAOKE = Regex("""\\[kK][fo]?\d""")
    private val POSITIONED = Regex("""\\(?:pos|move)\s*\(""")

    private const val SIGN_WORDS = "signs?|op|ed|opening|ending|songs?|karaoke|kara|lyrics?|romaji|titles?|insert|kfx|eyecatch|notes?"

    // Styles of lines that aren't dialogue: signs, songs, karaoke, titles, OP/ED.
    private val SIGN_STYLE =
        Regex("""(?i)(?:^|[^a-z])(?:$SIGN_WORDS)(?:$|[^a-z])""")

    /** Cues of an ASS/SSA document with `\n` line endings. */
    fun parse(text: String): List<SubtitleCue> {
        var section = ""
        var format = DEFAULT_FORMAT
        val cues = ArrayList<SubtitleCue>()
        for (line in text.split('\n')) {
            val header = SECTION.matchEntire(line)
            val formatLine = FORMAT.matchEntire(line)
            val dialogue = DIALOGUE.matchEntire(line)
            when {
                header != null -> section = header.groupValues[1].trim().lowercase()
                formatLine != null && section == "events" -> format = fieldNames(formatLine.groupValues[1])
                dialogue != null -> cue(fields = dialogue.groupValues[1], format = format)?.let { cues += it }
            }
        }
        return cues
    }

    private fun fieldNames(line: String): List<String> = line.split(',').map { it.trim().lowercase() }

    private fun cue(fields: String, format: List<String>): SubtitleCue? {
        // Text is the last field and may itself contain commas.
        val values = fields.split(',', limit = format.size).map { it.trim() }
        val byName = format.zip(values).toMap()
        val start = byName["start"]?.let { SubtitleTimestamps.parse(it) }
        val end = byName["end"]?.let { SubtitleTimestamps.parse(it) }
        val raw = byName["text"].orEmpty()
        val style = byName["style"].orEmpty()
        val isSign = SIGN_STYLE.containsMatchIn(style) || KARAOKE.containsMatchIn(raw) || POSITIONED.containsMatchIn(raw)
        val text = displayText(raw)
        return if (start == null || end == null) {
            null
        } else {
            SubtitleCue(startMs = start, endMs = end, text = text, style = style, isSign = isSign)
        }
    }

    /** [raw] ASS event text as plain text: overrides and drawings removed, ASS escapes resolved. */
    fun displayText(raw: String): String {
        val out = StringBuilder()
        var isDrawing = false
        var last = 0
        for (block in OVERRIDE_BLOCK.findAll(raw)) {
            if (!isDrawing) out.append(raw, last, block.range.first)
            DRAWING.findAll(block.groupValues[1]).lastOrNull()?.let { isDrawing = it.groupValues[1] != "0" }
            last = block.range.last + 1
        }
        if (!isDrawing) out.append(raw, last, raw.length)
        val text =
            out
                .toString()
                .replace(oldValue = "\\N", newValue = "\n")
                .replace(oldValue = "\\n", newValue = " ")
                .replace(oldValue = "\\h", newValue = " ")
        return text
            .split('\n')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .joinToString("\n")
    }
}
