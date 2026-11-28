package io.github.wilsonnet.droidsentenceminer.video.subs

// TEMPORARY STUB (lead): replaced by the sync agent's implementation on merge.

/** Stub SRT parser. */
object SubtitleParser {
    private val TIME = Regex("""(\d+):(\d+):(\d+)[,.](\d+)\s*-->\s*(\d+):(\d+):(\d+)[,.](\d+)""")

    /** Parses SRT. */
    fun parse(content: String, fileName: String): SubtitleTrack {
        val cues = mutableListOf<SubtitleCue>()
        content.replace("\r", "").split(Regex("""\n\s*\n""")).forEach { block ->
            val lines = block.trim().lines()
            val i = lines.indexOfFirst { TIME.containsMatchIn(it) }
            if (i >= 0) {
                val g = TIME.find(lines[i])!!.groupValues.drop(1).map { it.toLong() }
                val s = ((g[0] * 60 + g[1]) * 60 + g[2]) * 1000 + g[3]
                val e = ((g[4] * 60 + g[5]) * 60 + g[6]) * 1000 + g[7]
                cues += SubtitleCue(s, e, lines.drop(i + 1).joinToString("\n"))
            }
        }
        return SubtitleTrack(cues.sortedBy { it.startMs }, fileName.substringAfterLast('.'))
    }
}
