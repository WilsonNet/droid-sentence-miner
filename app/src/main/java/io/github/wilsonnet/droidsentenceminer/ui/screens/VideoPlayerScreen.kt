package io.github.wilsonnet.droidsentenceminer.ui.screens

import android.view.SurfaceHolder
import android.view.SurfaceView
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import io.github.wilsonnet.droidsentenceminer.video.player.VideoPlayerKeys
import io.github.wilsonnet.droidsentenceminer.video.player.VideoSession
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlin.math.roundToInt

private const val CONTROLS_HIDE_MS = 3_500L
private const val SIDE_PANEL_DP = 380
private const val WIDE_DP = 720
private const val SEEK_ZONE_FRACTION = 0.33f
private const val PORTRAIT_STAGE_MAX = 0.6f
private const val DEFAULT_ASPECT = 16f / 9f
private const val PANEL_OPEN_MS = 320
private const val PANEL_CLOSE_MS = 240

// Exponential ease-out: the panel arrives fast and settles; same curve out so the picture glides back.
private val PANEL_EASING = CubicBezierEasing(a = 0.16f, b = 1f, c = 0.3f, d = 1f)
private val PANEL_OPEN = tween<Float>(durationMillis = PANEL_OPEN_MS, easing = PANEL_EASING)
private val PANEL_CLOSE = tween<Float>(durationMillis = PANEL_CLOSE_MS, easing = PANEL_EASING)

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
 * list under the picture; landscape keeps the picture full screen with the panel sliding in at
 * the side.
 *
 * The stage (and its SurfaceView) keeps one place in the composition whatever the panel or the
 * orientation: moving it rebuilt the surface, and mpv restarted the hardware decoder (a visible
 * hitch on every panel toggle). The panel slides over the stage; on a wide screen mpv moves the
 * picture into the free space with `video-margin-ratio-right` instead of resizing the surface.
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
    val panelProgress = panelProgress(isOpen = panel != VideoPanel.NONE && !isPortrait)

    val root =
        modifier
            .fillMaxSize()
            .background(Color.Black)
            .focusRequester(focus)
            .focusable()
            .onKeyEvent { VideoPlayerKeys.handle(it, session) }
    BoxWithConstraints(root) {
        val isWide = maxWidth >= WIDE_DP.dp
        // The picture takes its own height in portrait (16:9 on a phone leaves most of the screen to
        // the lines), at most 60 % of the screen.
        val portraitHeight = minOf(a = maxWidth / videoAspect(session), b = maxHeight * PORTRAIT_STAGE_MAX)
        val stageHeight = if (isPortrait && !isInPip) portraitHeight else maxHeight
        val panelWidthPx = with(LocalDensity.current) { SIDE_PANEL_DP.dp.toPx() }
        val isReservingSpace = isWide && !isPortrait
        VideoStage(
            session = session,
            panel = panel,
            onPanel = { panel = it },
            onClose = onClose,
            isPortrait = isPortrait,
            hasOverlays = !isInPip,
            endInsetPx = { if (isReservingSpace) panelProgress.value * panelWidthPx else 0f },
            modifier = Modifier.fillMaxWidth().height(stageHeight),
        )
        if (!isInPip) {
            VideoPanels(
                session = session,
                panel = panel,
                onPanel = { panel = it },
                isPortrait = isPortrait,
                progress = { panelProgress.value },
                portraitHeight = maxHeight - stageHeight,
            )
        }
    }
}

// 0 (closed) → 1 (open) for the side panel's slide.
@Composable
private fun panelProgress(isOpen: Boolean): State<Float> {
    val progress =
        animateFloatAsState(
            targetValue = if (isOpen) 1f else 0f,
            animationSpec = if (isOpen) PANEL_OPEN else PANEL_CLOSE,
            label = "panel",
        )
    return progress
}

