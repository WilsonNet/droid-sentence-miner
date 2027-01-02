package io.github.wilsonnet.droidsentenceminer.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.wilsonnet.droidsentenceminer.AppContainer
import io.github.wilsonnet.droidsentenceminer.remote.player.ComputerPlayer
import io.github.wilsonnet.droidsentenceminer.remote.player.PlayerReport
import io.github.wilsonnet.droidsentenceminer.remote.player.PlayerState
import io.github.wilsonnet.droidsentenceminer.ui.components.DockSize
import io.github.wilsonnet.droidsentenceminer.ui.components.LineDock
import io.github.wilsonnet.droidsentenceminer.ui.components.LineDockActions
import io.github.wilsonnet.droidsentenceminer.ui.components.PlayPauseButton
import io.github.wilsonnet.droidsentenceminer.ui.components.PlayerColors
import io.github.wilsonnet.droidsentenceminer.ui.components.PlayerSeekBar
import kotlinx.coroutines.delay
import java.util.Locale

private const val BUTTON_DP = 56
private const val ICON_DP = 28
private const val POSITION_TICK_MS = 250L

/** Back, the video, and its menu. */
@Composable
internal fun ComputerPlayerBar(
    state: PlayerState,
    container: AppContainer,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val video = state.video
    Row(verticalAlignment = Alignment.CenterVertically, modifier = modifier.fillMaxWidth().padding(4.dp)) {
        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
        BarTitle(
            title = video?.label ?: "Videos on your computer",
            detail = if (video != null && !state.isConnected) "The player isn't connected" else video?.folder.orEmpty(),
            modifier = Modifier.weight(1f),
        )
        if (video != null) {
            ComputerVolume(volume = state.volume, onChange = container.computerPlayer::setVolume)
            PlayerMenu(state = state, container = container)
        }
    }
}

// The audio tracks when there is a choice, and the pause-on-lookup switch.
@Composable
private fun PlayerMenu(state: PlayerState, container: AppContainer) {
    val player = container.computerPlayer
    val isPauseOn by container.remotePrefs.pauseOnLookup.collectAsState()
    var isOpen by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { isOpen = true }) { Icon(Icons.Default.MoreVert, contentDescription = "Player options") }
        DropdownMenu(
            expanded = isOpen,
            onDismissRequest = { isOpen = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
        ) {
            if (state.audio.size > 1) {
                state.audio.forEachIndexed { index, track ->
                    Choice(name = audioName(track, index), isSelected = index == state.audioIndex) {
                        player.setAudio(index)
                        isOpen = false
                    }
                }
                HorizontalDivider()
            }
            DropdownMenuItem(
                text = { Text("Pause while looking up") },
                leadingIcon = { Checkbox(checked = isPauseOn, onCheckedChange = null) },
                onClick = { container.remotePrefs.setPauseOnLookup(!isPauseOn) },
            )
        }
    }
}

private fun audioName(track: PlayerReport.Audio, index: Int): String {
    val language = Locale.forLanguageTag(track.language).getDisplayLanguage(Locale.ENGLISH)
    val isKnown = track.language != "und" && language.isNotEmpty()
    return if (isKnown) "$language audio" else track.name.ifBlank { "Audio ${index + 1}" }
}

/** Seek bar, then the dock at the bottom, where the thumb is. */
@Composable
internal fun ComputerPlayerControls(player: ComputerPlayer, onMove: () -> Unit, modifier: Modifier = Modifier) {
    val state by player.state.collectAsState()
    val position by rememberPosition(player)
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = modifier.padding(vertical = 8.dp)) {
        PlayerSeekBar(
            positionMs = position,
            durationMs = state.durationMs,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            onSeek = { target, isFinal ->
                if (isFinal) {
                    onMove()
                    player.seek(target)
                }
            },
        )
        Dock(player = player, state = state, onMove = onMove)
    }
}

@Composable
private fun Dock(player: ComputerPlayer, state: PlayerState, onMove: () -> Unit) {
    val timeline by player.subtitles.timeline.collectAsState()
    val active by player.subtitles.lastStartedCue.collectAsState()
    val colors = MaterialTheme.colorScheme
    val step = { index: Int ->
        onMove()
        player.playLine(index)
    }
    LineDock(
        actions =
        LineDockActions(
            onReplay = { step(active) }.takeIf { active >= 0 },
            onPrevious = { step(active - 1) }.takeIf { active > 0 },
            onNext = { step(active + 1) }.takeIf { active < timeline.cues.lastIndex },
            onSubtitles = player::toggleSubtitles,
        ),
        areSubtitlesShown = state.areSubtitlesShown,
        colors = PlayerColors(container = colors.surfaceContainerHighest, content = colors.onSurface),
        size = DockSize(button = BUTTON_DP, icon = ICON_DP),
    ) {
        PlayPauseButton(isPaused = state.isPaused, isCompact = true, onClick = { player.setPaused(!state.isPaused) })
    }
}

@Composable
private fun rememberPosition(player: ComputerPlayer): State<Long> {
    val position =
        produceState(initialValue = player.positionMs.coerceAtLeast(0), player) {
            while (true) {
                value = player.positionMs.coerceAtLeast(0)
                delay(POSITION_TICK_MS)
            }
        }
    return position
}
