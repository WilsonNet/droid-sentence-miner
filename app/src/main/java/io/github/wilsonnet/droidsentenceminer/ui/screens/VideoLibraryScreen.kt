package io.github.wilsonnet.droidsentenceminer.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.wilsonnet.droidsentenceminer.AppContainer
import io.github.wilsonnet.droidsentenceminer.video.library.VideoEntity
import io.github.wilsonnet.droidsentenceminer.video.library.VideoImportQueue
import io.github.wilsonnet.droidsentenceminer.video.library.VideoShelf
import kotlinx.coroutines.launch

// Every type a provider may report for a video or subtitle file; Drive labels .ass/.mkv as
// octet-stream, so "*/*" stays as the fallback.
private val VIDEO_PICK_TYPES =
    arrayOf("video/*", "application/x-matroska", "application/x-subrip", "text/*", "application/octet-stream", "*/*")
private val SUBTITLE_PICK_TYPES = arrayOf("application/x-subrip", "text/*", "application/octet-stream", "*/*")
private val WIDE_WIDTH = 600.dp
private const val CONTINUE_CARD_FRACTION = 0.84f
private const val FADE_IN_MS = 220
private const val FADE_IN_DELAY_MS = 90
private const val FADE_OUT_MS = 90
private const val SCALE_FROM = 0.97f

/**
 * Sizes that change between a phone and a tablet.
 *
 * @property gutter horizontal padding of the page.
 * @property seriesMinWidth smallest series poster column.
 * @property episodeMinWidth smallest episode-list column.
 * @property episodeFrameWidth width of an episode row's frame.
 * @property continueWidth width of a "Continue watching" card.
 */
private data class ShelfMetrics(
    val gutter: Dp,
    val seriesMinWidth: Dp,
    val episodeMinWidth: Dp,
    val episodeFrameWidth: Dp,
    val continueWidth: Dp,
)

/**
 * The video library: continue watching, series shelf, a series' episodes, and import from this
 * device or Google Drive (through the system picker, where the Drive app is a document provider).
 */
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
fun VideoLibraryScreen(
    onPlay: (VideoEntity) -> Unit,
    onFindSubtitles: (VideoEntity) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val container = remember { AppContainer.from(context) }
    val currentOnPlay by rememberUpdatedState(onPlay)
    val currentOnFind by rememberUpdatedState(onFindSubtitles)
    val videos by remember { container.videoRepo.observeAll() }.collectAsState(initial = null)
    val importState by container.videoImports.state.collectAsState()
    val shelf = remember(videos) { VideoShelf.from(videos.orEmpty()) }

    var openSeriesKey by rememberSaveable { mutableStateOf<String?>(null) }
    var removeTarget by remember { mutableStateOf<VideoEntity?>(null) }
    var attachTarget by remember { mutableStateOf<VideoEntity?>(null) }

    val videoPicker =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
            container.videoImports.enqueue(uris)
        }
    val subtitlePicker =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            val target = attachTarget
            attachTarget = null
            if (uri != null && target != null) container.videoImports.attachSubtitle(video = target, uri = uri)
        }
    val actions =
        remember {
            VideoEpisodeActions(
                onPlay = { currentOnPlay(it) },
                onAttachSubtitle = { video ->
                    attachTarget = video
                    subtitlePicker.launch(SUBTITLE_PICK_TYPES)
                },
                onFindSubtitles = { currentOnFind(it) },
                onToggleWatched = { video ->
                    container.appScope.launch {
                        container.videoRepo.markWatched(id = video.id, isWatched = !video.isWatched)
                    }
                },
                onRemove = { removeTarget = it },
            )
        }

    val isSeriesOpen = shelf.series.any { it.key == openSeriesKey }
    BackHandler(enabled = isSeriesOpen) { openSeriesKey = null }

    removeTarget?.let { target ->
        RemoveVideoDialog(
            video = target,
            onDismiss = { removeTarget = null },
            onConfirm = {
                removeTarget = null
                container.appScope.launch { container.videoRepo.delete(target) }
            },
        )
    }

    BoxWithConstraints(modifier.fillMaxSize()) {
        val metrics = shelfMetrics(maxWidth)
        AnimatedContent(
            targetState = if (isSeriesOpen) openSeriesKey else null,
            transitionSpec = {
                val enter = fadeIn(tween(durationMillis = FADE_IN_MS, delayMillis = FADE_IN_DELAY_MS))
                val scale =
                    scaleIn(tween(durationMillis = FADE_IN_MS, delayMillis = FADE_IN_DELAY_MS), initialScale = SCALE_FROM)
                enter + scale togetherWith fadeOut(tween(FADE_OUT_MS))
            },
            label = "videoLibraryPage",
        ) { seriesKey ->
            val series = shelf.series.firstOrNull { it.key == seriesKey }
            if (series == null) {
                ShelfPage(
                    shelf = shelf,
                    isLoaded = videos != null,
                    importState = importState,
                    metrics = metrics,
                    onAdd = { videoPicker.launch(VIDEO_PICK_TYPES) },
                    onDismissResult = { container.videoImports.dismissResult() },
                    onOpenSeries = { openSeriesKey = it.key },
                    onPlay = actions.onPlay,
                )
            } else {
                SeriesPage(
                    series = series,
                    importState = importState,
                    metrics = metrics,
                    actions = actions,
                    onBack = { openSeriesKey = null },
                    onAddSubtitles = { videoPicker.launch(SUBTITLE_PICK_TYPES) },
                    onDismissResult = { container.videoImports.dismissResult() },
                )
            }
        }
    }
}

