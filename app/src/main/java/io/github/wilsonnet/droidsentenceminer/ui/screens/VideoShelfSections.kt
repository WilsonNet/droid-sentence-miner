package io.github.wilsonnet.droidsentenceminer.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.wilsonnet.droidsentenceminer.video.library.VideoEntity
import io.github.wilsonnet.droidsentenceminer.video.library.VideoFormat
import io.github.wilsonnet.droidsentenceminer.video.library.VideoProgress
import io.github.wilsonnet.droidsentenceminer.video.library.VideoShelf

private const val PLAY_SCRIM_ALPHA = 0.55f
private const val EMPTY_MAX_WIDTH = 480
private const val EMPTY_PITCH =
    "Add episodes and their subtitle files. Tap any word in a line to look it up, " +
        "and send the sentence with its audio and a frame to Anki."

/** Wraps a list of videos for Compose stability (`ComposeUnstableCollections`). */
@Immutable
internal data class VideoList(val items: List<VideoEntity>)

/** "Episode 24", or the title when the name has no number. */
internal fun episodeLabel(video: VideoEntity): String = video.episode?.let { "Episode $it" } ?: video.title

// Screen title and the one primary action. The action hides while the empty state shows its own;
// picks made during an import join the running batch, so it stays enabled.
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
internal fun VideoShelfHeader(isActionShown: Boolean, onAdd: () -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = "Videos",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f),
        )
        if (isActionShown) {
            FilledTonalButton(onClick = onAdd, contentPadding = PaddingValues(start = 12.dp, end = 16.dp, top = 8.dp, bottom = 8.dp)) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Text("Add videos", modifier = Modifier.padding(start = 8.dp))
            }
        }
    }
}

/** A finished import's one-line outcome (and its failures), dismissible. */
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
internal fun VideoImportResult(summary: String?, failures: VideoFailures, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(start = 16.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (summary != null) Text(summary, style = MaterialTheme.typography.bodyMedium)
            failures.items.forEach { line ->
                Text(line, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
        }
        IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, contentDescription = "Dismiss") }
    }
}

/** Wraps failure lines for Compose stability. */
@Immutable
internal data class VideoFailures(val items: List<String>)

/** Empty shelf: what the screen is for and the three steps to fill it (device or Google Drive). */
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
internal fun VideoEmptyState(onAdd: () -> Unit, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().padding(top = 24.dp, bottom = 32.dp), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier.widthIn(max = EMPTY_MAX_WIDTH.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Icon(
                imageVector = Icons.Default.VideoLibrary,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier =
                Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer)
                    .padding(18.dp),
            )
            Text(
                "Watch with Japanese subtitles, mine as you go",
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center,
            )
            Text(
                text = EMPTY_PITCH,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Column(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                EmptyStep(number = 1, text = "Tap Add videos.")
                EmptyStep(
                    number = 2,
                    text = "Pick files on this device, or open the picker’s side menu and choose Drive for your Google Drive.",
                )
                EmptyStep(number = 3, text = "Select the .srt or .ass files too: each pairs with the video of the same name.")
            }
            Button(onClick = onAdd) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Text("Add videos", modifier = Modifier.padding(start = 8.dp))
            }
            Text(
                text = "Videos on this device play where they are. Drive videos are copied here first, so seeking is instant.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Suppress("FunctionName") // Composables are PascalCase.
@Composable
private fun EmptyStep(number: Int, text: String) {
    Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = number.toString(),
            style = MaterialTheme.typography.labelLarge.merge(TabularNumbers),
            color = MaterialTheme.colorScheme.onSecondaryContainer,
            textAlign = TextAlign.Center,
            modifier =
            Modifier
                .size(24.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.secondaryContainer)
                .padding(top = 2.dp),
        )
        Text(text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
    }
}

/** Section heading of the shelf. */
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
internal fun VideoSectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
        modifier = modifier.padding(top = 12.dp),
    )
}

/** Horizontally scrolling "Continue watching" row; the next card peeks so the row reads as scrollable. */
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
internal fun ContinueWatchingRow(
    videos: VideoList,
    cardWidth: Dp,
    edgePadding: Dp,
    onPlay: (VideoEntity) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = edgePadding),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(videos.items, key = { it.id }) { video ->
            ContinueCard(video = video, onClick = { onPlay(video) }, modifier = Modifier.width(cardWidth).animateItem())
        }
    }
}

@Suppress("FunctionName") // Composables are PascalCase.
@Composable
private fun ContinueCard(video: VideoEntity, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val isUpNext = !VideoProgress.isInProgress(video)
    Column(
        modifier.clip(MaterialTheme.shapes.medium).clickable(onClickLabel = "Play", onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        VideoFrame(video = video, isDurationShown = isUpNext) {
            Icon(
                imageVector = Icons.Default.PlayArrow,
                contentDescription = null,
                tint = Color.White,
                modifier =
                Modifier
                    .align(Alignment.Center)
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = PLAY_SCRIM_ALPHA))
                    .padding(10.dp),
            )
        }
        Column(Modifier.padding(start = 2.dp, end = 2.dp, bottom = 4.dp)) {
            Text(
                text = video.seriesTitle,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = episodeLabel(video),
                    style = MaterialTheme.typography.titleSmall.merge(TabularNumbers),
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Text(
                    text = if (isUpNext) "Up next" else VideoFormat.remaining(video),
                    style = MaterialTheme.typography.labelMedium.merge(TabularNumbers),
                    color = if (isUpNext) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
    }
}

/** One series on the shelf: its poster, title and how far along it is. */
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
internal fun SeriesTile(series: VideoShelf.Series, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val poster = series.poster
    Column(
        modifier.clip(MaterialTheme.shapes.large).clickable(onClickLabel = "Open series", onClick = onOpen),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (poster != null) {
            VideoFrame(
                video = poster.copy(isWatched = false, positionMs = 0, episode = null),
                shape = MaterialTheme.shapes.large,
                isDurationShown = false,
            )
        }
        Column(Modifier.padding(start = 2.dp, end = 2.dp, bottom = 6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = series.title.ifEmpty { "Untitled" },
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = seriesMeta(series),
                style = MaterialTheme.typography.labelMedium.merge(TabularNumbers),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** "12 episodes · 3 watched", "1 episode", "12 episodes · all watched". */
internal fun seriesMeta(series: VideoShelf.Series): String {
    val count = series.episodes.size
    val episodes = if (count == 1) "1 episode" else "$count episodes"
    val watched = series.watchedCount
    val progress =
        when {
            watched == 0 -> ""
            watched == count -> " · all watched"
            else -> " · $watched watched"
        }
    return episodes + progress
}
