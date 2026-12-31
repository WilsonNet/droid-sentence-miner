package io.github.wilsonnet.droidsentenceminer.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp

private const val TIME_COLUMN_DP = 76
private const val ROW_PADDING_DP = 10
private const val TIME_PADDING_DP = 14

/**
 * One line of a video's line list: its start time, then [content] (the text), tinted when it is the
 * line being said. A tap plays from there: anywhere on the row, or with [isTimeOnly] on the time
 * alone, for texts that take taps themselves.
 */
@Composable
internal fun SubtitleLineRow(
    startMs: Long,
    isCurrent: Boolean,
    onPlay: () -> Unit,
    modifier: Modifier = Modifier,
    isTimeOnly: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val textColor = if (isCurrent) colors.onSecondaryContainer else colors.onSurface
    val play = Modifier.clickable(onClickLabel = "Play from here", onClick = onPlay)
    Column(modifier.background(if (isCurrent) colors.secondaryContainer else colors.surface)) {
        Row(if (isTimeOnly) Modifier.fillMaxWidth() else Modifier.fillMaxWidth().then(play)) {
            LineTime(
                startMs = startMs,
                color = if (isTimeOnly) colors.primary else colors.onSurfaceVariant,
                modifier = if (isTimeOnly) Modifier.alignByBaseline().then(play) else Modifier.alignByBaseline(),
            )
            Box(Modifier.weight(1f).alignByBaseline().padding(end = 16.dp, top = ROW_PADDING_DP.dp, bottom = ROW_PADDING_DP.dp)) {
                CompositionLocalProvider(value = LocalContentColor provides textColor, content = content)
            }
        }
        HorizontalDivider(color = colors.outlineVariant)
    }
}

@Composable
private fun LineTime(startMs: Long, color: Color, modifier: Modifier = Modifier) {
    Text(
        text = formatTime(startMs),
        style = MaterialTheme.typography.labelMedium,
        fontFamily = FontFamily.Monospace,
        color = color,
        modifier = modifier.width(TIME_COLUMN_DP.dp).padding(start = 16.dp, top = TIME_PADDING_DP.dp, bottom = TIME_PADDING_DP.dp),
    )
}
