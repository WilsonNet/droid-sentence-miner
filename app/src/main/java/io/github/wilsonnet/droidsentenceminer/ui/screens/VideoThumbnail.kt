package io.github.wilsonnet.droidsentenceminer.ui.screens

import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.wilsonnet.droidsentenceminer.video.library.VideoEntity
import io.github.wilsonnet.droidsentenceminer.video.library.VideoFormat
import io.github.wilsonnet.droidsentenceminer.video.library.VideoProgress
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val THUMB_ASPECT = 16f / 9f
private const val CACHE_BYTES = 24 * 1024 * 1024
private const val TRACK_ALPHA = 0.45f
private const val BADGE_ALPHA = 0.72f
private const val WATCHED_DIM_ALPHA = 0.35f
private const val PLACEHOLDER_ALPHA = 0.5f

/** Tabular figures, so durations and episode numbers line up in lists. */
internal val TabularNumbers = TextStyle(fontFeatureSettings = "tnum")

/** Decoded thumbnails shared by every list (they are ~480 px JPEGs; 24 MB holds ~35). */
internal object VideoThumbnailCache {
    private val cache =
        object : LruCache<String, ImageBitmap>(CACHE_BYTES) {
            override fun sizeOf(key: String, value: ImageBitmap): Int = value.width * value.height * Int.SIZE_BYTES
        }

    /** The cached bitmap for [path], or null. */
    fun peek(path: String): ImageBitmap? = cache[path]

    /** Decodes [path] off the main thread (cached), null when the file is gone. */
    suspend fun load(path: String, io: CoroutineDispatcher = Dispatchers.IO): ImageBitmap? {
        val cached = cache[path]
        val bitmap =
            cached ?: withContext(io) {
                val decoded = runCatching { BitmapFactory.decodeFile(path) }.getOrNull()?.asImageBitmap()
                decoded?.also { cache.put(path, it) }
            }
        return bitmap
    }
}

@Composable
private fun rememberThumbnail(path: String?): ImageBitmap? {
    val bitmap by produceState(initialValue = path?.let { VideoThumbnailCache.peek(it) }, path) {
        if (value == null && path != null) value = VideoThumbnailCache.load(path)
    }
    return bitmap
}

/**
 * A video's 16:9 frame: the thumbnail (or its episode number on a quiet placeholder), with the
 * playback progress flush along the bottom, the duration and a watched check. [content] draws
 * extra overlays (a play button).
 */
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
internal fun VideoFrame(
    video: VideoEntity,
    modifier: Modifier = Modifier,
    shape: Shape = MaterialTheme.shapes.medium,
    isDurationShown: Boolean = true,
    content: @Composable BoxScope.() -> Unit = {},
) {
    val bitmap = rememberThumbnail(video.thumbnailPath)
    Box(
        modifier
            .fillMaxWidth()
            .aspectRatio(THUMB_ASPECT)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest),
    ) {
        if (bitmap != null) {
            Image(bitmap = bitmap, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        } else {
            FramePlaceholder(episode = video.episode, modifier = Modifier.align(Alignment.Center))
        }
        if (video.isWatched) {
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = WATCHED_DIM_ALPHA)))
            WatchedCheck(Modifier.align(Alignment.TopEnd).padding(6.dp))
        }
        if (isDurationShown && video.durationMs > 0) {
            DurationBadge(text = VideoFormat.duration(video.durationMs), modifier = Modifier.align(Alignment.BottomEnd))
        }
        if (VideoProgress.isInProgress(video)) {
            ProgressStrip(fraction = VideoProgress.fraction(video), modifier = Modifier.align(Alignment.BottomStart))
        }
        content()
    }
}

// The episode number set large and muted: a missing thumbnail still tells episodes apart.
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
private fun FramePlaceholder(episode: Int?, modifier: Modifier = Modifier) {
    val color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = PLACEHOLDER_ALPHA)
    if (episode != null) {
        Text(
            text = episode.toString(),
            style = MaterialTheme.typography.displaySmall.merge(TabularNumbers),
            fontWeight = FontWeight.Light,
            color = color,
            modifier = modifier,
        )
    } else {
        Icon(imageVector = Icons.Default.Movie, contentDescription = null, tint = color, modifier = modifier.size(36.dp))
    }
}

@Suppress("FunctionName") // Composables are PascalCase.
@Composable
private fun DurationBadge(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall.merge(TabularNumbers),
        color = Color.White,
        modifier =
        modifier
            .padding(horizontal = 6.dp, vertical = 8.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(Color.Black.copy(alpha = BADGE_ALPHA))
            .padding(horizontal = 5.dp, vertical = 1.dp),
    )
}

@Suppress("FunctionName") // Composables are PascalCase.
@Composable
private fun WatchedCheck(modifier: Modifier = Modifier) {
    Icon(
        imageVector = Icons.Default.Check,
        contentDescription = "Watched",
        tint = MaterialTheme.colorScheme.onPrimary,
        modifier =
        modifier
            .size(22.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primary)
            .padding(3.dp),
    )
}

// Flush with the frame's bottom edge, like every streaming shelf: the track is a dark scrim so it
// reads on bright and dark frames alike.
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
private fun ProgressStrip(fraction: Float, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(4.dp).background(Color.Black.copy(alpha = TRACK_ALPHA))) {
        Box(Modifier.fillMaxWidth(fraction).height(4.dp).background(MaterialTheme.colorScheme.primary))
    }
}
