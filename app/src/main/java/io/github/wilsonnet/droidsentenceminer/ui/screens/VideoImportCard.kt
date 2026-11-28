package io.github.wilsonnet.droidsentenceminer.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ClosedCaption
import androidx.compose.material.icons.filled.ClosedCaptionDisabled
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.wilsonnet.droidsentenceminer.video.library.VideoEntity
import io.github.wilsonnet.droidsentenceminer.video.library.VideoFormat
import io.github.wilsonnet.droidsentenceminer.video.library.VideoImportQueue

/** Import in progress: what is happening, to which file, and the copy's byte progress. */
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
internal fun VideoImportCard(state: VideoImportQueue.State, modifier: Modifier = Modifier) {
    val fraction = state.fraction
    Column(
        modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
            Column(Modifier.weight(1f)) {
                Text(stageTitle(state), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                state.itemName?.let { name ->
                    Text(
                        text = name,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (state.total > 1) {
                Text(
                    "${state.current} of ${state.total}",
                    style = MaterialTheme.typography.labelMedium.merge(TabularNumbers),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (fraction != null) {
            LinearProgressIndicator(progress = { fraction }, modifier = Modifier.fillMaxWidth(), drawStopIndicator = {})
            Text(
                "${VideoFormat.size(state.bytesDone)} of ${VideoFormat.size(state.bytesTotal)}",
                style = MaterialTheme.typography.labelSmall.merge(TabularNumbers),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private fun stageTitle(state: VideoImportQueue.State): String {
    val title =
        when (state.stage) {
            VideoImportQueue.Stage.COPYING -> "Copying to this device"
            VideoImportQueue.Stage.READING -> "Reading the video"
            VideoImportQueue.Stage.SUBTITLE -> "Attaching subtitles"
            VideoImportQueue.Stage.PREPARING, null -> "Preparing"
        }
    return title
}

/** Subtitle status of an episode: none, Japanese subtitles, or subtitles synced to the audio. */
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
internal fun SubtitleStatusChip(video: VideoEntity, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val isSynced = video.subtitleSource == VideoEntity.SUBTITLE_SYNCED
    val chipShape = RoundedCornerShape(6.dp)
    when {
        video.subtitlePath == null -> {
            ChipBody(
                text = "No subtitles",
                icon = Icons.Default.ClosedCaptionDisabled,
                background = Color.Transparent,
                foreground = colors.onSurfaceVariant,
                modifier = modifier.border(width = 1.dp, color = colors.outlineVariant, shape = chipShape),
            )
        }

        isSynced -> {
            ChipBody(
                text = "Synced",
                icon = Icons.Default.GraphicEq,
                background = colors.primaryContainer,
                foreground = colors.onPrimaryContainer,
                modifier = modifier,
            )
        }

        else -> {
            ChipBody(
                text = "Japanese subs",
                icon = Icons.Default.ClosedCaption,
                background = colors.secondaryContainer,
                foreground = colors.onSecondaryContainer,
                modifier = modifier,
            )
        }
    }
}

@Suppress("FunctionName") // Composables are PascalCase.
@Composable
private fun ChipBody(
    text: String,
    icon: ImageVector,
    background: Color,
    foreground: Color,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier
            .clip(RoundedCornerShape(6.dp))
            .background(background)
            .padding(start = 6.dp, end = 8.dp, top = 3.dp, bottom = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = foreground, modifier = Modifier.size(14.dp))
        Text(text = text, style = MaterialTheme.typography.labelSmall, color = foreground, maxLines = 1)
    }
}