// The panel: under the picture in portrait (always the line list at least), else at the end side,
// composed only while it is (partly) on screen and slid in by [progress].
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
private fun BoxScope.VideoPanels(
    session: VideoSession,
    panel: VideoPanel,
    onPanel: (VideoPanel) -> Unit,
    isPortrait: Boolean,
    progress: () -> Float,
    portraitHeight: Dp,
) {
    // The tab to draw while the panel slides out (panel is already NONE then).
    var lastPanel by rememberSaveable { mutableStateOf(VideoPanel.LINES) }
    LaunchedEffect(panel) { if (panel != VideoPanel.NONE) lastPanel = panel }
    val isOnScreen by remember { derivedStateOf { progress() > 0f } }
    when {
        isPortrait -> {
            VideoPanelContent(
                session = session,
                panel = if (panel == VideoPanel.NONE) VideoPanel.LINES else panel,
                onPanel = onPanel,
                modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(portraitHeight),
            )
        }

        isOnScreen -> {
            VideoPanelContent(
                session = session,
                panel = if (panel == VideoPanel.NONE) lastPanel else panel,
                onPanel = onPanel,
                modifier =
                Modifier
                    .align(Alignment.CenterEnd)
                    .width(SIDE_PANEL_DP.dp)
                    .fillMaxHeight()
                    .graphicsLayer { translationX = (1f - progress()) * size.width },
            )
        }

        else -> {
            // Closed.
        }
    }
}

// The picture with its overlays: gestures, subtitle line, controls, buffering spinner. The overlays
// keep clear of [endInsetPx] (a side panel), and mpv's picture follows them.
@Suppress("FunctionName", "LongParameterList") // Composables are PascalCase; the stage's whole wiring.
@Composable
private fun VideoStage(
    session: VideoSession,
    panel: VideoPanel,
    onPanel: (VideoPanel) -> Unit,
    onClose: () -> Unit,
    isPortrait: Boolean,
    hasOverlays: Boolean,
    endInsetPx: () -> Float,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier.background(Color.Black)) {
        val widthPx = constraints.maxWidth
        val inset by rememberUpdatedState(endInsetPx)
        LaunchedEffect(session, widthPx) {
            val ratios = snapshotFlow { marginRatio(insetPx = inset(), widthPx = widthPx) }
            ratios.collect { session.player.setVideoMarginRight(it) }
        }
        VideoSurface(session, Modifier.fillMaxSize())
        if (hasOverlays) {
            StageOverlays(
                session = session,
                panel = panel,
                onPanel = onPanel,
                onClose = onClose,
                isPortrait = isPortrait,
                isCompact = maxHeight < VideoControlsMetrics.COMPACT_STAGE_DP.dp,
                modifier = Modifier.fillMaxSize().endInset(endInsetPx),
            )
        }
    }
}

// Gestures, subtitle line, spinner and controls over the picture.
@Suppress("FunctionName", "LongParameterList") // Composables are PascalCase; the stage's whole wiring.
@Composable
private fun StageOverlays(
    session: VideoSession,
    panel: VideoPanel,
    onPanel: (VideoPanel) -> Unit,
    onClose: () -> Unit,
    isPortrait: Boolean,
    isCompact: Boolean,
    modifier: Modifier = Modifier,
) {
    val state by session.player.state.collectAsState()
    var areControlsVisible by remember { mutableStateOf(true) }
    var interaction by remember { mutableIntStateOf(0) }
    var bottomPx by remember { mutableIntStateOf(0) }
    LaunchedEffect(key1 = areControlsVisible, key2 = state.isPaused, key3 = interaction) {
        if (areControlsVisible && !state.isPaused) {
            delay(CONTROLS_HIDE_MS)
            areControlsVisible = false
        }
    }
    val bump: () -> Unit = { interaction++ }
    val bottomDp = with(LocalDensity.current) { bottomPx.toDp() }
    Box(modifier) {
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
            bottomInsetDp = if (areControlsVisible) bottomDp.value.toInt() else VideoControlsMetrics.SUBTITLE_MARGIN_DP,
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
            onBottomHeight = { bottomPx = it },
            isPortrait = isPortrait,
            isCompact = isCompact,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

// Lays the content out [insetPx] narrower than the space it gets, at the start side; read in the
// layout phase, so an animated inset re-lays out without recomposing.
private fun Modifier.endInset(insetPx: () -> Float): Modifier {
    val inset =
        layout { measurable, constraints ->
            val px = insetPx().roundToInt().coerceIn(minimumValue = 0, maximumValue = constraints.maxWidth)
            val width = constraints.maxWidth - px
            val placeable = measurable.measure(constraints.copy(minWidth = width, maxWidth = width))
            layout(width = constraints.maxWidth, height = placeable.height) { placeable.placeRelative(x = 0, y = 0) }
        }
    return this.then(inset)
}

// The share of the stage width a side panel covers (mpv's `video-margin-ratio-right`).
private fun marginRatio(insetPx: Float, widthPx: Int): Float =
    if (widthPx > 0) (insetPx / widthPx).coerceIn(minimumValue = 0f, maximumValue = 1f) else 0f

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
