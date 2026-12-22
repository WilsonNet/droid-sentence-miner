package io.github.wilsonnet.droidsentenceminer.localaudio

import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.core.net.toUri
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.io.InputStream

/** What Settings → Advanced shows about the collection. */
sealed interface LocalAudioStatus {
    /** No folder picked. */
    data object NotSet : LocalAudioStatus

    /** Reading the folder (the first time, copying its index). */
    data object Loading : LocalAudioStatus

    /**
     * The collection answers lookups.
     *
     * @property folder the folder's name as the user knows it (`local-audio`, `Download/user_files`).
     * @property sources each source with its number of indexed recordings.
     */
    data class Ready(val folder: String, val sources: List<SourceCount>) : LocalAudioStatus

    /**
     * The folder can't be used.
     *
     * @property message what went wrong, for the user.
     */
    data class Failed(val message: String) : LocalAudioStatus
}

/**
 * One source of a ready collection.
 *
 * @property name the source's name (its id, or its `config.json` name).
 * @property entries how many rows `entries.db` has for it.
 * @property hasFolder its audio folder exists in the collection.
 */
data class SourceCount(val name: String, val entries: Int, val hasFolder: Boolean)

/**
 * One recording's bytes.
 *
 * @property bytes the file as stored.
 * @property extension its extension (`opus`), which decides the card's media name.
 * @property name the add-on's display name (`<source> ネ＼コ [1]`).
 */
@Suppress("UseDataClass") // Holds a ByteArray: a data class's equals would compare it by identity.
class LocalAudioClip(val bytes: ByteArray, val extension: String, val name: String)

/**
 * A [local-audio-yomichan](https://github.com/yomidevs/local-audio-yomichan) collection in a
 * folder the user picked with the system picker: the add-on's own `user_files` layout, read in
 * place so another app (or a desktop sync) shares the same 3 GB of audio. Only the 140 MB
 * `entries.db` index is copied, because SQLite needs a real file.
 */
