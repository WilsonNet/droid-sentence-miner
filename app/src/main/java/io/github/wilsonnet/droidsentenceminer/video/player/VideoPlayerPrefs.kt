package io.github.wilsonnet.droidsentenceminer.video.player

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Player settings, kept in their own SharedPreferences file (read synchronously when the player opens).
 *
 * @property isAutoPause pause at the end of every subtitle line (asbplayer/mpvacious "auto pause").
 * @property isPauseOnLookup pause while a lookup popup is open.
 * @property clipPadBeforeMs sentence audio starts this long before the line.
 * @property clipPadAfterMs sentence audio ends this long after the line.
 * @property subtitleSizeSp study subtitle font size.
 * @property seekStepMs double-tap / arrow seek step.
 * @property syncStepMs manual subtitle offset step.
 * @property areSubtitlesShown whether the study subtitle (and mpv's own) is drawn; hidden for listening, still minable from the line list.
 */
@Immutable
data class VideoPlayerSettings(
    val isAutoPause: Boolean = false,
    val isPauseOnLookup: Boolean = true,
    val clipPadBeforeMs: Long = DEFAULT_PAD_BEFORE_MS,
    val clipPadAfterMs: Long = DEFAULT_PAD_AFTER_MS,
    val subtitleSizeSp: Int = DEFAULT_SUBTITLE_SP,
    val seekStepMs: Long = DEFAULT_SEEK_STEP_MS,
    val syncStepMs: Long = DEFAULT_SYNC_STEP_MS,
    val areSubtitlesShown: Boolean = true,
) {
    /** Defaults. */
    companion object {
        /** mpvacious pads clips by ~0.1–0.3 s; a little more after the line keeps the trailing syllable. */
        const val DEFAULT_PAD_BEFORE_MS = 150L

        /** See [DEFAULT_PAD_BEFORE_MS]. */
        const val DEFAULT_PAD_AFTER_MS = 350L

        /** Readable on a phone held sideways, not covering half the frame on a tablet. */
        const val DEFAULT_SUBTITLE_SP = 26

        /** Seek step. */
        const val DEFAULT_SEEK_STEP_MS = 5_000L

        /** Manual sync step. */
        const val DEFAULT_SYNC_STEP_MS = 100L
    }
}

/** Reads and writes [VideoPlayerSettings]. */
class VideoPlayerPrefs(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
    private val mutable = MutableStateFlow(read())

    /** Current settings. */
    val settings: StateFlow<VideoPlayerSettings> = mutable.asStateFlow()

    /** Applies [change] and persists it. */
    fun update(change: (VideoPlayerSettings) -> VideoPlayerSettings) {
        val next = change(mutable.value)
        mutable.value = next
        prefs.edit {
            putBoolean(KEY_AUTO_PAUSE, next.isAutoPause)
            putBoolean(KEY_PAUSE_ON_LOOKUP, next.isPauseOnLookup)
            putLong(KEY_PAD_BEFORE, next.clipPadBeforeMs)
            putLong(KEY_PAD_AFTER, next.clipPadAfterMs)
            putInt(KEY_SUB_SIZE, next.subtitleSizeSp)
            putLong(KEY_SEEK_STEP, next.seekStepMs)
            putLong(KEY_SYNC_STEP, next.syncStepMs)
            putBoolean(KEY_SUBTITLES_SHOWN, next.areSubtitlesShown)
        }
    }

    private fun read(): VideoPlayerSettings {
        val defaults = VideoPlayerSettings()
        return VideoPlayerSettings(
            isAutoPause = prefs.getBoolean(KEY_AUTO_PAUSE, defaults.isAutoPause),
            isPauseOnLookup = prefs.getBoolean(KEY_PAUSE_ON_LOOKUP, defaults.isPauseOnLookup),
            clipPadBeforeMs = prefs.getLong(KEY_PAD_BEFORE, defaults.clipPadBeforeMs),
            clipPadAfterMs = prefs.getLong(KEY_PAD_AFTER, defaults.clipPadAfterMs),
            subtitleSizeSp = prefs.getInt(KEY_SUB_SIZE, defaults.subtitleSizeSp),
            seekStepMs = prefs.getLong(KEY_SEEK_STEP, defaults.seekStepMs),
            syncStepMs = prefs.getLong(KEY_SYNC_STEP, defaults.syncStepMs),
            areSubtitlesShown = prefs.getBoolean(KEY_SUBTITLES_SHOWN, defaults.areSubtitlesShown),
        )
    }

    private companion object {
        const val FILE = "video_player"
        const val KEY_AUTO_PAUSE = "auto_pause"
        const val KEY_PAUSE_ON_LOOKUP = "pause_on_lookup"
        const val KEY_PAD_BEFORE = "clip_pad_before_ms"
        const val KEY_PAD_AFTER = "clip_pad_after_ms"
        const val KEY_SUB_SIZE = "subtitle_size_sp"
        const val KEY_SEEK_STEP = "seek_step_ms"
        const val KEY_SYNC_STEP = "sync_step_ms"
        const val KEY_SUBTITLES_SHOWN = "subtitles_shown"
    }
}
