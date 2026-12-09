package io.github.wilsonnet.droidsentenceminer.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.wilsonnet.droidsentenceminer.video.player.VideoSession

private const val TIME_COLUMN_DP = 56
private const val SCROLL_CONTEXT_LINES = 2

/** The panel beside (landscape) or under (portrait) the video: lines, sync or settings. */
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
fun VideoPanelContent(session: VideoSession, panel: VideoPanel, onPanel: (VideoPanel) -> Unit, modifier: Modifier = Modifier) {
    Surface(color = MaterialTheme.colorScheme.surface, modifier = modifier) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.navigationBars)) {
            PanelTabs(panel, onPanel)
            when (panel) {
                VideoPanel.SYNC -> VideoSyncPanel(session, Modifier.weight(1f).verticalScroll(rememberScrollState()))
                VideoPanel.SETTINGS -> VideoSettingsPanel(session, Modifier.weight(1f).verticalScroll(rememberScrollState()))
                VideoPanel.LINES, VideoPanel.NONE -> SubtitleLinesPanel(session, Modifier.weight(1f))
            }
        }
    }
}

// Lines / Sync / Settings tabs and a close button.
@OptIn(ExperimentalMaterial3Api::class)
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
private fun PanelTabs(panel: VideoPanel, onPanel: (VideoPanel) -> Unit) {
    val tabs = listOf(VideoPanel.LINES to "Lines", VideoPanel.SYNC to "Sync", VideoPanel.SETTINGS to "Settings")
    val selected = tabs.indexOfFirst { it.first == panel }.coerceAtLeast(0)
    Row(verticalAlignment = Alignment.CenterVertically) {
        SecondaryTabRow(selectedTabIndex = selected, modifier = Modifier.weight(1f)) {
            tabs.forEach { (target, label) ->
                Tab(selected = panel == target, onClick = { onPanel(target) }, text = { Text(label) })
            }
        }
        IconButton(onClick = {
            onPanel(VideoPanel.NONE)
        }) { Icon(Icons.Default.Close, contentDescription = "Close panel") }
    }
}

// Every line with its start time; the current one is highlighted and kept in view; tap seeks.
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
private fun SubtitleLinesPanel(session: VideoSession, modifier: Modifier = Modifier) {
    val timeline by session.timeline.collectAsState()
    val active by session.lastStartedCue.collectAsState()
    // Opens on the current line: starting at the top scrolled the whole list into place as the panel slid in.
    val listState =
        rememberLazyListState(initialFirstVisibleItemIndex = (active - SCROLL_CONTEXT_LINES).coerceAtLeast(0))
    LaunchedEffect(active) {
        if (active >= 0 && !listState.isScrollInProgress) {
            listState.animateScrollToItem((active - SCROLL_CONTEXT_LINES).coerceAtLeast(0))
        }
    }
    if (timeline.isEmpty) {
        Text(
            text = "No subtitle file loaded. Attach one from the library, find one on Jimaku, or open Sync to load a file.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = modifier.padding(24.dp),
        )
        return
    }
    LazyColumn(state = listState, modifier = modifier) {
        itemsIndexed(timeline.cues, key = { index, cue -> "$index-${cue.startMs}" }) { index, cue ->
            val isCurrent = index == active
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier =
                Modifier
                    .fillMaxWidth()
                    .background(if (isCurrent) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface)
                    .clickable { session.seekToCue(index) }
                    .padding(horizontal = 16.dp, vertical = 10.dp),
            ) {
                Text(
                    text = formatTime(cue.startMs),
                    style = MaterialTheme.typography.labelMedium,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.width(TIME_COLUMN_DP.dp),
                )
                Text(
                    text = cue.text,
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (isCurrent) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurface,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
    }
}
