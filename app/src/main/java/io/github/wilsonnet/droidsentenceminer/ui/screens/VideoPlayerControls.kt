package io.github.wilsonnet.droidsentenceminer.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Subject
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import io.github.wilsonnet.droidsentenceminer.ui.components.LineDock
import io.github.wilsonnet.droidsentenceminer.ui.components.LineDockActions
import io.github.wilsonnet.droidsentenceminer.ui.components.PlayPauseButton
import io.github.wilsonnet.droidsentenceminer.ui.components.PlayerColors
import io.github.wilsonnet.droidsentenceminer.ui.components.PlayerSeekBar
import io.github.wilsonnet.droidsentenceminer.video.player.VideoSession

private const val SCRIM_ALPHA = 0.72f

/**
 * Controls over the video: top bar (back, title, panels), play/pause in the centre, and at the
 * bottom the subtitle dock (replay line, previous / next line, subtitles on/off) over the seek
 * bar. On a short stage (phone) the dock and play/pause share one row under the top bar, clear of
 * the subtitle. [onBottomHeight] reports the bottom block's height in px so the subtitle sits above
 * it. Fades out while playing.
 */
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
                SessionPlayButton(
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
@Composable
private fun ControlsBottom(
    session: VideoSession,
    onInteraction: () -> Unit,
    hasDock: Boolean,
    modifier: Modifier = Modifier,
) {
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
@Composable
private fun PanelToggle(
    icon: ImageVector,
    label: String,
    target: VideoPanel,
    panel: VideoPanel,
    onPanel: (VideoPanel) -> Unit,
) {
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
@Composable
private fun SubtitleDock(
    session: VideoSession,
    onInteraction: () -> Unit,
    hasPlayButton: Boolean,
    modifier: Modifier = Modifier,
) {
    val settings by session.prefs.settings.collectAsState()
    val act = { action: () -> Unit ->
        onInteraction()
        action()
    }
    LineDock(
        actions =
        LineDockActions(
            onReplay = { act(session::replayLine) },
            onPrevious = { act(session::previousLine) },
            onNext = { act(session::nextLine) },
            onSubtitles = { act(session::toggleSubtitles) },
        ),
        areSubtitlesShown = settings.areSubtitlesShown,
        colors = PlayerColors.OverVideo,
        modifier = modifier,
    ) {
        if (hasPlayButton) SessionPlayButton(session = session, onInteraction = onInteraction, isCompact = true)
    }
}

// Play/pause of the open video.
@Composable
private fun SessionPlayButton(
    session: VideoSession,
    onInteraction: () -> Unit,
    isCompact: Boolean,
    modifier: Modifier = Modifier,
) {
    val state by session.player.state.collectAsState()
    PlayPauseButton(
        isPaused = state.isPaused,
        isCompact = isCompact,
        onClick = {
            onInteraction()
            session.player.togglePause()
        },
        modifier = modifier,
    )
}

// The seek bar: keyframe seeks while dragging, exact on release.
@Composable
private fun ControlsSeekBar(session: VideoSession, onInteraction: () -> Unit, modifier: Modifier = Modifier) {
    val state by session.player.state.collectAsState()
    PlayerSeekBar(
        positionMs = state.positionMs,
        durationMs = state.durationMs,
        color = Color.White,
        onSeek = { target, isFinal ->
            onInteraction()
            session.player.seekTo(target, isExact = isFinal)
        },
        modifier = modifier,
    )
}
