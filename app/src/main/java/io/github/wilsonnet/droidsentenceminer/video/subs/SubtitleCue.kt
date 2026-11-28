package io.github.wilsonnet.droidsentenceminer.video.subs

// TEMPORARY STUB (lead): replaced by the sync agent's implementation on merge.

/** One subtitle line. */
data class SubtitleCue(val startMs: Long, val endMs: Long, val text: String)

/** A parsed file. */
data class SubtitleTrack(val cues: List<SubtitleCue>, val format: String)
