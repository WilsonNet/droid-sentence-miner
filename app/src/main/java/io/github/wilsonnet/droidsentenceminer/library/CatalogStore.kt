package io.github.wilsonnet.droidsentenceminer.library

import android.content.Context
import android.util.Log
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.io.File
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * The curated catalogs: the copy bundled in the APK (`assets/library/<code>.json`), replaced by a
 * newer revision fetched from the project site at most once a day and kept in `files/library/`.
 * A catalog of another schema version is ignored, so an old app never reads a format it doesn't know.
 */
class CatalogStore(private val context: Context, private val io: CoroutineDispatcher = Dispatchers.IO) {
    private val loaded = ConcurrentHashMap<String, LibraryCatalog>()
    private val checked = ConcurrentHashMap<String, Long>()

    /** The catalog of [language], null when the app has none for it. */
    suspend fun catalog(language: String): LibraryCatalog? {
        val known = loaded[language]
        return known ?: withContext(io) { loadBest(language) }
    }

    // The newer of the cached and the bundled catalog, remembered.
    private fun loadBest(language: String): LibraryCatalog? {
        val best = listOfNotNull(cached(language), bundled(language)).maxByOrNull { it.revision }
        if (best != null) loaded[language] = best
        return best
    }

    /**
     * Fetches the site's catalog of [language] when the last check is over a day old (or [isForced])
     * and returns it when its revision is newer than the one in use; null otherwise, offline included.
     */
    suspend fun refresh(language: String, isForced: Boolean = false): LibraryCatalog? {
        val now = System.currentTimeMillis()
        val last = checked[language] ?: cachedFile(language).lastModified()
        val isDue = isForced || now - last > TimeUnit.DAYS.toMillis(1)
        return if (isDue) fetchNewer(language = language, now = now) else null
    }

    private suspend fun fetchNewer(language: String, now: Long): LibraryCatalog? {
        checked[language] = now
        val current = catalog(language)
        val fetched =
            try {
                val text = LibraryHttp.text(http = LibraryHttp.client, url = "$SITE/$language.json")
                val newer = parse(text)?.takeIf { current == null || it.revision > current.revision }
                if (newer != null) save(language = language, text = text)
                newer
            } catch (e: IOException) {
                Log.w(TAG, "Catalog refresh for $language failed: ${e.message.orEmpty()}")
                null
            }
        fetched?.let { loaded[language] = it }
        return fetched
    }

    private suspend fun save(language: String, text: String) {
        withContext(io) {
            val file = cachedFile(language)
            file.parentFile?.mkdirs()
            file.writeText(text)
        }
    }

    private fun bundled(language: String): LibraryCatalog? {
        val text =
            try {
                context.assets.open("library/$language.json").use { it.readBytes().toString(Charsets.UTF_8) }
            } catch (_: IOException) {
                null
            }
        return text?.let { parse(it) }
    }

    private fun cached(language: String): LibraryCatalog? {
        val file = cachedFile(language)
        return if (file.isFile) parse(file.readText()) else null
    }

    private fun cachedFile(language: String): File = File(context.filesDir, "library/catalog-$language.json")

    /** Catalog parsing and the site address. */
    companion object {
        /** Where the site serves the catalogs (`site/public/library/`). */
        const val SITE = "https://wilsonnet.github.io/droid-sentence-miner/library"
        private const val TAG = "DSM-Library"
        private val json = Json { ignoreUnknownKeys = true }

        /** [text] as a catalog of the schema this app reads, null otherwise. */
        fun parse(text: String): LibraryCatalog? {
            val catalog =
                try {
                    json.decodeFromString<LibraryCatalog>(text)
                } catch (e: SerializationException) {
                    Log.w(TAG, "Unreadable catalog: ${e.message.orEmpty()}")
                    null
                } catch (e: IllegalArgumentException) {
                    Log.w(TAG, "Unreadable catalog: ${e.message.orEmpty()}")
                    null
                }
            return catalog?.takeIf { it.version == LibraryCatalog.SCHEMA }
        }
    }
}
