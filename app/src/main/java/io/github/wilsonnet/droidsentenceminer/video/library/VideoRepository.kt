package io.github.wilsonnet.droidsentenceminer.video.library

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.core.net.toUri
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File

/**
 * The video library: rows in `video.db`, subtitles in `filesDir/video-subs/<id>/`, thumbnails in
 * `filesDir/video-thumbs/`, cloud copies in `getExternalFilesDir("videos")`.
 */
@Suppress("TooManyFunctions") // One function per library operation the browser and the player need.
class VideoRepository(
    private val context: Context,
    private val dao: VideoDao,
    private val io: CoroutineDispatcher = Dispatchers.IO,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    /** Directory of the thumbnails. */
    val thumbnailDir: File get() = File(context.filesDir, "video-thumbs")

    /** Every video, series then episode order. */
    fun observeAll(): Flow<List<VideoEntity>> = dao.observeAll()

    /** Every video, once. */
    suspend fun all(): List<VideoEntity> = dao.getAll()

    /** One video, or null. */
    suspend fun get(id: Long): VideoEntity? = dao.get(id)

    /** The video already linked to [uri], or null. */
    suspend fun findByUri(uri: String): VideoEntity? = dao.findByUri(uri)

    /** Adds [video] and returns it with its id. */
    suspend fun insert(video: VideoEntity): VideoEntity = video.copy(id = dao.insert(video))

    /** Replaces the row of [video]. */
    suspend fun update(video: VideoEntity) {
        dao.update(video)
    }

    /**
     * Saves the playback position (and the duration the player measured); stopping in the last
     * stretch marks the episode watched ([VideoProgress.isFinished]).
     */
    suspend fun updatePosition(id: Long, positionMs: Long, durationMs: Long) {
        val video = dao.get(id) ?: return
        val duration = if (durationMs > 0) durationMs else video.durationMs
        val isFinished = VideoProgress.isFinished(positionMs = positionMs, durationMs = duration)
        dao.update(
            video.copy(
                positionMs = positionMs.coerceAtLeast(0),
                durationMs = duration,
                lastPlayedAt = clock(),
                isWatched = video.isWatched || isFinished,
            ),
        )
    }

    /** Marks a video watched or not; unwatching also rewinds it. */
    suspend fun markWatched(id: Long, isWatched: Boolean) {
        val video = dao.get(id) ?: return
        dao.update(video.copy(isWatched = isWatched, positionMs = if (isWatched) video.positionMs else 0))
    }

    /** Renames a video and moves it to [seriesTitle] / [episode]. */
    suspend fun rename(id: Long, title: String, seriesTitle: String, episode: Int?) {
        val video = dao.get(id) ?: return
        dao.update(video.copy(title = title.trim(), seriesTitle = seriesTitle.trim(), episode = episode))
    }

    /**
     * Writes a subtitle file for video [id] into `filesDir/video-subs/<id>/` and makes it the
     * active subtitle. [source] is one of `VideoEntity.SUBTITLE_*`.
     */
    suspend fun setSubtitle(
        id: Long,
        name: String,
        bytes: ByteArray,
        source: String = VideoEntity.SUBTITLE_FILE,
    ): File {
        val dir = File(context.filesDir, "video-subs/$id")
        val file = File(dir, VideoFiles.safeFileName(name))
        withContext(io) {
            dir.mkdirs()
            val part = File(dir, "${file.name}.part")
            part.writeBytes(bytes)
            check(part.renameTo(file)) { "Could not save ${file.name}" }
        }
        val video = dao.get(id)
        if (video != null) {
            val syncedAt = if (source == VideoEntity.SUBTITLE_SYNCED) clock() else video.subtitleSyncedAt
            dao.update(
                video.copy(
                    subtitlePath = file.absolutePath,
                    subtitleName = name,
                    subtitleSource = source,
                    subtitleSyncedAt = syncedAt,
                ),
            )
        }
        return file
    }

    /** Detaches the active subtitle (the file stays until the video is removed). */
    suspend fun clearSubtitle(id: Long) {
        val video = dao.get(id) ?: return
        dao.update(video.copy(subtitlePath = null, subtitleName = null, subtitleSource = null, subtitleSyncedAt = null))
    }

    /**
     * Removes [video]: its row, its copy in app storage, thumbnail and subtitles, and the
     * persisted read permission of a linked document.
     */
    suspend fun delete(video: VideoEntity) {
        dao.delete(video.id)
        withContext(io) {
            File(context.filesDir, "video-subs/${video.id}").deleteRecursively()
            video.thumbnailPath?.let { File(it).delete() }
            val uri = video.uri.toUri()
            if (video.isDownloaded && uri.scheme == "file") {
                uri.path?.let { File(it).delete() }
            } else if (uri.scheme == "content") {
                releasePermission(uri)
            }
        }
    }

    private fun releasePermission(uri: Uri) {
        try {
            context.contentResolver.releasePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        } catch (e: SecurityException) {
            Log.w(TAG, "No persisted permission to release for $uri", e)
        }
    }

    private companion object {
        const val TAG = "DSM-Video"
    }
}
