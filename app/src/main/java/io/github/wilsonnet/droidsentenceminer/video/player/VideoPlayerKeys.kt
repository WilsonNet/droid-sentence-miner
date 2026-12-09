package io.github.wilsonnet.droidsentenceminer.video.player

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type

/**
 * Keyboard shortcuts (tablet keyboards, Bluetooth remotes), mpv/asbplayer style: Space / K play-pause,
 * ← → seek, A / D (or Shift+← →) previous / next line, R / S replay line, P auto-pause,
 * Z / X subtitle offset −/+ one step, V show / hide subtitles (mpv's key), media keys.
 */
object VideoPlayerKeys {
    /** Handles [event]; true when it was a player shortcut. */
    fun handle(event: KeyEvent, session: VideoSession): Boolean {
        if (event.type != KeyEventType.KeyDown) return false
        return playbackKey(event, session) || lineKey(event, session)
    }

    // Play/pause, auto-pause and subtitle offset keys; true when handled.
    private fun playbackKey(event: KeyEvent, session: VideoSession): Boolean {
        val step = session.prefs.settings.value.syncStepMs
        var isHandled = true
        when (event.key) {
            Key.Spacebar, Key.K, Key.MediaPlayPause -> session.player.togglePause()
            Key.MediaPlay -> session.player.setPaused(isPaused = false)
            Key.MediaPause -> session.player.setPaused(isPaused = true)
            Key.P -> session.prefs.update { it.copy(isAutoPause = !it.isAutoPause) }
            Key.V -> session.toggleSubtitles()
            Key.Z -> session.shiftAll(-step)
            Key.X -> session.shiftAll(step)
            else -> isHandled = false
        }
        return isHandled
    }

    // Seek and previous / next / replay line keys; true when handled.
    private fun lineKey(event: KeyEvent, session: VideoSession): Boolean {
        var isHandled = true
        when (event.key) {
            Key.DirectionLeft -> if (event.isShiftPressed) session.previousLine() else session.seekBackStep()
            Key.DirectionRight -> if (event.isShiftPressed) session.nextLine() else session.seekForwardStep()
            Key.A, Key.MediaPrevious -> session.previousLine()
            Key.D, Key.MediaNext -> session.nextLine()
            Key.R, Key.S -> session.replayLine()
            else -> isHandled = false
        }
        return isHandled
    }
}
