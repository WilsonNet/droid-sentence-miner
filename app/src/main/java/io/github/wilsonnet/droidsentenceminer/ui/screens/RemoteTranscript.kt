package io.github.wilsonnet.droidsentenceminer.ui.screens

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import io.github.wilsonnet.droidsentenceminer.remote.asbplayer.AsbRemoteState
import io.github.wilsonnet.droidsentenceminer.ui.components.SubtitleLineRow
import io.github.wilsonnet.droidsentenceminer.ui.components.TappableLine

// The current line sits a third of the way down: what was just said stays in view above it.
private const val FOLLOW_DIVISOR = 3
private const val HEADER_HEIGHT_DP = 48

/**
 * Every line of the video, following the one being said. Tapping a word opens its definition;
 * the time at the left plays the video from there. Dragging the list stops following until
 * *Current line* is tapped or the video is moved with the controls ([followKey] changes).
 */
@Composable
internal fun RemoteTranscript(
    state: AsbRemoteState,
    lookup: RemoteLookup,
    followKey: Int,
    onPlayLine: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val list = rememberLazyListState()
    val isDragged by list.interactionSource.collectIsDraggedAsState()
    var isFollowing by remember { mutableStateOf(true) }
    LaunchedEffect(isDragged) {
        if (isDragged) {
            isFollowing = false
            lookup.close()
        }
    }
    LaunchedEffect(followKey) { isFollowing = true }
    FollowLine(list = list, index = state.activeLine, isOn = isFollowing && lookup.pick == null)
    Column(modifier) {
        TranscriptHeader(state = state, isFollowing = isFollowing) { isFollowing = true }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        // A tap beside the words closes the open definition.
        val dismiss = Modifier.pointerInput(lookup) { detectTapGestures { lookup.close() } }
        LazyColumn(state = list, modifier = Modifier.weight(1f).then(dismiss)) {
            itemsIndexed(state.lines, key = { index, line -> "$index-${line.startMs}" }) { index, line ->
                SubtitleLineRow(
                    startMs = line.startMs,
                    isCurrent = index == state.activeLine,
                    isTimeOnly = true,
                    onPlay = {
                        isFollowing = true
                        onPlayLine(index)
                    },
                ) {
                    TappableLine(
                        text = line.text,
                        highlight = lookup.rangeIn(line),
                        style = MaterialTheme.typography.bodyLarge.copy(color = LocalContentColor.current),
                        onPick = { range, anchor ->
                            lookup.open(RemotePick(line = line, range = range, anchor = anchor))
                        },
                        onMiss = lookup::close,
                    )
                }
            }
        }
    }
}

// How many lines there are; once the list was scrolled away, the way back to the current one.
@Composable
private fun TranscriptHeader(state: AsbRemoteState, isFollowing: Boolean, onFollow: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().heightIn(min = HEADER_HEIGHT_DP.dp).padding(start = 16.dp, end = 8.dp),
    ) {
        Text(
            text = "${state.lines.size} lines",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        if (!isFollowing && state.activeLine >= 0) TextButton(onClick = onFollow) { Text("Current line") }
    }
}

@Composable
private fun FollowLine(list: LazyListState, index: Int, isOn: Boolean) {
    var isPlaced by remember { mutableStateOf(false) }
    LaunchedEffect(index, isOn) {
        if (isOn && index >= 0) {
            val offset = -list.layoutInfo.viewportSize.height / FOLLOW_DIVISOR
            // The first time, open on the line instead of scrolling through the episode to it.
            if (isPlaced) list.animateScrollToItem(index, offset) else list.scrollToItem(index, offset)
            isPlaced = true
        }
    }
}
