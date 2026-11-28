package io.github.wilsonnet.droidsentenceminer.video.subs

// TEMPORARY STUB (lead): replaced by the sync agent's implementation on merge.

/** Stub. */
object SrtWriter {
    /** Stub. */
    fun write(cues: List<SubtitleCue>): String =
        cues.mapIndexed { i, c -> "${i + 1}\n${t(c.startMs)} --> ${t(c.endMs)}\n${c.text}\n" }.joinToString("\n")

    private fun t(ms: Long): String = "%02d:%02d:%02d,%03d".format(ms / 3600000, ms / 60000 % 60, ms / 1000 % 60, ms % 1000)
}
