package io.github.wilsonnet.droidsentenceminer.library

import android.annotation.SuppressLint
import android.content.Context
import io.github.wilsonnet.droidsentenceminer.lang.LanguageModule
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import java.io.IOException
import java.text.Normalizer
import java.time.LocalDate

/**
 * The Public Library: public-domain books in the study language, curated ([CatalogStore]) and
 * searchable at their sources ([LanguageModule.library]), downloaded in one tap ([LibraryDownloads]).
 */
class PublicLibrary private constructor(private val context: Context, io: CoroutineDispatcher = Dispatchers.IO) {
    private val scope = CoroutineScope(SupervisorJob() + io)

    /** The curated catalogs. */
    val catalogs: CatalogStore = CatalogStore(context)

    /** Running downloads. */
    val downloads: LibraryDownloads = LibraryDownloads(context = context, scope = scope)

    /** Downloads curated [book] of [catalog] for [language]. */
    fun get(language: LanguageModule, catalog: LibraryCatalog, book: CatalogBook, onDone: (Long) -> Unit = {}) {
        val source = language.library?.source(book.source) ?: return
        downloads.start(
            source = source,
            ref = SourceRef.from(book = book, author = catalog.author(book.author), language = language.code),
            onDone = onDone,
        )
    }

    /** Downloads [ref] (a search result) from its source. */
    fun get(language: LanguageModule, ref: SourceRef, onDone: (Long) -> Unit = {}) {
        val source = language.library?.source(ref.source) ?: return
        downloads.start(source = source, ref = ref, onDone = onDone)
    }

    /** Searches [source] for [query]; throws [IOException] when it can't be reached. */
    suspend fun search(source: LibrarySource, query: String, language: String): List<SourceHit> =
        source.search(env = LibraryDownloads.envOf(context), query = query, language = language)

    /** Opens the library. */
    companion object {
        private const val PICKS_SALT = 31

        @SuppressLint("StaticFieldLeak") // Holds the application context only.
        @Volatile
        private var instance: PublicLibrary? = null

        /** The process-wide library. */
        fun from(context: Context): PublicLibrary {
            val existing = instance
            return existing ?: synchronized(this) {
                instance ?: PublicLibrary(context.applicationContext).also { instance = it }
            }
        }

        /** Today's pick: one of the catalog's editor's picks, the same all day, a new one tomorrow. */
        fun pickOfTheDay(catalog: LibraryCatalog, day: LocalDate = LocalDate.now()): CatalogBook? {
            val picks = catalog.books.filter { it.isPick }.ifEmpty { catalog.books }
            return if (picks.isEmpty()) null else picks[Math.floorMod(day.toEpochDay() * PICKS_SALT, picks.size.toLong()).toInt()]
        }

        /** Curated books whose title, reading, English title or author matches [query]. */
        fun searchCatalog(catalog: LibraryCatalog, query: String): List<CatalogBook> {
            val q = fold(query)
            return if (q.isEmpty()) {
                emptyList()
            } else {
                catalog.books.filter { book ->
                    val author = catalog.author(book.author)
                    val fields =
                        listOfNotNull(book.title, book.reading, book.latin, author?.name, author?.reading, author?.latin)
                    fields.any { q in fold(it) }
                }
            }
        }

        /** Case, accents and width folded, so "Ecole" finds "École" and "ａ" finds "a". */
        fun fold(text: String): String {
            val decomposed = Normalizer.normalize(text, Normalizer.Form.NFKD)
            return decomposed.filter { Character.getType(it) != Character.NON_SPACING_MARK.toInt() }.lowercase().trim()
        }
    }
}
