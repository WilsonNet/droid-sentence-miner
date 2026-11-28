package io.github.wilsonnet.droidsentenceminer.ui.screens

import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import io.github.wilsonnet.droidsentenceminer.video.library.VideoEntity
import io.github.wilsonnet.droidsentenceminer.video.player.VideoPlayerActivity

/** The Video tab: the library; playing opens the full-screen player. */
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
fun VideoTab(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    VideoLibraryScreen(
        onPlay = { video -> play(context, video) },
        onFindSubtitles = { _ -> },
        modifier = modifier,
    )
}

private fun play(context: android.content.Context, video: VideoEntity) {
    VideoPlayerActivity.start(
        context = context,
        uri = Uri.parse(video.uri),
        title = video.title,
        videoId = video.id,
        subtitlePath = video.subtitlePath,
        startMs = if (video.isWatched) 0 else video.positionMs,
    )
}
