package io.github.wilsonnet.droidsentenceminer.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ClosedCaption
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RemoveDone
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.wilsonnet.droidsentenceminer.video.library.VideoEntity
import io.github.wilsonnet.droidsentenceminer.video.library.VideoFormat
import io.github.wilsonnet.droidsentenceminer.video.library.VideoProgress
import io.github.wilsonnet.droidsentenceminer.video.library.VideoShelf

/**
 * What an episode can do; one instance per screen so rows don't capture fresh lambdas.
 *
 * @property onPlay opens the player.
 * @property onAttachSubtitle picks a subtitle file for the episode.
 * @property onFindSubtitles searches Jimaku for the episode.
 * @property onToggleWatched marks the episode watched or unwatched.
 * @property onRemove asks to remove the episode from the library.
 */
@Stable
internal data class VideoEpisodeActions(
    val onPlay: (VideoEntity) -> Unit,
    val onAttachSubtitle: (VideoEntity) -> Unit,
    val onFindSubtitles: (VideoEntity) -> Unit,
    val onToggleWatched: (VideoEntity) -> Unit,
    val onRemove: (VideoEntity) -> Unit,
)

/** Top of a series page: back, title, progress, the play button and a batch subtitle pick. */
@Suppress("FunctionName") // Composables are PascalCase.
@OptIn(ExperimentalLayoutApi::class) // FlowRow: the two buttons wrap on a 360 dp phone.
@Composable
internal fun SeriesHeader(
    series: VideoShelf.Series,
    onBack: () -> Unit,
    onPlay: (VideoEntity) -> Unit,
    onAddSubtitles: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack, modifier = Modifier.padding(end = 4.dp)) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "All videos")
            }
            Column(Modifier.weight(1f)) {
                Text(
                    text = series.title.ifEmpty { "Untitled" },
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    seriesMeta(series) + subtitledMeta(series),
                    style = MaterialTheme.typography.bodyMedium.merge(TabularNumbers),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            series.upNext?.let { next ->
                Button(onClick = { onPlay(next) }) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text(playLabel(next), modifier = Modifier.padding(start = 8.dp))
                }
            }
            OutlinedButton(onClick = onAddSubtitles) {
                Icon(Icons.Default.ClosedCaption, contentDescription = null, modifier = Modifier.size(18.dp))
                Text("Add subtitle files", modifier = Modifier.padding(start = 8.dp))
            }
        }
        HorizontalDivider(Modifier.padding(top = 4.dp), color = MaterialTheme.colorScheme.outlineVariant)
    }
}

private fun subtitledMeta(series: VideoShelf.Series): String {
    val missing = series.episodes.size - series.subtitledCount
    return if (missing == 0 || missing == series.episodes.size) "" else " · $missing without subtitles"
}

private fun playLabel(video: VideoEntity): String {
    val target = video.episode?.let { "episode $it" } ?: "“${video.title}”"
    return if (VideoProgress.isInProgress(video)) "Resume $target" else "Play $target"
}

/** One episode: frame, number, title, subtitle status and its menu. Tap plays. */
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
internal fun EpisodeRow(
    video: VideoEntity,
    frameWidth: Dp,
    actions: VideoEpisodeActions,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClickLabel = "Play", onClick = { actions.onPlay(video) })
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        VideoFrame(video = video, modifier = Modifier.width(frameWidth))
        Column(Modifier.weight(1f).padding(top = 2.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            EpisodeTitles(video)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SubtitleStatusChip(video)
                if (VideoProgress.isInProgress(video)) {
                    Text(
                        text = VideoFormat.remaining(video),
                        style = MaterialTheme.typography.labelSmall.merge(TabularNumbers),
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                    )
                }
            }
        }
        Box { EpisodeMenu(video = video, actions = actions) }
    }
}

@Suppress("FunctionName") // Composables are PascalCase.
@Composable
private fun EpisodeTitles(video: VideoEntity) {
    val isNumbered = video.episode != null
    val colors = MaterialTheme.colorScheme
    Column {
        if (isNumbered) {
            Text(
                text = episodeLabel(video),
                style = MaterialTheme.typography.titleSmall.merge(TabularNumbers),
                fontWeight = FontWeight.SemiBold,
                color = if (video.isWatched) colors.onSurfaceVariant else colors.onSurface,
            )
        }
        Text(
            text = video.title,
            style = if (isNumbered) MaterialTheme.typography.bodySmall else MaterialTheme.typography.titleSmall,
            color = if (isNumbered || video.isWatched) colors.onSurfaceVariant else colors.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Suppress("FunctionName") // Composables are PascalCase.
@Composable
private fun EpisodeMenu(video: VideoEntity, actions: VideoEpisodeActions) {
    var isOpen by remember { mutableStateOf(false) }
    IconButton(onClick = { isOpen = true }) {
        Icon(Icons.Default.MoreVert, contentDescription = "Options for ${episodeLabel(video)}")
    }
    DropdownMenu(expanded = isOpen, onDismissRequest = { isOpen = false }) {
        MenuEntry(text = if (VideoProgress.isInProgress(video)) "Resume" else "Play", icon = Icons.Default.PlayArrow) {
            isOpen = false
            actions.onPlay(video)
        }
        MenuEntry(text = "Attach subtitle file", icon = Icons.Default.UploadFile) {
            isOpen = false
            actions.onAttachSubtitle(video)
        }
        MenuEntry(text = "Find subtitles on Jimaku", icon = Icons.Default.Search) {
            isOpen = false
            actions.onFindSubtitles(video)
        }
        MenuEntry(
            text = if (video.isWatched) "Mark as unwatched" else "Mark as watched",
            icon = if (video.isWatched) Icons.Default.RemoveDone else Icons.Outlined.CheckCircle,
        ) {
            isOpen = false
            actions.onToggleWatched(video)
        }
        HorizontalDivider()
        DropdownMenuItem(
            text = { Text("Remove from library", color = MaterialTheme.colorScheme.error) },
            leadingIcon = {
                Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error)
            },
            onClick = {
                isOpen = false
                actions.onRemove(video)
            },
        )
    }
}

@Suppress("FunctionName") // Composables are PascalCase.
@Composable
private fun MenuEntry(text: String, icon: ImageVector, onClick: () -> Unit) {
    DropdownMenuItem(
        text = { Text(text) },
        leadingIcon = { Icon(icon, contentDescription = null) },
        onClick = onClick,
    )
}

/** Confirms removing [video]; says whether the file itself goes too (a Drive copy) or stays (a linked file). */
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
internal fun RemoveVideoDialog(video: VideoEntity, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    val detail =
        if (video.isDownloaded) {
            val size = if (video.sizeBytes > 0) " (${VideoFormat.size(video.sizeBytes)})" else ""
            "Deletes the copy on this device$size and its subtitles. The original in your cloud storage is not touched."
        } else {
            "The video file stays where it is; only its library entry, thumbnail and subtitles are removed."
        }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Remove “${video.title}”?") },
        text = { Text(detail) },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text("Remove", color = MaterialTheme.colorScheme.error) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