class LocalAudioLibrary(
    context: Context,
    private val prefs: LocalAudioPrefs,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) {
    private val resolver: ContentResolver = context.contentResolver
    private val lock = Mutex()
    private val mutableStatus = MutableStateFlow<LocalAudioStatus>(LocalAudioStatus.NotSet)

    // One copied index per study language (`<root>/<code>`), so switching languages doesn't copy again.
    private val indexRoot = File(context.noBackupFilesDir, INDEX_DIR)

    @Volatile private var opened: Opened? = null

    // The folder [status] describes; a study-language switch makes it stale.
    @Volatile private var loadedFor: LocalAudioFolder? = null

    /** The collection's state, refreshed by [load]. */
    val status: StateFlow<LocalAudioStatus> = mutableStatus.asStateFlow()

    // A loaded collection: its tree, where each source's folder is, and the copied index.
    private data class Opened(
        val tree: LocalAudioTree,
        val sources: List<LocalAudioSource>,
        val folders: Map<String, String>,
        val index: LocalAudioIndex,
        val counts: Map<String, Int>,
    )

    /** Remembers [tree] (from `ACTION_OPEN_DOCUMENT_TREE`) with a persistent read grant, then loads it. */
    suspend fun choose(tree: Uri) {
        runCatching { resolver.takePersistableUriPermission(tree, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            .onFailure { Log.w(TAG, "no persistable grant for $tree: $it") }
        prefs.setFolder(tree.toString())
        load()
    }

    /**
     * Forgets the study language's folder and its copied index. The audio itself is untouched, and
     * the read grant stays: another study language may use the same folder.
     */
    suspend fun forget() {
        val folder = prefs.folder.first()
        lock.withLock {
            close()
            withContext(io) { File(indexRoot, folder.language).deleteRecursively() }
        }
        prefs.setFolder(null)
        loadedFor = prefs.folder.first()
        mutableStatus.value = LocalAudioStatus.NotSet
    }

    /** Opens the study language's folder (again), copying its `entries.db` when it changed. */
    suspend fun load() {
        val folder = prefs.folder.first()
        val tree = folder.uri?.toUri()
        if (tree == null) {
            lock.withLock { close() }
            mutableStatus.value = LocalAudioStatus.NotSet
        } else {
            mutableStatus.value = LocalAudioStatus.Loading
            mutableStatus.value =
                lock.withLock {
                    close()
                    withContext(io) { openStatus(uri = tree, language = folder.language) }
                }
        }
        loadedFor = folder
    }

    /** Loads the study language's folder unless it is loaded already (cheap to call before every lookup). */
    suspend fun ensureLoaded() {
        if (prefs.folder.first() != loadedFor) load()
    }

    /** Every recording of [term] read [reading], in the add-on's order. Empty without a collection. */
    suspend fun lookup(term: String, reading: String?): List<LocalAudioHit> {
        ensureLoaded()
        return lock.withLock {
            val collection = opened
            withContext(io) {
                runCatching {
                    collection?.run { index.query(term = term, reading = reading, sources = sources) }
                }.getOrNull().orEmpty()
            }
        }
    }

    /** The first recording of [term] that can be read, or null. */
    suspend fun firstClip(term: String, reading: String?): LocalAudioClip? {
        for (hit in lookup(term, reading)) {
            val clip = read(hit)
            if (clip != null) return clip
        }
        return null
    }

    /** A source's file (as the database names it), or null when it isn't there. Blocking; call off the main thread. */
    @Suppress("MissingUseCall") // The caller reads and closes the stream.
    fun open(source: String, file: String): InputStream? {
        val collection = opened ?: return null
        val folder = collection.folders[source]
        val relative = LocalAudioSources.safeRelativePath(file)
        val document = if (folder == null || relative == null) null else collection.tree.fileId(folderId = folder, relative = relative)
        return document?.let(collection.tree::open)
    }

    /** The collection's sources, in priority order (empty without one). */
    fun sources(): List<LocalAudioSource> = opened?.sources.orEmpty()

    private fun close() {
        val current = opened
        opened = null
        current?.run { index.close() }
    }

    // Opens [uri] and says how it went (on the IO dispatcher, under the lock).
    private fun openStatus(uri: Uri, language: String): LocalAudioStatus {
        val tree = LocalAudioTree(resolver, uri)
        val indexDir = File(indexRoot, language)
        val result = runCatching { openCollection(tree = tree, indexDir = indexDir) }
        result.onSuccess { opened = it }
        return result.fold(
            onSuccess = { collection ->
                val sources =
                    collection.sources.map { source ->
                        val name = LocalAudioSources.shortName(source)
                        SourceCount(name = name, entries = collection.counts[source.id] ?: 0, hasFolder = source.id in collection.folders)
                    }
                LocalAudioStatus.Ready(folder = collection.tree.label, sources = sources)
            },
            onFailure = { error ->
                Log.w(TAG, "local audio folder $uri: $error")
                LocalAudioStatus.Failed(error.message ?: "The folder can't be read.")
            },
        )
    }

    private fun openCollection(tree: LocalAudioTree, indexDir: File): Opened {
        // 0.17.0 kept one index directly in local-audio/; indexes are per language now.
        val stale = indexRoot.listFiles().orEmpty().filter(File::isFile)
        stale.forEach(File::delete)
        var children = tree.list(tree.rootId)
        // The add-on folder itself picked instead of user_files: look one level down.
        val userFiles = children[LocalAudioSources.USER_FILES]
        if (LocalAudioSources.DATABASE !in children && userFiles != null) children = tree.list(userFiles.id)
        val database =
            children[LocalAudioSources.DATABASE]
                ?: throw IOException("No entries.db in this folder. Pick the user_files folder of local-audio-yomichan.")
        val copy = File(indexDir, LocalAudioSources.DATABASE)
        tree.copy(doc = database, target = copy, stamp = File(indexDir, STAMP))
        val index = LocalAudioIndex(copy)
        val indexed = index.sources()
        val config = LocalAudioSources.parseConfig(children[LocalAudioSources.CONFIG]?.let { tree.readText(it.id) })
        val sources = LocalAudioSources.resolve(present = indexed.map { it.id }, config = config)
        val folders = mutableMapOf<String, String>()
        sources.forEach { source ->
            tree.folderId(children = children, path = source.folder)?.let { folders[source.id] = it }
        }
        val counts = indexed.associate { it.id to it.entries }
        return Opened(tree = tree, sources = sources, folders = folders, index = index, counts = counts)
    }

    private companion object {
        const val TAG = "DSM-LocalAudio"
        const val INDEX_DIR = "local-audio"
        const val STAMP = "entries.stamp"
    }
}

/** The recording behind [hit], or null when its file is missing or empty. */
suspend fun LocalAudioLibrary.read(hit: LocalAudioHit, io: CoroutineDispatcher = Dispatchers.IO): LocalAudioClip? {
    val bytes = withContext(io) { open(source = hit.source.id, file = hit.file)?.use { it.readBytes() } }
    val isReadable = bytes != null && bytes.isNotEmpty()
    return if (isReadable) LocalAudioClip(bytes = bytes, extension = LocalAudioSources.extension(hit.file), name = hit.name) else null
}
