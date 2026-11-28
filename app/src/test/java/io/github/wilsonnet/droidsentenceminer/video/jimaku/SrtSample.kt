package io.github.wilsonnet.droidsentenceminer.video.jimaku

/** A one-cue SRT file saying [text]. */
internal fun srt(text: String): String = listOf("1", "00:00:01,000 --> 00:00:02,000", text, "").joinToString("\n")
