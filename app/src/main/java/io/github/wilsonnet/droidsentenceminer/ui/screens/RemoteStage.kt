package io.github.wilsonnet.droidsentenceminer.ui.screens

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.wilsonnet.droidsentenceminer.remote.asbplayer.AsbLine
import io.github.wilsonnet.droidsentenceminer.remote.asbplayer.AsbRemoteState
import io.github.wilsonnet.droidsentenceminer.remote.asbplayer.AsbplayerRemote
import io.github.wilsonnet.droidsentenceminer.ui.components.DockSize
import io.github.wilsonnet.droidsentenceminer.ui.components.LineDock
import io.github.wilsonnet.droidsentenceminer.ui.components.LineDockActions
import io.github.wilsonnet.droidsentenceminer.ui.components.PlayPauseButton
import io.github.wilsonnet.droidsentenceminer.ui.components.PlayerColors
import io.github.wilsonnet.droidsentenceminer.ui.components.PlayerSeekBar
import io.github.wilsonnet.droidsentenceminer.ui.components.TappableLine
import kotlinx.coroutines.delay

private const val LINE_MAX_SP = 30
private const val LINE_MIN_SP = 20
private const val LINE_WIDTH_DIVISOR = 17f
private const val LINE_HEIGHT_FACTOR = 1.45f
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

/**
 * Where the video player has its picture: the line being said, large. An open lookup keeps its line
 * here. It is above the list so the definition has the screen under it.
 */
@Composable
internal fun RemoteLine(state: AsbRemoteState, lookup: RemoteLookup, modifier: Modifier = Modifier) {
    val line = lookup.pick?.line ?: state.lines.getOrNull(state.activeLine)
    val dismiss = Modifier.pointerInput(lookup) { detectTapGestures { lookup.close() } }
    BoxWithConstraints(contentAlignment = Alignment.Center, modifier = modifier.then(dismiss)) {
        val sizeSp = (maxWidth.value / LINE_WIDTH_DIVISOR).toInt().coerceIn(minimumValue = LINE_MIN_SP, maximumValue = LINE_MAX_SP)
        val scroll = Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 8.dp)
        if (line == null) {
            Text(
                text = if (state.isFollowable) "The first line shows here." else OLD_VERSION,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = scroll,
            )
        } else {
            LargeLine(line = line, sizeSp = sizeSp, lookup = lookup, modifier = scroll)
        }
    }
}

@Composable
private fun LargeLine(line: AsbLine, sizeSp: Int, lookup: RemoteLookup, modifier: Modifier = Modifier) {
    var bounds by remember { mutableStateOf(Rect.Zero) }
    val style =
        MaterialTheme.typography.headlineSmall.copy(
            fontSize = sizeSp.sp,
            lineHeight = (sizeSp * LINE_HEIGHT_FACTOR).sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurface,
        )
    TappableLine(
        text = line.text,
        highlight = lookup.rangeIn(line),
        style = style,
        onPick = { range, word ->
            // The definition opens under the whole line, not over its next row.
            val anchor = Rect(left = word.left, top = bounds.top, right = word.right, bottom = bounds.bottom)
            lookup.open(RemotePick(line = line, range = range, anchor = anchor))
        },
        onMiss = lookup::close,
        modifier = modifier.onGloballyPositioned { bounds = it.boundsInWindow() },
    )
}

@Composable
private fun StageDock(state: AsbRemoteState, remote: AsbplayerRemote, onStep: (Int) -> Unit) {
    val active = state.activeLine
    val colors = MaterialTheme.colorScheme
    val toggle = { remote.setSubtitlesVisible(!state.areSubtitlesVisible) }
    LineDock(
        actions =
        LineDockActions(
            onReplay = { onStep(active) }.takeIf { active >= 0 },
            onPrevious = { onStep(active - 1) }.takeIf { active > 0 },
            onNext = { onStep(active + 1) }.takeIf { active < state.lines.lastIndex },
            onSubtitles = toggle.takeIf { state.areSubtitlesSwitchable },
        ),
        areSubtitlesShown = state.areSubtitlesVisible,
        colors = PlayerColors(container = colors.surfaceContainerHighest, content = colors.onSurface),
        size = DockSize(button = BUTTON_DP, icon = ICON_DP),
    ) {
        if (state.isPausable) {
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
