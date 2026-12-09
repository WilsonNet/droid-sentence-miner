package io.github.wilsonnet.droidsentenceminer.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Subject
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.SubtitlesOff
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.wilsonnet.droidsentenceminer.video.player.VideoSession
import java.util.Locale

private const val SCRIM_ALPHA = 0.72f
private const val PLAY_BUTTON_DP = 72
private const val PLAY_ICON_DP = 40
private const val COMPACT_PLAY_BUTTON_DP = 52
private const val COMPACT_PLAY_ICON_DP = 30
private const val DOCK_ALPHA = 0.5f
private const val DOCK_GAP_DP = 4
private const val DOCK_PADDING_DP = 4
private const val SECONDS_PER_MINUTE = 60
private const val MS_PER_SECOND = 1000
private const val MINUTES_PER_HOUR = 60

/**
 * Controls over the video: top bar (back, title, panels), play/pause in the centre, and at the
 * bottom the subtitle dock (replay line, previous / next line, subtitles on/off) over the seek
 * bar. On a short stage (phone) the dock and play/pause share one row under the top bar, clear of
 * the subtitle. [onBottomHeight] reports the bottom block's height in px so the subtitle sits above
 * it. Fades out while playing.
 */
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
fun VideoControls(
    session: VideoSession,
    isVisible: Boolean,
    panel: VideoPanel,
    onPanel: (VideoPanel) -> Unit,
    onClose: () -> Unit,
    onInteraction: () -> Unit,
    onBottomHeight: (Int) -> Unit,
    isPortrait: Boolean,
    isCompact: Boolean,
    modifier: Modifier = Modifier,
) {
    var topBarPx by remember { mutableIntStateOf(0) }
    AnimatedVisibility(visible = isVisible, enter = fadeIn(), exit = fadeOut(), modifier = modifier) {
        Box {
            ControlsTopBar(
                session = session,
                panel = panel,
                onPanel = onPanel,
                onClose = onClose,
                isPortrait = isPortrait,
                modifier = Modifier.align(Alignment.TopCenter).onSizeChanged { topBarPx = it.height },
            )
            if (isCompact) {
                // Right under the top bar, whose height grows with the status bar.
                val top = with(LocalDensity.current) { topBarPx.toDp() }
                SubtitleDock(
                    session = session,
                    onInteraction = onInteraction,
                    hasPlayButton = true,
                    modifier = Modifier.align(Alignment.TopCenter).padding(top = top),
                )
            } else {
                PlayPauseButton(
                    session = session,
                    onInteraction = onInteraction,
                    isCompact = false,
                    modifier = Modifier.align(Alignment.Center),
                )
            }
            ControlsBottom(
                session = session,
                onInteraction = onInteraction,
                hasDock = !isCompact,
                modifier = Modifier.align(Alignment.BottomCenter).onSizeChanged { onBottomHeight(it.height) },
            )
        }
    }
}

// The dock (on a tall stage) over the seek bar, on one scrim.
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
private fun ControlsBottom(session: VideoSession, onInteraction: () -> Unit, hasDock: Boolean, modifier: Modifier = Modifier) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier =
        modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = SCRIM_ALPHA))))
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)),
    ) {
        if (hasDock) {
            SubtitleDock(session = session, onInteraction = onInteraction, hasPlayButton = false, modifier = Modifier.padding(top = 12.dp))
        }
        ControlsSeekBar(session, onInteraction)
    }
}

// Back, title and the panel toggles.
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
private fun ControlsTopBar(
    session: VideoSession,
    panel: VideoPanel,
    onPanel: (VideoPanel) -> Unit,
    onClose: () -> Unit,
    isPortrait: Boolean,
    modifier: Modifier = Modifier,
) {
    val settings by session.prefs.settings.collectAsState()
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier =
        modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = SCRIM_ALPHA), Color.Transparent)))
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top))
            .padding(horizontal = 4.dp, vertical = 4.dp),
    ) {
        IconButton(onClick = onClose) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Close player", tint = Color.White)
        }
        Column(Modifier.weight(1f)) {
            Text(
                text = session.source.title,
                color = Color.White,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            session.source.subtitleName?.let {
                Text(text = it, color = Color.White.copy(alpha = 0.7f), style = MaterialTheme.typography.labelSmall, maxLines = 1)
            }
        }
        FilterChip(
            selected = settings.isAutoPause,
            onClick = { session.prefs.update { it.copy(isAutoPause = !it.isAutoPause) } },
            label = { Text("Auto-pause") },
        )
        if (!isPortrait) {
            PanelToggle(
                icon = Icons.AutoMirrored.Filled.Subject,
                label = "Subtitle lines",
                target = VideoPanel.LINES,
                panel = panel,
                onPanel = onPanel,
            )
        }
        PanelToggle(icon = Icons.Default.Sync, label = "Sync subtitles", target = VideoPanel.SYNC, panel = panel, onPanel = onPanel)
        PanelToggle(icon = Icons.Default.Tune, label = "Player settings", target = VideoPanel.SETTINGS, panel = panel, onPanel = onPanel)
    }
}

