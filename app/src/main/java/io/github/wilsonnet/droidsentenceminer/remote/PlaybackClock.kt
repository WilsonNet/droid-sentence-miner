package io.github.wilsonnet.droidsentenceminer.remote

import android.os.SystemClock

/**
 * Where a video on the computer is, between two readings: [positionMs] at [atMs] (elapsed realtime),
 * going on at [rate] (0 while paused).
 */
class PlaybackClock(private val positionMs: Long, private val atMs: Long, val rate: Double) {
    /** The position now. */
    fun now(): Long = positionMs + ((SystemClock.elapsedRealtime() - atMs) * rate).toLong()

    /** Ready-made clocks. */
    companion object {
        /** Before every line, and standing still. */
        val UNKNOWN = PlaybackClock(positionMs = -1, atMs = 0, rate = 0.0)

        /** A clock that reads [positionMs] now. */
        fun startingAt(positionMs: Long, rate: Double): PlaybackClock =
            PlaybackClock(positionMs = positionMs, atMs = SystemClock.elapsedRealtime(), rate = rate)
    }
}
