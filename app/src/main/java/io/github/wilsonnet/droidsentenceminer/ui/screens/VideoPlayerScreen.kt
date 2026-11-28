package io.github.wilsonnet.droidsentenceminer.ui.screens

import android.view.SurfaceHolder
import android.view.SurfaceView
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import io.github.wilsonnet.droidsentenceminer.video.player.VideoPlayerKeys
import io.github.wilsonnet.droidsentenceminer.video.player.VideoSession
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow

private const val CONTROLS_HIDE_MS = 3_500L
private const val SIDE_PANEL_DP = 380
private const val WIDE_DP = 720
private const val SEEK_ZONE_FRACTION = 0.33f
private const val PORTRAIT_STAGE_MAX = 0.6f
private const val DEFAULT_ASPECT = 16f / 9f

// The video's display aspect ratio (16:9 until mpv knows it).
@Composable
private fun videoAspect(session: VideoSession): Float {
    val state by session.player.state.collectAsState()
    val isKnown = state.videoWidth > 0 && state.videoHeight > 0
    return if (isKnown) state.videoWidth.toFloat() / state.videoHeight else DEFAULT_ASPECT
}

/**
 * The video player: mpv's surface, the study subtitle line (tap a word to look it up and mine
 * it), transport controls, and the line list / sync / settings panels. Portrait puts the line
 * list under the picture; landscape keeps the picture full screen with the panel at the side.
 */
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
fun VideoPlayerScreen(
    session: VideoSession,
    isInPipFlow: StateFlow<Boolean>,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isInPip by isInPipFlow.collectAsState()
    var panel by rememberSaveable { mutableStateOf(VideoPanel.NONE) }
    val config = LocalConfiguration.current
    val isPortrait = config.screenHeightDp > config.screenWidthDp
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    BackHandler(enabled = panel != VideoPanel.NONE && !isPortrait) { panel = VideoPanel.NONE }

    val root =
        modifier
            .fillMaxSize()
            .background(Color.Black)
            .focusRequester(focus)
            .focusable()
            .onKeyEvent { VideoPlayerKeys.handle(it, session) }
    if (isInPip) {
        Box(root) { VideoSurface(session, Modifier.fillMaxSize()) }
        return
    }
    BoxWithConstraints(root) {
        val isWide = maxWidth >= WIDE_DP.dp
        val boxWidth = maxWidth
        val boxHeight = maxHeight
        when {
            isPortrait -> {
                Column(Modifier.fillMaxSize()) {
                    // The picture takes its own height (16:9 on a phone leaves most of the screen to the lines),
                    // at most 60 % of the screen.
                    val stageHeight = minOf(a = boxWidth / videoAspect(session), b = boxHeight * PORTRAIT_STAGE_MAX)
                    VideoStage(
                        session = session,
                        panel = panel,
                        onPanel = { panel = it },
                        onClose = onClose,
                        isPortrait = true,
                        modifier = Modifier.fillMaxWidth().height(stageHeight),
                    )
                    VideoPanelContent(
                        session = session,
                        panel = if (panel == VideoPanel.NONE) VideoPanel.LINES else panel,
                        onPanel = { panel = it },
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            panel != VideoPanel.NONE && isWide -> {
                Row(Modifier.fillMaxSize()) {
                    VideoStage(
                        session = session,
                        panel = panel,
                        onPanel = { panel = it },
                        onClose = onClose,
                        isPortrait = false,
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                    )
                    VideoPanelContent(
                        session = session,
                        panel = panel,
                        onPanel = { panel = it },
                        modifier = Modifier.width(SIDE_PANEL_DP.dp).fillMaxHeight(),
                    )
                }
            }

            else -> {
                Box(Modifier.fillMaxSize()) {
                    VideoStage(
                        session = session,
                        panel = panel,
                        onPanel = { panel = it },
                        onClose = onClose,
                        isPortrait = false,
                        modifier = Modifier.fillMaxSize(),
                    )
                    if (panel != VideoPanel.NONE) {
                        VideoPanelContent(
                            session = session,
                            panel = panel,
                            onPanel = { panel = it },
                            modifier = Modifier.align(Alignment.CenterEnd).width(SIDE_PANEL_DP.dp).fillMaxHeight(),
                        )
                    }
                }
            }
        }
    }
}

// The picture with its overlays: gestures, subtitle line, controls, buffering spinner.
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
private fun VideoStage(
    session: VideoSession,
    panel: VideoPanel,
    onPanel: (VideoPanel) -> Unit,
    onClose: () -> Unit,
    isPortrait: Boolean,
    modifier: Modifier = Modifier,
) {
    val state by session.player.state.collectAsState()
    var areControlsVisible by remember { mutableStateOf(true) }
    var interaction by remember { mutableIntStateOf(0) }
    LaunchedEffect(key1 = areControlsVisible, key2 = state.isPaused, key3 = interaction) {
        if (areControlsVisible && !state.isPaused) {
            delay(CONTROLS_HIDE_MS)
            areControlsVisible = false
        }
    }
    val bump: () -> Unit = { interaction++ }
    BoxWithConstraints(modifier.background(Color.Black)) {
        val isCompact = maxHeight < VideoControlsMetrics.COMPACT_STAGE_DP.dp
        VideoSurface(session, Modifier.fillMaxSize())
        Box(
            Modifier
                .fillMaxSize()
                .pointerInput(session) {
                    detectTapGestures(
                        onTap = { areControlsVisible = !areControlsVisible },
                        onDoubleTap = { at ->
                            val zone = at.x / size.width
                            when {
                                zone < SEEK_ZONE_FRACTION -> session.seekBackStep()
                                zone > 1f - SEEK_ZONE_FRACTION -> session.seekForwardStep()
                                else -> session.player.togglePause()
                            }
                        },
                    )
                },
        )
        VideoSubtitleOverlay(
            session = session,
            bottomInsetDp = subtitleInsetDp(isCompact = isCompact, areControlsVisible = areControlsVisible),
            modifier = Modifier.fillMaxSize(),
        )
        if (state.isBuffering && !state.isPaused) {
            CircularProgressIndicator(Modifier.align(Alignment.Center), color = MaterialTheme.colorScheme.primary)
        }
        VideoControls(
            session = session,
            isVisible = areControlsVisible,
            panel = panel,
            onPanel = { next ->
                bump()
                onPanel(next)
            },
            onClose = onClose,
            onInteraction = bump,
            isPortrait = isPortrait,
            isCompact = isCompact,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

// mpv's SurfaceView; the surface follows the view's lifecycle (attach / resize / detach).
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
private fun VideoSurface(session: VideoSession, modifier: Modifier = Modifier) {
    val current by rememberUpdatedState(session)
    AndroidView(
        modifier = modifier,
        factory = { context ->
            SurfaceView(context).apply {
                holder.addCallback(
                    object : SurfaceHolder.Callback {
                        override fun surfaceCreated(holder: SurfaceHolder) {
                            current.player.attachSurface(holder.surface)
                        }

                        override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
                            current.player.resizeSurface(width, height)
                        }

                        override fun surfaceDestroyed(holder: SurfaceHolder) {
                            current.player.detachSurface()
                        }
                    },
                )
                current.surfaceView = this
            }
        },
    )
    DisposableEffect(session) {
        onDispose { if (session.surfaceView != null) session.surfaceView = null }
    }
}

// Subtitle distance from the stage bottom: above the control bar when it shows.
private fun subtitleInsetDp(isCompact: Boolean, areControlsVisible: Boolean): Int {
    val bar = if (isCompact) VideoControlsMetrics.COMPACT_BOTTOM_BAR_DP else VideoControlsMetrics.BOTTOM_BAR_DP
    return if (areControlsVisible) bar else VideoControlsMetrics.SUBTITLE_MARGIN_DP
}
