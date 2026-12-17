package io.github.wilsonnet.droidsentenceminer.library

import okhttp3.OkHttpClient
import java.io.File
import java.io.IOException

/**
 * A public-domain book source (Aozora Bunko, Project Gutenberg, Wikisource). Generic sources
 * live in `library/sources/`; a source only one language uses lives in that language's package.
 */
interface LibrarySource {
    /** Stable id, stored in catalogs and on downloaded books. */
    val id: String

    /** The source's name as shown ("青空文庫", "Project Gutenberg"). */
    val name: String

    /** Its home page, for the credit line. */
    val homepage: String

    /** Searches the whole source in [language]; throws [IOException] when it can't be reached. */
    suspend fun search(env: LibraryEnv, query: String, language: String): List<SourceHit>

    /**
     * Downloads [ref] as an EPUB into a new file under [LibraryEnv.cacheDir] (converting it when
     * the source has no EPUB) and returns it; [onProgress] gets 0..1, or null while the size is
     * unknown. Throws [IOException] on failure.
     */
    suspend fun fetchEpub(env: LibraryEnv, ref: SourceRef, onProgress: (Float?) -> Unit): File

    /** The page to see [ref] at the source, null when there is none. */
    fun pageOf(ref: SourceRef): String? = null
}

/**
 * Where a source may work: the shared HTTP client and the app's folders.
 *
 * @property http the HTTP client.
 * @property cacheDir scratch space for downloads.
 * @property filesDir durable app storage (search indexes).
 * @property readAsset reads an app asset (conversion tables).
 */
data class LibraryEnv(
    val http: OkHttpClient,
    val cacheDir: File,
    val filesDir: File,
    val readAsset: (String) -> ByteArray,
)

/**
 * A book at a source.
 *
 * @property source the [LibrarySource.id].
 * @property sourceId its id there.
 * @property title the title.
 * @property author the author, as the source writes it.
 * @property language the study language's code.
 * @property url a direct link, when the source needs one.
 */
data class SourceRef(
    val source: String,
    val sourceId: String,
    val title: String,
    val author: String,
    val language: String,
    val url: String? = null,
) {
    /** The download key, stored on the imported book. */
    val key: String get() = "$source:$sourceId"

    /** Builds references from curated books. */
    companion object {
        /** The reference of a curated [book] by [author]. */
        fun from(book: CatalogBook, author: CatalogAuthor?, language: String): SourceRef {
            val name = author?.name.orEmpty()
            return SourceRef(
                source = book.source,
                sourceId = book.sourceId,
                title = book.title,
                author = name,
                language = language,
                url = book.url,
            )
        }
    }
}

/**
 * One search result.
 *
 * @property ref the book.
 * @property note a short remark ("Translation", "旧仮名"), null when there is none.
 */
data class SourceHit(val ref: SourceRef, val note: String? = null)
