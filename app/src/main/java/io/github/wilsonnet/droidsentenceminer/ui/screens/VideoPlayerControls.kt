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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Subject
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.wilsonnet.droidsentenceminer.video.player.VideoSession
import java.util.Locale

private const val SCRIM_ALPHA = 0.72f
private const val PLAY_BUTTON_DP = 72
private const val PLAY_ICON_DP = 40
private const val COMPACT_PLAY_BUTTON_DP = 52
private const val COMPACT_PLAY_ICON_DP = 30
private const val COMPACT_CENTER_TOP_DP = 56
private const val SECONDS_PER_MINUTE = 60
private const val MS_PER_SECOND = 1000
private const val MINUTES_PER_HOUR = 60

/**
 * Transport controls over the video: top bar (back, title, panels), centre (previous line,
 * play/pause, next line, replay line) and a seek bar. Fades out while playing.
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
    isPortrait: Boolean,
    isCompact: Boolean,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(visible = isVisible, enter = fadeIn(), exit = fadeOut(), modifier = modifier) {
        Box {
            ControlsTopBar(
                session = session,
                panel = panel,
                onPanel = onPanel,
                onClose = onClose,
                isPortrait = isPortrait,
                modifier = Modifier.align(Alignment.TopCenter),
            )
            // On a short stage (phone portrait) the row sits under the top bar, clear of the subtitle.
            val centerModifier =
                if (isCompact) {
                    Modifier.align(Alignment.TopCenter).padding(top = COMPACT_CENTER_TOP_DP.dp)
                } else {
                    Modifier.align(Alignment.Center)
                }
            ControlsCenter(session = session, onInteraction = onInteraction, isCompact = isCompact, modifier = centerModifier)
            ControlsSeekBar(session, onInteraction, Modifier.align(Alignment.BottomCenter))
        }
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
            .windowInsetsPadding(WindowInsets.safeDrawing)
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

// Previous line, play/pause, next line, replay line.
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
private fun ControlsCenter(session: VideoSession, onInteraction: () -> Unit, isCompact: Boolean, modifier: Modifier = Modifier) {
    val state by session.player.state.collectAsState()
    val white = IconButtonDefaults.iconButtonColors(contentColor = Color.White)
    Row(horizontalArrangement = Arrangement.spacedBy(20.dp), verticalAlignment = Alignment.CenterVertically, modifier = modifier) {
        IconButton(
            onClick = {
                onInteraction()
                session.previousLine()
            },
            colors = white,
        ) { Icon(Icons.Default.SkipPrevious, contentDescription = "Previous line") }
        FilledIconButton(
            onClick = {
                onInteraction()
                session.player.togglePause()
            },
            shape = CircleShape,
            modifier = Modifier.size(if (isCompact) COMPACT_PLAY_BUTTON_DP.dp else PLAY_BUTTON_DP.dp),
        ) {
            Icon(
                if (state.isPaused) Icons.Default.PlayArrow else Icons.Default.Pause,
                contentDescription = if (state.isPaused) "Play" else "Pause",
                modifier = Modifier.size(if (isCompact) COMPACT_PLAY_ICON_DP.dp else PLAY_ICON_DP.dp),
            )
        }
        IconButton(
            onClick = {
                onInteraction()
                session.nextLine()
            },
            colors = white,
        ) { Icon(Icons.Default.SkipNext, contentDescription = "Next line") }
        IconButton(
            onClick = {
                onInteraction()
                session.replayLine()
            },
            colors = white,
        ) { Icon(Icons.Default.Replay, contentDescription = "Replay line") }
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
        modifier =
        modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = SCRIM_ALPHA))))
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 16.dp, vertical = 8.dp),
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
