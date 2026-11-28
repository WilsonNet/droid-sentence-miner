package io.github.wilsonnet.droidsentenceminer.video.player

import androidx.compose.runtime.Immutable
import io.github.wilsonnet.droidsentenceminer.video.subs.SubtitleCue

/**
 * The study subtitle track as the player uses it: cues sorted by start, with lookups by time.
 * Times are media times (already synced).
 *
 * @property cues subtitle lines sorted by start.
 */
@Immutable
class SubtitleTimeline(val cues: List<SubtitleCue>) {
    /** Whether there are no lines. */
    val isEmpty: Boolean get() = cues.isEmpty()

    // Value equality (as the data class had), so StateFlow skips identical timelines.
    override fun equals(other: Any?): Boolean = other is SubtitleTimeline && other.cues == cues

    override fun hashCode(): Int = cues.hashCode()

    override fun toString(): String = "SubtitleTimeline(cues=$cues)"

    /** Index of the line shown at [timeMs] (the latest one starting before it that hasn't ended), or -1. */
    fun activeIndex(timeMs: Long): Int {
        val last = lastStartingAtOrBefore(timeMs)
        var index = last
        // Overlapping lines: the latest started one still on screen wins.
        while (index >= 0 && cues[index].endMs <= timeMs && last - index < MAX_OVERLAP_SCAN) index--
        return if (index >= 0 && cues[index].endMs > timeMs) index else -1
    }

    /** Index of the last line starting at or before [timeMs], or -1 before the first line. */
    fun lastStartingAtOrBefore(timeMs: Long): Int {
        var low = 0
        var high = cues.lastIndex
        var found = -1
        while (low <= high) {
            val mid = low + high ushr 1
            if (cues[mid].startMs <= timeMs) {
                found = mid
                low = mid + 1
            } else {
                high = mid - 1
            }
        }
        return found
    }

    /**
     * The line to jump to for "previous line": the current line's start if we are more than
     * [restartWindowMs] into it, else the line before.
     */
    fun previousIndex(timeMs: Long, restartWindowMs: Long = RESTART_WINDOW_MS): Int {
        val current = lastStartingAtOrBefore(timeMs)
        val isIntoLine = current >= 0 && timeMs - cues[current].startMs > restartWindowMs
        val target = if (isIntoLine) current else current - 1
        return target.coerceAtLeast(if (cues.isEmpty()) -1 else 0)
    }

    /** The first line starting after [timeMs] (+ a small tolerance), or -1 at the end. */
    fun nextIndex(timeMs: Long): Int {
        val next = lastStartingAtOrBefore(timeMs + NEXT_TOLERANCE_MS) + 1
        return if (next in cues.indices) next else -1
    }

    private companion object {
        const val MAX_OVERLAP_SCAN = 8
        const val RESTART_WINDOW_MS = 1_000L
        const val NEXT_TOLERANCE_MS = 50L
    }
}
