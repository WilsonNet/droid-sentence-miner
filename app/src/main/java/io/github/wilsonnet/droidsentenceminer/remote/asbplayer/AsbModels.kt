package io.github.wilsonnet.droidsentenceminer.remote.asbplayer

import androidx.compose.runtime.Immutable

/**
 * A subtitle track loaded in asbplayer.
 *
 * @property number its track number.
 * @property name its file name.
 */
@Immutable
data class AsbTrack(val number: Int, val name: String)

/**
 * A video asbplayer controls in the browser.
 *
 * @property id asbplayer's id for it; changes with the episode.
 * @property title the tab's title.
 * @property tracks loaded subtitle tracks, empty until some are loaded on the computer.
 * @property isActive its tab is the one shown in its window.
 */
@Immutable
data class AsbMedia(val id: String, val title: String, val tracks: List<AsbTrack>, val isActive: Boolean)

/**
 * One subtitle line.
 *
 * @property startMs when it appears.
 * @property endMs when it goes.
 * @property text what it says.
 * @property track its track number.
 */
@Immutable
data class AsbLine(val startMs: Long, val endMs: Long, val text: String, val track: Int)

/**
 * The video's state when asked.
 *
 * @property positionMs playback position.
 * @property isPaused whether it is paused.
 * @property rate playback speed.
 * @property revision changes when the subtitles or their timing do.
 * @property areSubtitlesVisible asbplayer draws its subtitles; null when its version doesn't say.
 */
@Immutable
data class AsbPlayback(
    val positionMs: Long,
    val isPaused: Boolean,
    val rate: Double,
    val revision: String,
    val areSubtitlesVisible: Boolean?,
)

/**
 * What asbplayer recorded for a line.
 *
 * @property audio the line's audio file, null when it couldn't be recorded.
 * @property audioExtension its format (`mp3`, `webm`).
 * @property image the picture file, null when it couldn't be taken.
 * @property isDrmProtected the browser refused to record a protected stream.
 */
@Suppress("UseDataClass") // Holds byte arrays: value equality would compare references.
class AsbCapture(val audio: ByteArray?, val audioExtension: String, val image: ByteArray?, val isDrmProtected: Boolean)

/** Finding lines by time. */
object AsbLines {
    /** Index of the last line that started by [positionMs], -1 before the first. */
    fun lastStarted(lines: List<AsbLine>, positionMs: Long): Int {
        val found = lines.binarySearchBy(key = positionMs + 1) { it.startMs }
        val insertion = if (found >= 0) found else -found - 1
        return insertion - 1
    }

    /** The video the remote should follow: [preferredId] if still there, else the one on screen, subtitles first. */
    fun choose(media: List<AsbMedia>, preferredId: String?): AsbMedia? {
        val best = media.maxWithOrNull(compareBy({ it.tracks.isNotEmpty() }, { it.isActive }))
        return media.firstOrNull { it.id == preferredId } ?: best
    }
}