private fun shelfMetrics(width: Dp): ShelfMetrics {
    val metrics =
        if (width >= WIDE_WIDTH) {
            ShelfMetrics(
                gutter = 24.dp,
                seriesMinWidth = 200.dp,
                episodeMinWidth = 360.dp,
                episodeFrameWidth = 168.dp,
                continueWidth = 320.dp,
            )
        } else {
            ShelfMetrics(
                gutter = 16.dp,
                seriesMinWidth = 148.dp,
                episodeMinWidth = 300.dp,
                episodeFrameWidth = 136.dp,
                continueWidth = (width - 32.dp) * CONTINUE_CARD_FRACTION,
            )
        }
    return metrics
}

@Suppress("FunctionName") // Composables are PascalCase.
@Composable
private fun ShelfPage(
    shelf: VideoShelf,
    isLoaded: Boolean,
    importState: VideoImportQueue.State,
    metrics: ShelfMetrics,
    onAdd: () -> Unit,
    onDismissResult: () -> Unit,
    onOpenSeries: (VideoShelf.Series) -> Unit,
    onPlay: (VideoEntity) -> Unit,
) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = metrics.seriesMinWidth),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = metrics.gutter, end = metrics.gutter, top = 16.dp, bottom = 32.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val isEmptyShown = isLoaded && shelf.isEmpty && !importState.isRunning
        fullWidth("header") { VideoShelfHeader(isActionShown = isLoaded && !isEmptyShown, onAdd = onAdd) }
        importItems(importState = importState, onDismissResult = onDismissResult)
        if (isEmptyShown) {
            fullWidth("empty") { VideoEmptyState(onAdd = onAdd) }
        }
        if (shelf.continueWatching.isNotEmpty()) {
            fullWidth("continueTitle") { VideoSectionTitle("Continue watching") }
            fullWidth("continue") {
                ContinueWatchingRow(
                    videos = VideoList(shelf.continueWatching),
                    cardWidth = metrics.continueWidth,
                    edgePadding = metrics.gutter,
                    onPlay = onPlay,
                    modifier = Modifier.bleed(metrics.gutter),
                )
            }
            fullWidth("seriesTitle") { VideoSectionTitle("Series") }
        }
        items(shelf.series, key = { "series:${it.key}" }) { series ->
            SeriesTile(series = series, onOpen = { onOpenSeries(series) }, modifier = Modifier.animateItem())
        }
    }
}

@Suppress("FunctionName") // Composables are PascalCase.
@Composable
private fun SeriesPage(
    series: VideoShelf.Series,
    importState: VideoImportQueue.State,
    metrics: ShelfMetrics,
    actions: VideoEpisodeActions,
    onBack: () -> Unit,
    onAddSubtitles: () -> Unit,
    onDismissResult: () -> Unit,
) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = metrics.episodeMinWidth),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = metrics.gutter, end = metrics.gutter, top = 12.dp, bottom = 32.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        fullWidth("seriesHeader") {
            SeriesHeader(series = series, onBack = onBack, onPlay = actions.onPlay, onAddSubtitles = onAddSubtitles)
        }
        importItems(importState = importState, onDismissResult = onDismissResult)
        items(series.episodes, key = { it.id }) { video ->
            EpisodeRow(video = video, frameWidth = metrics.episodeFrameWidth, actions = actions, modifier = Modifier.animateItem())
        }
    }
}

private fun LazyGridScope.fullWidth(key: String, content: @Composable () -> Unit) {
    item(key = key, span = { GridItemSpan(maxLineSpan) }) { content() }
}

private fun LazyGridScope.importItems(importState: VideoImportQueue.State, onDismissResult: () -> Unit) {
    if (importState.isRunning) {
        fullWidth("import") { VideoImportCard(importState) }
    } else if (importState.hasResult) {
        fullWidth("importResult") {
            VideoImportResult(
                summary = importState.summary,
                failures = VideoFailures(importState.failures),
                onDismiss = onDismissResult,
            )
        }
    }
}

// Lets a horizontally scrolling row run under the page gutters to the screen edges, so its cards
// slide out of view at the edge instead of being cut at the padding.
private fun Modifier.bleed(gutter: Dp): Modifier {
    val bled =
        layout { measurable, constraints ->
            val extra = gutter.roundToPx()
            val width = constraints.maxWidth + extra * 2
            val placeable = measurable.measure(constraints.copy(minWidth = width, maxWidth = width))
            layout(width = constraints.maxWidth, height = placeable.height) { placeable.place(x = -extra, y = 0) }
        }
    return bled
}
