package io.github.wilsonnet.droidsentenceminer.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.wilsonnet.droidsentenceminer.remote.asbplayer.AsbRemoteState
import io.github.wilsonnet.droidsentenceminer.remote.asbplayer.AsbplayerRemote
import io.github.wilsonnet.droidsentenceminer.ui.components.DockSize
import io.github.wilsonnet.droidsentenceminer.ui.components.LineDock
import io.github.wilsonnet.droidsentenceminer.ui.components.LineDockActions
import io.github.wilsonnet.droidsentenceminer.ui.components.PlayPauseButton
import io.github.wilsonnet.droidsentenceminer.ui.components.PlayerColors
import io.github.wilsonnet.droidsentenceminer.ui.components.PlayerSeekBar
import io.github.wilsonnet.droidsentenceminer.ui.components.StageLine
import kotlinx.coroutines.delay

private const val BUTTON_DP = 56
private const val ICON_DP = 28
private const val POSITION_TICK_MS = 250L
private const val OLD_VERSION =
    "The list can't follow the video with this asbplayer. Update it to 1.25 or newer, then restart the browser."

/**
 * The controls: seek bar, then the player's dock at the bottom, where the thumb is, with buttons big
 * enough to use while watching the other screen. Those the connected asbplayer has no command for
 * are left out.
 */
@Composable
internal fun RemoteControls(
    state: AsbRemoteState,
    remote: AsbplayerRemote,
    onMove: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val step = { index: Int ->
        onMove()
        remote.playLine(index)
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = modifier.padding(vertical = 8.dp)) {
        if (state.isFollowable) StageSeekBar(state = state, remote = remote, onMove = onMove)
        StageDock(state = state, remote = remote, onStep = step)
    }
}

/** The line being said, large. An open lookup keeps its line here. */
@Composable
internal fun RemoteLine(state: AsbRemoteState, lookup: RemoteLookup, modifier: Modifier = Modifier) {
    val line = lookup.pick?.line ?: state.lines.getOrNull(state.activeLine)
    StageLine(
        text = line?.text,
        highlight = line?.let(lookup::rangeIn),
        hint = if (state.isFollowable) "The first line shows here." else OLD_VERSION,
        onPick = { range, anchor ->
            if (line != null) lookup.open(RemotePick(line = line, range = range, anchor = anchor))
        },
        onMiss = lookup::close,
        modifier = modifier,
    )
}

@Composable
private fun StageDock(state: AsbRemoteState, remote: AsbplayerRemote, onStep: (Int) -> Unit) {
    val active = state.activeLine
    val colors = MaterialTheme.colorScheme
    LineDock(
        actions =
        LineDockActions(
            onReplay = { onStep(active) }.takeIf { active >= 0 },
            onPrevious = { onStep(active - 1) }.takeIf { active > 0 },
            onNext = { onStep(active + 1) }.takeIf { active < state.lines.lastIndex },
            onSubtitles = remote::toggleSubtitles.takeIf { state.hasShortcuts },
        ),
        // asbplayer doesn't tell.
        areSubtitlesShown = null,
        colors = PlayerColors(container = colors.surfaceContainerHighest, content = colors.onSurface),
        size = DockSize(button = BUTTON_DP, icon = ICON_DP),
    ) {
        if (state.hasShortcuts) {
            PlayPauseButton(isPaused = state.isPaused, isCompact = true, onClick = {
                remote.setPaused(!state.isPaused)
            })
        }
    }
}

// asbplayer doesn't tell the video's length: the bar ends with the last line.
@Composable
private fun StageSeekBar(state: AsbRemoteState, remote: AsbplayerRemote, onMove: () -> Unit) {
    val position by rememberPosition(remote)
    PlayerSeekBar(
        positionMs = position,
        durationMs = state.lines.lastOrNull()?.endMs ?: 0,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        onSeek = { target, isFinal ->
            if (isFinal) {
                onMove()
                remote.seek(target)
            }
        },
    )
}

@Composable
private fun rememberPosition(remote: AsbplayerRemote): State<Long> {
    val position =
        produceState(initialValue = remote.positionMs.coerceAtLeast(0), remote) {
            while (true) {
                value = remote.positionMs.coerceAtLeast(0)
                delay(POSITION_TICK_MS)
            }
        }
    return position
}
