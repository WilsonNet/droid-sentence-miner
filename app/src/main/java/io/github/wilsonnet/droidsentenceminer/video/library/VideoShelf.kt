package io.github.wilsonnet.droidsentenceminer.video.library

import androidx.compose.runtime.Immutable
import java.util.Locale

/**
 * What the video browser shows, computed from the library in one pass (pure, unit-tested).
 *
 * @property continueWatching episodes in progress and the next episode of series left off at a
 *   finished one, most recently played first.
 * @property series every series, most recently touched first.
 */
@Immutable
data class VideoShelf(val continueWatching: List<VideoEntity>, val series: List<Series>) {
    /** True when the library has no videos. */
    val isEmpty: Boolean get() = series.isEmpty()

    /**
     * One series.
     *
     * @property title series title.
     * @property episodes episodes in episode-number order (unnumbered ones by title, last).
     */
    @Immutable
    data class Series(val title: String, val episodes: List<VideoEntity>) {
        /** Stable key for lazy lists. */
        val key: String get() = title.lowercase()

        /** The poster: the first episode with a thumbnail. */
        val poster: VideoEntity? get() = episodes.firstOrNull { it.thumbnailPath != null } ?: episodes.firstOrNull()

        /** Episodes marked watched. */
        val watchedCount: Int get() = episodes.count { it.isWatched }

        /** Episodes that have a subtitle. */
        val subtitledCount: Int get() = episodes.count { it.subtitlePath != null }

        /** Most recent play or import of any episode. */
        val lastActivity: Long get() = episodes.maxOfOrNull { maxOf(a = it.lastPlayedAt, b = it.addedAt) } ?: 0

        /** What "Play" starts: the episode in progress, else the first unwatched one, else the first. */
        val upNext: VideoEntity?
            get() {
                val inProgress = episodes.filter { VideoProgress.isInProgress(it) }.maxByOrNull { it.lastPlayedAt }
                return inProgress ?: episodes.firstOrNull { !it.isWatched } ?: episodes.firstOrNull()
            }
    }

    /** Builders. */
    companion object {
        private const val CONTINUE_LIMIT = 12
        private val byEpisode: Comparator<VideoEntity> = compareBy(nullsLast<Int>()) { it.episode }
        private val episodeOrder = byEpisode.thenBy { it.title.lowercase() }

        /** Groups [videos] into series and picks what to continue. */
        fun from(videos: List<VideoEntity>): VideoShelf {
            val series =
                videos
                    .groupBy { it.seriesTitle.trim().lowercase() }
                    .values
                    .asSequence()
                    .map { group -> group.sortedWith(episodeOrder) }
                    .map { sorted -> Series(title = sorted.first().seriesTitle.trim(), episodes = sorted) }
                    .sortedByDescending { it.lastActivity }
                    .toList()
            return VideoShelf(continueWatching = continueWatching(series), series = series)
        }

        private fun continueWatching(series: List<Series>): List<VideoEntity> {
            val picks =
                series.mapNotNull { s ->
                    val last = s.episodes.filter { it.lastPlayedAt > 0 }.maxByOrNull { it.lastPlayedAt }
                    val pick =
                        when {
                            last == null -> null
                            !last.isWatched && VideoProgress.isInProgress(last) -> last
                            last.isWatched -> nextAfter(series = s, episode = last)
                            else -> null
                        }
                    pick?.let { it to (last?.lastPlayedAt ?: 0) }
                }
            val ordered =
                picks
                    .asSequence()
                    .sortedByDescending { it.second }
                    .map { it.first }
                    .take(CONTINUE_LIMIT)
            return ordered.toList()
        }

        private fun nextAfter(series: Series, episode: VideoEntity): VideoEntity? {
            val index = series.episodes.indexOfFirst { it.id == episode.id }
            return series.episodes.drop(index + 1).firstOrNull { !it.isWatched }
        }
    }
}

/** Playback progress rules. */
object VideoProgress {
    private const val MIN_PROGRESS_MS = 30_000L
    private const val WATCHED_FRACTION = 0.92f
    private const val CREDITS_MS = 90_000L

    /** True when [video] was started (past the first 30 s) and not finished. */
    fun isInProgress(video: VideoEntity): Boolean = !video.isWatched && video.positionMs >= MIN_PROGRESS_MS

    /** Played fraction in 0..1, 0 when the duration is unknown. */
    fun fraction(video: VideoEntity): Float {
        val value = if (video.durationMs > 0) video.positionMs.toFloat() / video.durationMs else 0f
        return value.coerceIn(minimumValue = 0f, maximumValue = 1f)
    }

    /**
     * True when stopping at [positionMs] of [durationMs] counts as finished: 92 % in, or inside the
     * last 90 s (the ending credits of a TV episode).
     */
    fun isFinished(positionMs: Long, durationMs: Long): Boolean {
        val isNearEnd = durationMs > 0 && (positionMs >= durationMs * WATCHED_FRACTION || durationMs - positionMs <= CREDITS_MS)
        return isNearEnd && positionMs >= MIN_PROGRESS_MS
    }
}

/** Short time labels for the browser. */
object VideoFormat {
    private const val MS_PER_SECOND = 1000L
    private const val SECONDS_PER_MINUTE = 60L
    private const val MINUTES_PER_HOUR = 60L
    private const val BYTES_PER_KB = 1024.0

    /** "24:07", "1:02:03", "" when unknown. */
    fun duration(ms: Long): String {
        val totalSeconds = ms / MS_PER_SECOND
        val hours = totalSeconds / (SECONDS_PER_MINUTE * MINUTES_PER_HOUR)
        val minutes = totalSeconds / SECONDS_PER_MINUTE % MINUTES_PER_HOUR
        val seconds = totalSeconds % SECONDS_PER_MINUTE
        val label =
            when {
                ms <= 0 -> ""
                hours > 0 -> "%d:%02d:%02d".format(Locale.ROOT, hours, minutes, seconds)
                else -> "%d:%02d".format(Locale.ROOT, minutes, seconds)
            }
        return label
    }

    /** "12 min left", "<1 min left", or "" when the duration is unknown. */
    fun remaining(video: VideoEntity): String {
        val leftMs = video.durationMs - video.positionMs
        val minutes = leftMs / (MS_PER_SECOND * SECONDS_PER_MINUTE)
        val label =
            when {
                video.durationMs <= 0 -> ""
                minutes < 1 -> "<1 min left"
                else -> "$minutes min left"
            }
        return label
    }

    /** "1.4 GB", "350 MB". */
    fun size(bytes: Long): String {
        val mb = bytes / BYTES_PER_KB / BYTES_PER_KB
        return if (mb >= BYTES_PER_KB) "%.1f GB".format(Locale.ROOT, mb / BYTES_PER_KB) else "%.0f MB".format(Locale.ROOT, mb)
    }
}
