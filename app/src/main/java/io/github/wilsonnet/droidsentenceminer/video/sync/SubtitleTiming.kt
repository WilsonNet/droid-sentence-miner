package io.github.wilsonnet.droidsentenceminer.video.sync

import io.github.wilsonnet.droidsentenceminer.video.subs.SubtitleCue
import kotlin.math.roundToLong

/** Manual retiming: shifts, "bring this line to now", framerate scaling, applying sync segments. */
object SubtitleTiming {
    /** Every cue moved by [deltaMs] (negative = earlier). */
    fun shift(cues: List<SubtitleCue>, deltaMs: Long): List<SubtitleCue> =
        shiftFrom(cues = cues, fromIndex = 0, deltaMs = deltaMs)

    /** Cues from [fromIndex] on moved by [deltaMs]; earlier cues unchanged (local re-sync after a CM break). */
    fun shiftFrom(cues: List<SubtitleCue>, fromIndex: Int, deltaMs: Long): List<SubtitleCue> =
        cues.mapIndexed { i, cue ->
            if (i >= fromIndex) cue.copy(startMs = cue.startMs + deltaMs, endMs = cue.endMs + deltaMs) else cue
        }

    /** Every cue moved so that cue [index] starts at [timeMs] ("bring previous/next line to now"). */
    fun alignCueTo(cues: List<SubtitleCue>, index: Int, timeMs: Long): List<SubtitleCue> {
        val cue = cues.getOrNull(index) ?: return cues
        return shift(cues = cues, deltaMs = timeMs - cue.startMs)
    }

    /** Cues from [index] on moved so that cue [index] starts at [timeMs]; earlier cues unchanged. */
    fun alignFrom(cues: List<SubtitleCue>, index: Int, timeMs: Long): List<SubtitleCue> {
        val cue = cues.getOrNull(index) ?: return cues
        return shiftFrom(cues = cues, fromIndex = index, deltaMs = timeMs - cue.startMs)
    }

    /** Every time multiplied by [ratio] (framerate change: 25/23.976 for a PAL-speedup subtitle on a film-rate video). */
    fun scale(cues: List<SubtitleCue>, ratio: Double): List<SubtitleCue> =
        cues.map { it.copy(startMs = (it.startMs * ratio).roundToLong(), endMs = (it.endMs * ratio).roundToLong()) }

    /** Cues scaled by [ratio], then each moved by the offset of the [segments] entry that covers it. */
    fun apply(cues: List<SubtitleCue>, segments: List<OffsetSegment>, ratio: Double = 1.0): List<SubtitleCue> {
        val scaled = if (ratio == 1.0) cues else scale(cues = cues, ratio = ratio)
        return scaled.mapIndexed { i, cue ->
            val offset = segments.firstOrNull { i in it.fromCueIndex..it.toCueIndex }?.offsetMs ?: 0L
            cue.copy(startMs = cue.startMs + offset, endMs = cue.endMs + offset)
        }
    }

    /** The cue showing at [timeMs], else the last one that started before it; -1 before the first. */
    fun cueAt(cues: List<SubtitleCue>, timeMs: Long): Int = cues.indexOfLast { it.startMs <= timeMs }
}
