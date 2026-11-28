package io.github.wilsonnet.droidsentenceminer.ui.screens

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.net.toUri
import io.github.wilsonnet.droidsentenceminer.AppContainer
import io.github.wilsonnet.droidsentenceminer.video.library.VideoEntity
import io.github.wilsonnet.droidsentenceminer.video.player.VideoPlayerActivity
import kotlinx.coroutines.launch

/** The Video tab: the library; playing opens the full-screen player, "find subtitles" opens Jimaku. */
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
fun VideoTab(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val container = remember { AppContainer.from(context) }
    var jimakuFor by remember { mutableStateOf<VideoEntity?>(null) }
    VideoLibraryScreen(
        onPlay = { video -> play(context, video) },
        onFindSubtitles = { video -> jimakuFor = video },
        modifier = modifier,
    )
    jimakuFor?.let { video ->
        JimakuSubtitleSheet(
            seriesTitle = video.seriesTitle,
            fileName = video.sourceName,
            onPicked = { name, bytes ->
                jimakuFor = null
                container.appScope.launch {
                    container.videoRepo.setSubtitle(id = video.id, name = name, bytes = bytes, source = VideoEntity.SUBTITLE_JIMAKU)
                }
            },
            onDismiss = { jimakuFor = null },
        )
    }
}

private fun play(context: Context, video: VideoEntity) {
    VideoPlayerActivity.start(
        context = context,
        uri = video.uri.toUri(),
        title = video.title,
        videoId = video.id,
        subtitlePath = video.subtitlePath,
        startMs = if (video.isWatched) 0 else video.positionMs,
    )
}
