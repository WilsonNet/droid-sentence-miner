package io.github.wilsonnet.droidsentenceminer.video.subs

/**
 * One subtitle line.
 *
 * @property startMs when the line appears, in media milliseconds.
 * @property endMs when the line disappears, in media milliseconds.
 * @property text display text: tags stripped, ASS `\N` → `'\n'`.
 * @property style the ASS style name ("" for SRT/WebVTT).
 * @property isSign true for lines that are not dialogue by their markup: ASS signs (`\pos`, `\move`),
 *   karaoke (`\k`) and lines whose style names an OP/ED, song, sign or title. Sync ignores them.
 */
data class SubtitleCue(
    val startMs: Long,
    val endMs: Long,
    val text: String,
    val style: String = "",
    val isSign: Boolean = false,
) {
    /** How long the line is shown, never negative. */
    val durationMs: Long get() = (endMs - startMs).coerceAtLeast(0L)
}

/**
 * A parsed subtitle file.
 *
 * @property cues the lines, sorted by start time (stable for equal starts).
 * @property format "srt", "ass" (also for .ssa) or "vtt".
 */
data class SubtitleTrack(val cues: List<SubtitleCue>, val format: String)
