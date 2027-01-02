package io.github.wilsonnet.droidsentenceminer.remote.player

import androidx.compose.runtime.Immutable

/**
 * What the remote of the computer's player shows.
 *
 * @property address what to open in the computer's browser; null without a network.
 * @property isPortTaken another app holds the port.
 * @property isConnected the player page is open and connected.
 * @property playlist the videos opened there.
 * @property index the one playing, -1 for none.
 * @property audio its audio tracks.
 * @property audioIndex the one heard.
 * @property durationMs its length.
 * @property isPaused it is paused.
 * @property volume 0 to 1.
 * @property areSubtitlesShown the lines are drawn over the picture.
 */
@Immutable
data class PlayerState(
    val address: String? = null,
    val isPortTaken: Boolean = false,
    val isConnected: Boolean = false,
    val playlist: List<PlayerReport.Item> = emptyList(),
    val index: Int = -1,
    val audio: List<PlayerReport.Audio> = emptyList(),
    val audioIndex: Int = 0,
    val durationMs: Long = 0,
    val isPaused: Boolean = true,
    val volume: Float = 1f,
    val areSubtitlesShown: Boolean = true,
) {
    /** The video playing. */
    val video: PlayerReport.Item? get() = playlist.getOrNull(index)
}
