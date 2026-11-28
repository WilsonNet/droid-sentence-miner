package io.github.wilsonnet.droidsentenceminer.video.subs

import java.util.Locale

/** Writes cues as SubRip text. */
object SrtWriter {
    private const val MS_PER_SECOND = 1000L
    private const val MS_PER_MINUTE = 60_000L
    private const val MS_PER_HOUR = 3_600_000L

    /** [cues] as an SRT document (numbered from 1, `\n` line endings, negative times clamped to 0). */
    fun write(cues: List<SubtitleCue>): String {
        val out = StringBuilder()
        for ((i, cue) in cues.withIndex()) {
            out
                .append(i + 1)
                .append('\n')
                .append(time(cue.startMs))
                .append(" --> ")
                .append(time(cue.endMs))
                .append('\n')
            // A blank line would end the cue early; keep the text's lines, never empty ones.
            cue.text
                .split('\n')
                .filter { it.isNotBlank() }
                .forEach { out.append(it).append('\n') }
            out.append('\n')
        }
        return out.toString()
    }

    /** `HH:MM:SS,mmm` for [ms] (clamped to 0). */
    fun time(ms: Long): String {
        val t = ms.coerceAtLeast(0L)
        val hours = t / MS_PER_HOUR
        val minutes = t % MS_PER_HOUR / MS_PER_MINUTE
        val seconds = t % MS_PER_MINUTE / MS_PER_SECOND
        val millis = t % MS_PER_SECOND
        return String.format(Locale.ROOT, "%02d:%02d:%02d,%03d", hours, minutes, seconds, millis)
    }
}
