package io.github.wilsonnet.droidsentenceminer.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.wilsonnet.droidsentenceminer.remote.player.ComputerPlayer
import io.github.wilsonnet.droidsentenceminer.remote.player.PlayerReport
import io.github.wilsonnet.droidsentenceminer.ui.components.LineTranscript
import io.github.wilsonnet.droidsentenceminer.ui.components.TranscriptLines

private const val EPISODE_CONTEXT = 2

/** What is between the current line and the controls. */
internal enum class ComputerPanel(
    /** The tab's name. */
    val label: String,
) {
    /** Every line. */
    LINES("Lines"),

    /** Finding, loading and timing subtitles. */
    SUBTITLES("Subtitles"),

    /** The videos opened on the computer. */
    EPISODES("Episodes"),
}

/** The tabs and the open panel; *Episodes* only with more than one video. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ComputerPanels(
    player: ComputerPlayer,
    lookup: ComputerLookup,
    panel: ComputerPanel,
    onPanel: (ComputerPanel) -> Unit,
    followKey: Int,
    modifier: Modifier = Modifier,
) {
    val state by player.state.collectAsState()
    val sync = rememberAutoSync(state.video?.name.orEmpty())
    val tabs = ComputerPanel.entries.filter { it != ComputerPanel.EPISODES || state.playlist.size > 1 }
    val shown = panel.takeIf { it in tabs } ?: ComputerPanel.LINES
    Column(modifier) {
        SecondaryTabRow(selectedTabIndex = tabs.indexOf(shown)) {
            tabs.forEach { tab ->
                Tab(selected = tab == shown, onClick = {
                    lookup.close()
                    onPanel(tab)
                }, text = { Text(tab.label) })
            }
        }
        when (shown) {
            ComputerPanel.LINES -> {
                Lines(
                    player = player,
                    lookup = lookup,
                    followKey = followKey,
                    onFindSubtitles = { onPanel(ComputerPanel.SUBTITLES) },
                    modifier = Modifier.weight(1f),
                )
            }

            ComputerPanel.SUBTITLES -> {
                VideoSyncPanel(player.subtitles, sync, Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()))
            }

            ComputerPanel.EPISODES -> {
                Episodes(player = player, modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun Lines(
    player: ComputerPlayer,
    lookup: ComputerLookup,
    followKey: Int,
    onFindSubtitles: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val timeline by player.subtitles.timeline.collectAsState()
    val active by player.subtitles.lastStartedCue.collectAsState()
    if (timeline.isEmpty) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = modifier.fillMaxWidth().padding(24.dp)) {
            Text(text = "No subtitles for this video", style = MaterialTheme.typography.titleMedium)
            Text(
                text =
                "Find them on Jimaku, load a file from this device, or drop one on the player on your computer. " +
                    "A file with the video's name in the same folder loads by itself.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FilledTonalButton(onClick = onFindSubtitles) { Text("Get subtitles") }
        }
    } else {
        val cues = timeline.cues
        LineTranscript(
            lines =
            TranscriptLines(
                size = cues.size,
                active = active,
                startMs = { cues[it].startMs },
                text = { cues[it].text },
            ),
            picker = lookup,
            followKey = followKey,
            onPlayLine = player::playLine,
            modifier = modifier,
        )
    }
}

@Composable
private fun Episodes(player: ComputerPlayer, modifier: Modifier = Modifier) {
    val state by player.state.collectAsState()
    val list = rememberLazyListState(initialFirstVisibleItemIndex = (state.index - EPISODE_CONTEXT).coerceAtLeast(0))
    LazyColumn(state = list, modifier = modifier.fillMaxSize()) {
        itemsIndexed(state.playlist, key = { index, item -> "$index-${item.name}" }) { index, item ->
            val isFirstOfFolder = item.folder.isNotEmpty() && item.folder != state.playlist.getOrNull(index - 1)?.folder
            Episode(item = item, isPlaying = index == state.index, hasHeading = isFirstOfFolder) { player.play(index) }
        }
    }
}

@Composable
private fun Episode(item: PlayerReport.Item, isPlaying: Boolean, hasHeading: Boolean, onPlay: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column {
        if (hasHeading) {
            Text(
                text = item.folder,
                style = MaterialTheme.typography.titleSmall,
                color = colors.onSurfaceVariant,
                modifier = Modifier.padding(start = 16.dp, top = 20.dp, bottom = 4.dp),
            )
        }
        ListItem(
            headlineContent = { Text(item.label) },
            colors =
            ListItemDefaults.colors(
                containerColor = if (isPlaying) colors.secondaryContainer else colors.surface,
                headlineColor = if (isPlaying) colors.onSecondaryContainer else colors.onSurface,
            ),
            modifier = Modifier.clickable(onClickLabel = "Play", onClick = onPlay),
        )
    }
}