// One panel toggle: highlighted while its panel is open.
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
private fun PanelToggle(icon: ImageVector, label: String, target: VideoPanel, panel: VideoPanel, onPanel: (VideoPanel) -> Unit) {
    val isOpen = panel == target
    IconButton(
        onClick = { onPanel(if (isOpen) VideoPanel.NONE else target) },
        colors =
        IconButtonDefaults.iconButtonColors(
            containerColor = if (isOpen) MaterialTheme.colorScheme.primary else Color.Transparent,
            contentColor = if (isOpen) MaterialTheme.colorScheme.onPrimary else Color.White,
        ),
    ) {
        Icon(icon, contentDescription = label)
    }
}

// Subtitle actions on one capsule: replay line, previous / next line, subtitles on/off; with
// [hasPlayButton] play/pause sits between previous and next. Stepping lines never shows hidden subtitles.
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
private fun SubtitleDock(session: VideoSession, onInteraction: () -> Unit, hasPlayButton: Boolean, modifier: Modifier = Modifier) {
    val settings by session.prefs.settings.collectAsState()
    val act = { action: () -> Unit ->
        onInteraction()
        action()
    }
    Row(
        horizontalArrangement = Arrangement.spacedBy(DOCK_GAP_DP.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier =
        modifier
            .background(Color.Black.copy(alpha = DOCK_ALPHA), RoundedCornerShape(percent = 50))
            .padding(horizontal = DOCK_PADDING_DP.dp, vertical = DOCK_PADDING_DP.dp),
    ) {
        DockButton(icon = Icons.Default.Replay, label = "Replay line") { act(session::replayLine) }
        DockButton(icon = Icons.Default.ChevronLeft, label = "Previous line") { act(session::previousLine) }
        if (hasPlayButton) PlayPauseButton(session = session, onInteraction = onInteraction, isCompact = true)
        DockButton(icon = Icons.Default.ChevronRight, label = "Next line") { act(session::nextLine) }
        SubtitlesToggle(isShown = settings.areSubtitlesShown) { act(session::toggleSubtitles) }
    }
}

// One white icon button of the dock.
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
private fun DockButton(icon: ImageVector, label: String, onClick: () -> Unit) {
    IconButton(onClick = onClick, colors = IconButtonDefaults.iconButtonColors(contentColor = Color.White)) {
        Icon(imageVector = icon, contentDescription = label)
    }
}

// Subtitles on/off: the "off" state is tinted so a listening session reads at a glance.
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
private fun SubtitlesToggle(isShown: Boolean, onClick: () -> Unit) {
    IconToggleButton(
        checked = !isShown,
        onCheckedChange = { onClick() },
        colors =
        IconButtonDefaults.iconToggleButtonColors(
            contentColor = Color.White,
            checkedContentColor = MaterialTheme.colorScheme.primary,
        ),
    ) {
        Icon(
            imageVector = if (isShown) Icons.Default.Subtitles else Icons.Default.SubtitlesOff,
            contentDescription = if (isShown) "Hide subtitles" else "Show subtitles",
        )
    }
}

// The filled play/pause button.
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
private fun PlayPauseButton(session: VideoSession, onInteraction: () -> Unit, isCompact: Boolean, modifier: Modifier = Modifier) {
    val state by session.player.state.collectAsState()
    FilledIconButton(
        onClick = {
            onInteraction()
            session.player.togglePause()
        },
        shape = CircleShape,
        modifier = modifier.size(if (isCompact) COMPACT_PLAY_BUTTON_DP.dp else PLAY_BUTTON_DP.dp),
    ) {
        Icon(
            imageVector = if (state.isPaused) Icons.Default.PlayArrow else Icons.Default.Pause,
            contentDescription = if (state.isPaused) "Play" else "Pause",
            modifier = Modifier.size(if (isCompact) COMPACT_PLAY_ICON_DP.dp else PLAY_ICON_DP.dp),
        )
    }
}

// Position, seek bar (keyframe seeks while dragging, exact on release), duration.
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
private fun ControlsSeekBar(session: VideoSession, onInteraction: () -> Unit, modifier: Modifier = Modifier) {
    val state by session.player.state.collectAsState()
    var dragMs by remember { mutableStateOf<Long?>(null) }
    val duration = state.durationMs.coerceAtLeast(1)
    val shown = dragMs ?: state.positionMs
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Text(formatTime(shown), color = Color.White, style = MaterialTheme.typography.labelMedium)
        Slider(
            value = (shown.toFloat() / duration).coerceIn(minimumValue = 0f, maximumValue = 1f),
            onValueChange = { fraction ->
                onInteraction()
                val target = (fraction * duration).toLong()
                dragMs = target
                session.player.seekTo(target, isExact = false)
            },
            onValueChangeFinished = {
                dragMs?.let { session.player.seekTo(it, isExact = true) }
                dragMs = null
            },
            colors = SliderDefaults.colors(inactiveTrackColor = Color.White.copy(alpha = 0.3f)),
            modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
        )
        Text(formatTime(state.durationMs), color = Color.White, style = MaterialTheme.typography.labelMedium)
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
