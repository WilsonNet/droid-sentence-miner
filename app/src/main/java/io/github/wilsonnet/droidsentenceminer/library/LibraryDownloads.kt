package io.github.wilsonnet.droidsentenceminer.library

import android.content.Context
import android.util.Log
import io.github.wilsonnet.droidsentenceminer.ebook.EbookLibrary
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap

/**
 * Where a download stands.
 */
sealed interface DownloadState {
    /** Downloading; [progress] is 0..1, null while the size is unknown or the book is being converted. */
    data class Running(val progress: Float?) : DownloadState

    /** Failed with [message]; tapping Get again retries. */
    data class Failed(val message: String) : DownloadState
}

/**
 * One-tap downloads: fetch the EPUB from its source (converting it when needed), import it into
 * the ebook library tagged with its source key, and forget it. Runs on the app scope, so leaving
 * the screen doesn't stop it; several books may download at once.
 */
class LibraryDownloads(private val context: Context, private val scope: CoroutineScope) {
    private val states = MutableStateFlow<Map<String, DownloadState>>(emptyMap())
    private val jobs = ConcurrentHashMap<String, Job>()

    /** Running and failed downloads by source key; a finished one leaves the map (the book is in the library). */
    val state: StateFlow<Map<String, DownloadState>> = states.asStateFlow()

    /** Downloads [ref] from [source] unless it is already running; [onDone] gets the new book's id. */
    fun start(source: LibrarySource, ref: SourceRef, onDone: (Long) -> Unit = {}) {
        val key = ref.key
        if (jobs[key]?.isActive == true) return
        set(key, DownloadState.Running(progress = null))
        jobs[key] =
            scope.launch {
                try {
                    val id = run(source = source, ref = ref)
                    states.update { it - key }
                    onDone(id)
                } catch (e: IOException) {
                    fail(key = key, ref = ref, e = e)
                } catch (e: IllegalArgumentException) {
                    fail(key = key, ref = ref, e = e)
                } finally {
                    jobs.remove(key)
                }
            }
    }

    /** Cancels [key]'s download. */
    fun cancel(key: String) {
        jobs.remove(key)?.cancel()
        states.update { it - key }
    }

    private suspend fun run(source: LibrarySource, ref: SourceRef): Long {
        val env = envOf(context)
        val epub = source.fetchEpub(env = env, ref = ref) { progress -> set(ref.key, DownloadState.Running(progress)) }
        return try {
            set(ref.key, DownloadState.Running(progress = null))
            EbookLibrary.from(context).importFile(file = epub, displayName = "${ref.title}.epub", sourceKey = ref.key).id
        } finally {
            epub.delete()
        }
    }

    private fun fail(key: String, ref: SourceRef, e: Exception) {
        Log.w(TAG, "Download of ${ref.title} (${ref.key}) failed", e)
        set(key, DownloadState.Failed(e.message ?: "Download failed"))
    }

    private fun set(key: String, value: DownloadState) {
        states.update { it + (key to value) }
    }

    /** The environment sources run in. */
    companion object {
        private const val TAG = "DSM-Library"

        /** [context]'s library environment. */
        fun envOf(context: Context): LibraryEnv {
            val assets = context.assets
            return LibraryEnv(
                http = LibraryHttp.client,
                cacheDir = context.cacheDir,
                filesDir = context.filesDir,
                readAsset = { path -> assets.open(path).use { it.readBytes() } },
            )
        }
    }
}
