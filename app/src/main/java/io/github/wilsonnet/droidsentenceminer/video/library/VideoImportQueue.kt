package io.github.wilsonnet.droidsentenceminer.video.library

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.util.Log
import androidx.compose.runtime.Immutable
import androidx.core.content.getSystemService
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

/**
 * Background video import, one item at a time on [scope] under a partial wake lock, so a batch
 * survives leaving the screen. Local documents are linked in place (persisted read permission);
 * cloud ones (Google Drive through its document provider, …) are copied into
 * `getExternalFilesDir("videos")` with byte progress. Subtitles picked alongside pair by file stem.
 */
@Suppress("TooManyFunctions") // One small step per stage of the import; splitting them would scatter the state updates.
class VideoImportQueue(
    private val context: Context,
    private val repository: VideoRepository,
    private val scope: CoroutineScope,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) {
    /** One queued unit of work. */
    private sealed interface Job {
        val name: String

        class AddVideo(val uri: Uri, val doc: VideoImportSteps.Doc, val subtitle: VideoFiles.Picked<Uri>?) : Job {
            override val name: String get() = doc.name
        }

        class AddSubtitle(val videoId: Long?, val subtitle: VideoFiles.Picked<Uri>) : Job {
            override val name: String get() = subtitle.name
        }
    }

    /** What the importer is doing right now. */
    enum class Stage {
        /** Resolving the picked files. */
        PREPARING,

        /** Copying a cloud file into app storage. */
        COPYING,

        /** Reading duration and thumbnail. */
        READING,

        /** Saving a subtitle file. */
        SUBTITLE,
    }

    /**
     * Import progress and the latest batch's outcome.
     *
     * @property isRunning true while a batch is being processed.
     * @property current one-based index of the item in progress.
     * @property total items in the batch.
     * @property itemName display name of the item in progress.
     * @property stage what is happening to it.
     * @property bytesDone bytes copied so far (copies only).
     * @property bytesTotal bytes to copy, 0 when unknown.
     * @property added videos added by the batch.
     * @property subtitlesAttached subtitles attached by the batch.
     * @property skipped files that were already in the library or not videos/subtitles.
     * @property failures error lines ("name: reason").
     */
    @Immutable
    data class State(
        val isRunning: Boolean = false,
        val current: Int = 0,
        val total: Int = 0,
        val itemName: String? = null,
        val stage: Stage? = null,
        val bytesDone: Long = 0,
        val bytesTotal: Long = 0,
        val added: List<VideoEntity> = emptyList(),
        val subtitlesAttached: Int = 0,
        val skipped: List<String> = emptyList(),
        val failures: List<String> = emptyList(),
    ) {
        /** Copy progress in 0..1, null when indeterminate. */
        val fraction: Float?
            get() {
                val isKnown = stage == Stage.COPYING && bytesTotal > 0
                val value = bytesDone.toFloat() / bytesTotal.coerceAtLeast(1)
                return if (isKnown) value.coerceIn(minimumValue = 0f, maximumValue = 1f) else null
            }

        /** True when a finished batch left something to report. */
        val hasResult: Boolean
            get() = !isRunning && (added.isNotEmpty() || subtitlesAttached > 0 || skipped.isNotEmpty() || failures.isNotEmpty())

        /** One-line outcome of a finished batch, or null. */
        val summary: String?
            get() {
                val parts =
                    buildList {
                        if (added.size == 1) add("Added “${added[0].title}”")
                        if (added.size > 1) add("Added ${added.size} videos")
                        if (subtitlesAttached > 0) add(plural(count = subtitlesAttached, word = "subtitle") + " attached")
                        if (skipped.isNotEmpty()) add(plural(count = skipped.size, word = "file") + " skipped")
                    }
                return if (isRunning || parts.isEmpty()) null else parts.joinToString(" · ")
            }
    }

    private val mutableState = MutableStateFlow(State())

    /** Observable progress. */
    val state: StateFlow<State> = mutableState

    private val pending = ArrayDeque<Job>()
    private var isDraining = false

    /**
     * Imports picked documents: videos are added (subtitles with the same stem attached to them);
     * subtitles alone attach to library videos with the same original file name.
     */
    fun enqueue(uris: List<Uri>) {
        if (uris.isEmpty()) return
        // Picker grants last only while the process lives; persist the ones we keep linking to.
        uris.filter { VideoFiles.isLocalProvider(it.authority) }.forEach { uri ->
            runCatching {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }
        start(preparing = true)
        scope.launch {
            val jobs = withContext(io) { plan(uris) }
            add(jobs)
        }
    }

    /** Attaches the subtitle document [uri] to [video]. */
    fun attachSubtitle(video: VideoEntity, uri: Uri) {
        start(preparing = true)
        scope.launch {
            val doc = withContext(io) { VideoImportSteps.describe(context, uri) }
            add(listOf(Job.AddSubtitle(videoId = video.id, subtitle = VideoFiles.Picked(handle = uri, name = doc.name))))
        }
    }

    /** Clears a finished batch's outcome (after the screen showed it). */
    fun dismissResult() {
        mutableState.update { s -> if (s.isRunning) s else State() }
    }

    private fun plan(uris: List<Uri>): List<Job> {
        val docs = uris.associateWith { VideoImportSteps.describe(context, it) }
        val videos = mutableListOf<VideoFiles.Picked<Uri>>()
        val subtitles = mutableListOf<VideoFiles.Picked<Uri>>()
        val skipped = mutableListOf<String>()
        docs.forEach { (uri, doc) ->
            val picked = VideoFiles.Picked(handle = uri, name = doc.name)
            when (VideoFiles.kindOf(name = doc.name, mimeType = doc.mimeType)) {
                VideoFiles.Kind.VIDEO -> videos += picked
                VideoFiles.Kind.SUBTITLE -> subtitles += picked
                VideoFiles.Kind.OTHER -> skipped += "${doc.name} (not a video or subtitle)"
            }
        }
        if (skipped.isNotEmpty()) mutableState.update { it.copy(skipped = it.skipped + skipped) }
        val pairing = VideoFiles.pair(videos = videos, subtitles = subtitles)
        val adds =
            pairing.videos.map { (video, sub) ->
                Job.AddVideo(uri = video.handle, doc = docs.getValue(video.handle), subtitle = sub)
            }
        return adds + pairing.strays.map { Job.AddSubtitle(videoId = null, subtitle = it) }
    }

    @Synchronized
    private fun start(preparing: Boolean) {
        if (!isDraining && !mutableState.value.isRunning) {
            mutableState.value = State(isRunning = true, stage = if (preparing) Stage.PREPARING else null)
        }
    }

    @Synchronized
    private fun add(jobs: List<Job>) {
        pending.addAll(jobs)
        mutableState.update { it.copy(total = it.total + jobs.size) }
        if (!isDraining) {
            isDraining = true
            scope.launch { drain() }
        }
    }

    @Synchronized
    private fun next(): Job? {
        val job = pending.removeFirstOrNull()
        if (job == null) {
            isDraining = false
            mutableState.update {
                it.copy(isRunning = false, stage = null, itemName = null, bytesDone = 0, bytesTotal = 0)
            }
        }
        return job
    }

    private suspend fun drain() {
        val wakeLock = context.getSystemService<PowerManager>()?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "DSM:videoImport")
        wakeLock?.acquire(WAKE_LOCK_TIMEOUT_MS)
        try {
            while (true) {
                val job = next() ?: break
                mutableState.update {
                    it.copy(current = it.current + 1, itemName = job.name, bytesDone = 0, bytesTotal = 0)
                }
                process(job)
            }
        } finally {
            if (wakeLock?.isHeld == true) wakeLock.release()
        }
    }

    private suspend fun process(job: Job) {
        try {
            when (job) {
                is Job.AddVideo -> addVideo(job)
                is Job.AddSubtitle -> addSubtitle(videoId = job.videoId, subtitle = job.subtitle)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: IOException) {
            fail(name = job.name, error = e)
        } catch (e: SecurityException) {
            fail(name = job.name, error = e)
        } catch (e: IllegalStateException) {
            fail(name = job.name, error = e)
        } catch (e: IllegalArgumentException) {
            fail(name = job.name, error = e)
        }
    }

    private fun fail(name: String, error: Throwable) {
        Log.w(TAG, "Import failed: $name", error)
        mutableState.update { it.copy(failures = it.failures + "$name: ${error.message ?: "import failed"}") }
    }

    private suspend fun addVideo(job: Job.AddVideo) {
        val isLocal = VideoFiles.isLocalProvider(job.uri.authority)
        val existing = if (isLocal) repository.findByUri(job.uri.toString()) else findCopy(job.doc)
        val video = existing ?: importVideo(job = job, isLocal = isLocal)
        if (existing != null) {
            mutableState.update {
                it.copy(skipped = it.skipped + "${job.doc.name} (already in the library)")
            }
        }
        job.subtitle?.let { addSubtitle(videoId = video.id, subtitle = it) }
    }

    private suspend fun findCopy(doc: VideoImportSteps.Doc): VideoEntity? {
        val copy =
            repository.all().firstOrNull { video ->
                val isSameSize = doc.sizeBytes == 0L || video.sizeBytes == doc.sizeBytes
                video.isDownloaded && video.sourceName == doc.name && isSameSize
            }
        return copy
    }

    private suspend fun importVideo(job: Job.AddVideo, isLocal: Boolean): VideoEntity {
        val playable = if (isLocal) job.uri else copyIn(job)
        mutableState.update { it.copy(stage = Stage.READING) }
        val info = withContext(io) { VideoMetadata.read(context, playable) }
        val parsed = EpisodeName.parse(job.doc.name)
        val now = System.currentTimeMillis()
        val inserted =
            repository.insert(
                VideoEntity(
                    uri = playable.toString(),
                    title = job.doc.name.substringBeforeLast('.'),
                    seriesTitle = parsed.series,
                    episode = parsed.episode,
                    durationMs = info.durationMs,
                    sizeBytes = job.doc.sizeBytes,
                    addedAt = now,
                    sourceName = job.doc.name,
                    sourceProvider = job.uri.authority.orEmpty(),
                    isDownloaded = !isLocal,
                ),
            )
        val frame = info.frame ?: return inserted.also { added(it) }
        val thumb = File(repository.thumbnailDir, "${inserted.id}.jpg")
        val isSaved =
            withContext(io) {
                VideoMetadata.saveThumbnail(frame = frame, file = thumb).also { frame.recycle() }
            }
        val withThumb = if (isSaved) inserted.copy(thumbnailPath = thumb.absolutePath) else inserted
        if (isSaved) repository.update(withThumb)
        added(withThumb)
        return withThumb
    }

    private fun added(video: VideoEntity) {
        mutableState.update { it.copy(added = it.added + video) }
    }

    private suspend fun copyIn(job: Job.AddVideo): Uri {
        val dir = context.getExternalFilesDir("videos") ?: File(context.filesDir, "videos")
        mutableState.update { it.copy(stage = Stage.COPYING, bytesDone = 0, bytesTotal = job.doc.sizeBytes) }
        val target =
            withContext(io) {
                dir.mkdirs()
                VideoImportSteps.checkSpace(context = context, dir = dir, sizeBytes = job.doc.sizeBytes)
                val file = VideoImportSteps.freeFile(dir = dir, name = job.doc.name)
                VideoImportSteps.copy(context = context, uri = job.uri, target = file) { copied ->
                    mutableState.update { it.copy(bytesDone = copied) }
                }
                file
            }
        return Uri.fromFile(target)
    }

    private suspend fun addSubtitle(videoId: Long?, subtitle: VideoFiles.Picked<Uri>) {
        mutableState.update { it.copy(stage = Stage.SUBTITLE, itemName = subtitle.name) }
        val video =
            if (videoId != null) {
                repository.get(videoId)
            } else {
                VideoFiles.matchLibrary(name = subtitle.name, library = repository.all())
            }
        if (video == null) {
            mutableState.update { it.copy(skipped = it.skipped + "${subtitle.name} (no video with that name)") }
            return
        }
        val bytes = withContext(io) { VideoImportSteps.readSubtitle(context, subtitle.handle) }
        repository.setSubtitle(id = video.id, name = subtitle.name, bytes = bytes)
        mutableState.update { it.copy(subtitlesAttached = it.subtitlesAttached + 1) }
    }

    private companion object {
        const val TAG = "DSM-VideoImport"
        const val WAKE_LOCK_TIMEOUT_MS = 3L * 60L * 60L * 1000L
    }
}

/** "1 file", "3 files". */
internal fun plural(count: Int, word: String): String = if (count == 1) "1 $word" else "$count ${word}s"
