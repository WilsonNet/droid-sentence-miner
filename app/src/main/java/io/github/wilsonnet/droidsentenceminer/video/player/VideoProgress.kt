package io.github.wilsonnet.droidsentenceminer.video.player

import android.content.Context
import androidx.core.content.edit
import io.github.wilsonnet.droidsentenceminer.AppContainer
import io.github.wilsonnet.droidsentenceminer.video.library.VideoEntity
import io.github.wilsonnet.droidsentenceminer.video.subs.SrtWriter
import io.github.wilsonnet.droidsentenceminer.video.subs.SubtitleCue
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Persistence for the open video: resume position (library row, or per URI for files opened from
 * other apps) and edited subtitle timings (saved as the video's synced subtitle file).
 */
object VideoProgress {
    private const val FILE = "video_progress"
    private const val MAX_ENTRIES = 200
    private const val SAVE_SUBTITLES_DELAY_MS = 1_500L
    private const val SYNCED_SUFFIX = ".synced.srt"

    @Volatile private var pendingSubtitleSave: Job? = null

    /** Saves [session]'s position. */
    fun save(context: Context, session: VideoSession) {
        val state = session.player.state.value
        if (!state.isLoaded) return
        val videoId = session.source.videoId
        if (videoId >= 0) {
            val container = AppContainer.from(context)
            container.appScope.launch {
                container.videoRepo.updatePosition(id = videoId, positionMs = state.positionMs, durationMs = state.durationMs)
            }
        } else {
            val prefs = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            prefs.edit {
                if (prefs.all.size > MAX_ENTRIES) clear()
                putLong(session.source.uri.toString(), state.positionMs)
            }
        }
    }

    /** The saved position of [uri], 0 when none. */
    fun positionOf(context: Context, uri: String): Long =
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getLong(uri, 0)

    /**
     * Saves edited timings of a library video as its synced subtitle (debounced: manual sync
     * steps come in bursts). Files opened from other apps keep edits for the session only.
     */
    fun saveSubtitles(context: Context, session: VideoSession, cues: List<SubtitleCue>) {
        val videoId = session.source.videoId
        if (videoId < 0) return
        val container = AppContainer.from(context)
        val name = session.source.subtitleName
        val base = name?.run { substringBeforeLast('.').removeSuffix(".synced") } ?: "subtitles"
        pendingSubtitleSave?.cancel()
        pendingSubtitleSave =
            container.appScope.launch {
                delay(SAVE_SUBTITLES_DELAY_MS)
                val bytes = SrtWriter.write(cues).toByteArray()
                container.videoRepo.setSubtitle(
                    id = videoId,
                    name = base + SYNCED_SUFFIX,
                    bytes = bytes,
                    source = VideoEntity.SUBTITLE_SYNCED,
                )
            }
    }
}
