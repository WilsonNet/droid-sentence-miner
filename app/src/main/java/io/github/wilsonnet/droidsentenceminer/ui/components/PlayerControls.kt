package io.github.wilsonnet.droidsentenceminer.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.SubtitlesOff
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import java.util.Locale

private const val PLAY_BUTTON_DP = 72
private const val PLAY_ICON_DP = 40
private const val COMPACT_PLAY_BUTTON_DP = 52
private const val COMPACT_PLAY_ICON_DP = 30
private const val DOCK_ALPHA = 0.5f
private const val DOCK_GAP_DP = 4
private const val DOCK_BUTTON_DP = 48
private const val DOCK_ICON_DP = 24
private const val DOCK_PADDING_DP = 4
private const val TRACK_ALPHA = 0.3f
private const val SECONDS_PER_MINUTE = 60
private const val MS_PER_SECOND = 1000
private const val MINUTES_PER_HOUR = 60

/**
 * What the buttons of a [LineDock] do.
 *
 * @property onReplay plays the current line again; null disables the button, as for the next two.
 * @property onPrevious plays the line before.
 * @property onNext plays the line after.
 * @property onSubtitles shows or hides the subtitles; null leaves the button out.
 */
@Immutable
internal data class LineDockActions(
    val onReplay: (() -> Unit)?,
    val onPrevious: (() -> Unit)?,
    val onNext: (() -> Unit)?,
    val onSubtitles: (() -> Unit)?,
)

/** How big a [LineDock]'s buttons are, in dp: larger ones can be hit without looking. */
@Immutable
internal data class DockSize(val button: Int = DOCK_BUTTON_DP, val icon: Int = DOCK_ICON_DP)

/**
 * The colours of a [LineDock] and [PlayerSeekBar].
 *
 * @property container behind the dock's buttons.
 * @property content its icons, and the seek bar's times.
 */
@Immutable
internal data class PlayerColors(val container: Color, val content: Color) {
    /** The usual looks. */
    companion object {
        /** White on a dark veil, readable over any picture. */
        val OverVideo = PlayerColors(container = Color.Black.copy(alpha = DOCK_ALPHA), content = Color.White)
    }
}

/**
 * Subtitle actions on one capsule: replay line, previous / next line, subtitles on/off ([areSubtitlesShown]
 * is null when that isn't known). [content] sits between previous and next (a [PlayPauseButton], or nothing).
 */
@Composable
internal fun LineDock(
    actions: LineDockActions,
    areSubtitlesShown: Boolean?,
    colors: PlayerColors,
    modifier: Modifier = Modifier,
    size: DockSize = DockSize(),
    content: @Composable () -> Unit = {},
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(DOCK_GAP_DP.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier =
        modifier
            .background(colors.container, RoundedCornerShape(percent = 50))
            .padding(horizontal = DOCK_PADDING_DP.dp, vertical = DOCK_PADDING_DP.dp),
    ) {
        DockButton(icon = Icons.Default.Replay, label = "Replay line", color = colors.content, size = size, onClick = actions.onReplay)
        DockButton(
            icon = Icons.Default.ChevronLeft,
            label = "Previous line",
            color = colors.content,
            size = size,
            onClick = actions.onPrevious,
        )
        content()
        DockButton(icon = Icons.Default.ChevronRight, label = "Next line", color = colors.content, size = size, onClick = actions.onNext)
        if (actions.onSubtitles != null) {
            SubtitlesToggle(isShown = areSubtitlesShown, color = colors.content, size = size, onClick = actions.onSubtitles)
        }
    }
}

// One icon button of the dock; without an action it is disabled.
@Composable
private fun DockButton(icon: ImageVector, label: String, color: Color, size: DockSize, onClick: (() -> Unit)?) {
    IconButton(
        onClick = { onClick?.invoke() },
        enabled = onClick != null,
        colors = IconButtonDefaults.iconButtonColors(contentColor = color),
        modifier = Modifier.size(size.button.dp),
    ) {
        Icon(imageVector = icon, contentDescription = label, modifier = Modifier.size(size.icon.dp))
    }
}

// Subtitles on/off: the "off" state is tinted so a listening session reads at a glance.
@Composable
private fun SubtitlesToggle(isShown: Boolean?, color: Color, size: DockSize, onClick: () -> Unit) {
    IconToggleButton(
        checked = isShown == false,
        onCheckedChange = { onClick() },
        colors =
        IconButtonDefaults.iconToggleButtonColors(
            contentColor = color,
            checkedContentColor = MaterialTheme.colorScheme.primary,
        ),
        modifier = Modifier.size(size.button.dp),
    ) {
        Icon(
            imageVector = if (isShown == false) Icons.Default.SubtitlesOff else Icons.Default.Subtitles,
            contentDescription =
            when (isShown) {
                true -> "Hide subtitles"
                false -> "Show subtitles"
                null -> "Show or hide subtitles"
            },
            modifier = Modifier.size(size.icon.dp),
        )
    }
}

/** The filled play/pause button; [isCompact] fits it into a [LineDock]. */
@Composable
internal fun PlayPauseButton(
    isPaused: Boolean,
    isCompact: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FilledIconButton(
        onClick = onClick,
        shape = CircleShape,
        modifier = modifier.size(if (isCompact) COMPACT_PLAY_BUTTON_DP.dp else PLAY_BUTTON_DP.dp),
    ) {
        Icon(
            imageVector = if (isPaused) Icons.Default.PlayArrow else Icons.Default.Pause,
            contentDescription = if (isPaused) "Play" else "Pause",
            modifier = Modifier.size(if (isCompact) COMPACT_PLAY_ICON_DP.dp else PLAY_ICON_DP.dp),
        )
    }
}

/** Position, seek bar, duration. [onSeek] gets every position while dragging, the last one with `true`. */
@Composable
internal fun PlayerSeekBar(
    positionMs: Long,
    durationMs: Long,
    color: Color,
    onSeek: (Long, Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    var dragMs by remember { mutableStateOf<Long?>(null) }
    val duration = durationMs.coerceAtLeast(1)
    val shown = dragMs ?: positionMs
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Text(formatTime(shown), color = color, style = MaterialTheme.typography.labelMedium)
        Slider(
            value = (shown.toFloat() / duration).coerceIn(minimumValue = 0f, maximumValue = 1f),
            onValueChange = { fraction ->
                val target = (fraction * duration).toLong()
                dragMs = target
                onSeek(target, false)
            },
            onValueChangeFinished = {
                dragMs?.let { onSeek(it, true) }
                dragMs = null
            },
            colors = SliderDefaults.colors(inactiveTrackColor = color.copy(alpha = TRACK_ALPHA)),
            modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
        )
        Text(formatTime(durationMs), color = color, style = MaterialTheme.typography.labelMedium)
    }
}

/** `m:ss` or `h:mm:ss`. */
internal fun formatTime(ms: Long): String {
    val totalSeconds = ms.coerceAtLeast(0) / MS_PER_SECOND
    val seconds = totalSeconds % SECONDS_PER_MINUTE
    val minutes = totalSeconds / SECONDS_PER_MINUTE % MINUTES_PER_HOUR
    val hours = totalSeconds / (SECONDS_PER_MINUTE * MINUTES_PER_HOUR)
    return if (hours > 0) {
        String.format(Locale.ROOT, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.ROOT, "%d:%02d", minutes, seconds)
    }
}
