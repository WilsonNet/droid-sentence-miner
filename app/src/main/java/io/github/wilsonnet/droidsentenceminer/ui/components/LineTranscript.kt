package io.github.wilsonnet.droidsentenceminer.ui.components

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp

// The current line sits a third of the way down: what was just said stays in view above it.
private const val FOLLOW_DIVISOR = 3
private const val HEADER_HEIGHT_DP = 48

/**
 * The lines of a [LineTranscript], whatever player they come from.
 *
 * @property size how many.
 * @property active index of the one being said, -1 before the first.
 * @property startMs when line *i* starts.
 * @property text what line *i* says.
 */
@Immutable
@Suppress("UseDataClass") // Holds functions: value equality means nothing.
internal class TranscriptLines(val size: Int, val active: Int, val startMs: (Int) -> Long, val text: (Int) -> String)

/** The open lookup of a player's lines. */
internal interface LinePicker {
    /** A definition is open. */
    val isOpen: Boolean

    /** The looked-up word's range in line [index], null when it isn't there. */
    fun rangeIn(index: Int): IntRange?

    /** Looks up [range] of line [index]; [anchor] is its place in the window. */
    fun pick(index: Int, range: IntRange, anchor: Rect)

    /** Closes the definition. */
    fun close()
}

/**
 * Every line of a video playing on another screen, following the one being said. Tapping a word opens
 * its definition; the time at the left plays the video from there. Dragging the list stops following
 * until *Current line* is tapped or the video is moved with the controls ([followKey] changes).
 */
@Composable
internal fun LineTranscript(
    lines: TranscriptLines,
    picker: LinePicker,
    followKey: Int,
    onPlayLine: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val list = rememberLazyListState()
    val isDragged by list.interactionSource.collectIsDraggedAsState()
    val currentPicker by rememberUpdatedState(picker)
    var isFollowing by remember { mutableStateOf(true) }
    LaunchedEffect(isDragged) {
        if (isDragged) {
            isFollowing = false
            currentPicker.close()
        }
    }
    LaunchedEffect(followKey) { isFollowing = true }
    FollowLine(list = list, index = lines.active, isOn = isFollowing && !picker.isOpen)
    Column(modifier) {
        TranscriptHeader(lines = lines, isFollowing = isFollowing) { isFollowing = true }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        // A tap beside the words closes the open definition.
        val dismiss = Modifier.pointerInput(Unit) { detectTapGestures { currentPicker.close() } }
        LazyColumn(state = list, modifier = Modifier.weight(1f).then(dismiss)) {
            items(count = lines.size, key = { index -> "$index-${lines.startMs(index)}" }) { index ->
                SubtitleLineRow(
                    startMs = lines.startMs(index),
                    isCurrent = index == lines.active,
                    isTimeOnly = true,
                    onPlay = {
                        isFollowing = true
                        onPlayLine(index)
                    },
                ) {
                    TappableLine(
                        text = lines.text(index),
                        highlight = picker.rangeIn(index),
                        style = MaterialTheme.typography.bodyLarge.copy(color = LocalContentColor.current),
                        onPick = { range, anchor -> picker.pick(index = index, range = range, anchor = anchor) },
                        onMiss = picker::close,
                    )
                }
            }
        }
    }
}

// How many lines there are; once the list was scrolled away, the way back to the current one.
@Composable
private fun TranscriptHeader(lines: TranscriptLines, isFollowing: Boolean, onFollow: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().heightIn(min = HEADER_HEIGHT_DP.dp).padding(start = 16.dp, end = 8.dp),
    ) {
        Text(
            text = "${lines.size} lines",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        if (!isFollowing && lines.active >= 0) TextButton(onClick = onFollow) { Text("Current line") }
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
