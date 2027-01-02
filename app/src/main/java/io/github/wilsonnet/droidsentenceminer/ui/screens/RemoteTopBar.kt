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
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.wilsonnet.droidsentenceminer.AppContainer
import io.github.wilsonnet.droidsentenceminer.remote.asbplayer.AsbName
import io.github.wilsonnet.droidsentenceminer.remote.asbplayer.AsbRemoteState
import io.github.wilsonnet.droidsentenceminer.remote.asbplayer.AsbplayerRemote

/** Back, the video and its subtitle track, like the video player's bar. */
@Composable
internal fun RemoteTopBar(
    state: AsbRemoteState,
    container: AppContainer,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val name = state.current?.let { AsbName.from(media = it, number = state.track) }
    Row(verticalAlignment = Alignment.CenterVertically, modifier = modifier.fillMaxWidth().padding(4.dp)) {
        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
        BarTitle(
            title =
            name?.title.orEmpty().ifBlank {
                "asbplayer"
            },
            detail = name?.detail.orEmpty(),
            modifier = Modifier.weight(1f),
        )
        RemoteMenu(state = state, container = container)
    }
}

// The open videos and the loaded tracks when there is a choice, and the pause-on-lookup switch.
@Composable
private fun RemoteMenu(state: AsbRemoteState, container: AppContainer) {
    val remote = container.asbplayer
    val isPauseOn by container.remotePrefs.pauseOnLookup.collectAsState()
    var isOpen by remember { mutableStateOf(false) }
    val tracks = state.current?.tracks.orEmpty()
    val hasChoice = state.media.size > 1 || tracks.size > 1
    if (!state.hasShortcuts && !hasChoice) return
    Box {
        IconButton(onClick = { isOpen = true }) {
            Icon(Icons.Default.MoreVert, contentDescription = "Remote options")
        }
        DropdownMenu(
            expanded = isOpen,
            onDismissRequest = { isOpen = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
        ) {
            SourceChoices(state = state, remote = remote) { isOpen = false }
            if (state.hasShortcuts) {
                if (hasChoice) HorizontalDivider()
                DropdownMenuItem(
                    text = { Text("Pause while looking up") },
                    leadingIcon = { Checkbox(checked = isPauseOn, onCheckedChange = null) },
                    onClick = { container.remotePrefs.setPauseOnLookup(!isPauseOn) },
                )
            }
        }
    }
}

@Composable
private fun SourceChoices(state: AsbRemoteState, remote: AsbplayerRemote, onDone: () -> Unit) {
    val media = state.media
    val tracks = state.current?.tracks.orEmpty()
    Column {
        if (media.size > 1) {
            media.forEach { video ->
                val title = AsbName.from(media = video, number = null).title
                Choice(name = title.ifBlank { "Untitled video" }, isSelected = video.id == state.current?.id) {
                    remote.select(video)
                    onDone()
                }
            }
        }
        if (media.size > 1 && tracks.size > 1) HorizontalDivider()
        if (tracks.size > 1) {
            tracks.forEach { track ->
                val name = track.name.ifBlank { "Track ${track.number + 1}" }
                Choice(name = name, isSelected = track.number == state.track) {
                    remote.showTrack(track.number)
                    onDone()
                }
            }
        }
    }
}

/** One of several options in a menu. */
@Composable
internal fun Choice(name: String, isSelected: Boolean, onPick: () -> Unit) {
    DropdownMenuItem(
        text = { Text(text = name, maxLines = 2, overflow = TextOverflow.Ellipsis) },
        leadingIcon = { RadioButton(selected = isSelected, onClick = null) },
        onClick = onPick,
    )
}

/** A bar's title, with a smaller [detail] under it. */
@Composable
internal fun BarTitle(title: String, detail: String, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(text = title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (detail.isNotBlank()) {
            Text(
                text = detail,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
