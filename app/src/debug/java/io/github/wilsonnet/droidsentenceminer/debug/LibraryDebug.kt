package io.github.wilsonnet.droidsentenceminer.debug

import android.app.Application
import io.github.wilsonnet.droidsentenceminer.lang.Languages
import io.github.wilsonnet.droidsentenceminer.library.DownloadState
import io.github.wilsonnet.droidsentenceminer.library.LibraryCatalog
import io.github.wilsonnet.droidsentenceminer.library.PublicLibrary
import io.github.wilsonnet.droidsentenceminer.library.SourceHit
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject

/**
 * `/library`: the Public Library without taps. No argument: the study language's catalog
 * (revision, books per level, authors) and running downloads. `lang=` picks another language;
 * `get=<book id>` downloads a curated book (`wait=1` blocks until it is in the library and
 * reports the time); `search=<query>&source=<id>` searches one source (all when omitted);
 * `refresh=1` fetches the site's catalog now.
 */
internal object LibraryDebug {
    /** Paths answered by [handle]. */
    val PATHS = setOf("/library")

    private const val OK = "ok"
    private const val KEY = "key"
    private const val ERROR = "error"
    private const val WAIT_MS = 600_000L
    private const val POLL_MS = 500L
    private const val LEVELS = 5

    /** Answers one `/library` request. */
    fun handle(app: Application, params: Map<String, String>): JSONObject {
        val library = PublicLibrary.from(app)
        val language = params["lang"]?.let { Languages.byCode(it) } ?: Languages.current
        return runBlocking {
            val catalog =
                if (params["refresh"] == "1") {
                    library.catalogs.refresh(language = language.code, isForced = true) ?: library.catalogs.catalog(language.code)
                } else {
                    library.catalogs.catalog(language.code)
                }
            val bookId = params["get"]
            val query = params["search"]
            when {
                catalog == null -> {
                    JSONObject().put(OK, false).put(ERROR, "no catalog for ${language.code}")
                }

                bookId != null -> {
                    get(app = app, catalog = catalog, bookId = bookId, isWaiting = params["wait"] == "1")
                }

                query != null -> {
                    search(app = app, query = query, sourceId = params["source"], languageCode = language.code)
                }

                else -> {
                    describe(library = library, catalog = catalog)
                }
            }
        }
    }

    private suspend fun get(app: Application, catalog: LibraryCatalog, bookId: String, isWaiting: Boolean): JSONObject {
        val library = PublicLibrary.from(app)
        val language = Languages.byCode(catalog.language)
        val book = catalog.books.firstOrNull { it.id == bookId }
        val done = CompletableDeferred<Long>()
        val started = System.currentTimeMillis()
        val answer = JSONObject()
        if (book == null) {
            answer.put(OK, false).put(ERROR, "no book $bookId")
        } else {
            library.get(language = language, catalog = catalog, book = book) { done.complete(it) }
            val id =
                if (isWaiting) {
                    withTimeoutOrNull(WAIT_MS) {
                        waitFor(library = library, key = book.key, done = done)
                    }
                } else {
                    null
                }
            val failure = library.downloads.state.value[book.key] as? DownloadState.Failed
            answer
                .put(OK, failure == null)
                .put(KEY, book.key)
                .put("bookId", id ?: JSONObject.NULL)
                .put("ms", System.currentTimeMillis() - started)
                .put(ERROR, failure?.message ?: JSONObject.NULL)
        }
        return answer
    }

    // The new book's id, or null once the download failed.
    private suspend fun waitFor(library: PublicLibrary, key: String, done: CompletableDeferred<Long>): Long? {
        var id: Long? = null
        while (id == null && library.downloads.state.value[key] !is DownloadState.Failed) {
            id = withTimeoutOrNull(POLL_MS) { done.await() }
        }
        return id
    }

    private suspend fun search(app: Application, query: String, sourceId: String?, languageCode: String): JSONObject {
        val library = PublicLibrary.from(app)
        val profile = Languages.byCode(languageCode).library
        val sources = profile?.sources.orEmpty().filter { sourceId == null || it.id == sourceId }
        val results = JSONObject()
        sources.forEach { source ->
            val started = System.currentTimeMillis()
            val hits = library.search(source = source, query = query, language = languageCode)
            val list = hits.map { hit -> describe(hit) }
            results.put(source.id, JSONObject().put("ms", System.currentTimeMillis() - started).put("hits", JSONArray(list)))
        }
        return JSONObject().put(OK, true).put("results", results)
    }

    private fun describe(hit: SourceHit): JSONObject {
        val json = JSONObject().put(KEY, hit.ref.key).put("title", hit.ref.title)
        return json.put("author", hit.ref.author).put("note", hit.note)
    }

    private fun describe(library: PublicLibrary, catalog: LibraryCatalog): JSONObject {
        val levels = JSONObject()
        for (level in 1..LEVELS) levels.put("$level", catalog.level(level).size)
        val downloads = JSONObject()
        library.downloads.state.value
            .forEach { (key, state) -> downloads.put(key, state.toString()) }
        return JSONObject()
            .put(OK, true)
            .put("language", catalog.language)
            .put("revision", catalog.revision)
            .put("books", catalog.books.size)
            .put("authors", catalog.authors.size)
            .put("levels", levels)
            .put("picks", JSONArray(catalog.books.filter { it.isPick }.map { it.id }))
            .put("downloads", downloads)
    }
}
