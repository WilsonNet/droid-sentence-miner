package io.github.wilsonnet.droidsentenceminer.library

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * One study language's curated Public Library, as `tools/library/build_catalog.py` writes it
 * (`assets/library/<code>.json`, refreshed from the project site).
 *
 * @property version the schema version; a catalog of an unknown version is ignored.
 * @property revision the build date (`yyyyMMdd`); a higher revision replaces a lower one.
 * @property language the study language's code.
 * @property authors every author with at least one book.
 * @property books the curated books, originals in [language] only.
 */
@Serializable
class LibraryCatalog(
    val version: Int,
    val revision: String,
    val language: String,
    val authors: List<CatalogAuthor>,
    val books: List<CatalogBook>,
) {
    /** The author [id], null when the catalog has none. */
    fun author(id: String): CatalogAuthor? = authors.firstOrNull { it.id == id }

    /** The books of level [level], shortest first. */
    fun level(level: Int): List<CatalogBook> = books.filter { it.level == level }.sortedBy { it.metrics.length }

    /** [authorId]'s books, easiest first. */
    fun worksOf(authorId: String): List<CatalogBook> {
        val works = books.filter { it.author == authorId }
        return works.sortedWith(compareBy<CatalogBook> { it.level }.thenBy { it.metrics.length })
    }

    /** Supported schema version. */
    companion object {
        /** The catalog schema this app reads. */
        const val SCHEMA = 1
    }
}

/**
 * A curated author.
 *
 * @property id stable key.
 * @property name the name as written in the study language.
 * @property reading the name's reading (Japanese kana), when the script needs one.
 * @property latin the name in Latin letters, for languages written in another script.
 * @property born year of birth.
 * @property died year of death.
 * @property isMaster one of the language's masters, shown first.
 * @property bio a short biography in the study language.
 * @property bioEn the same in English, null when the study language is English.
 */
@Serializable
data class CatalogAuthor(
    val id: String,
    val name: String,
    val reading: String? = null,
    val latin: String? = null,
    val born: Int,
    val died: Int,
    @SerialName("master") val isMaster: Boolean = false,
    val bio: String,
    val bioEn: String? = null,
)

/**
 * A curated book.
 *
 * @property id stable key.
 * @property title the original title.
 * @property reading the title's reading (Japanese kana).
 * @property latin an English title or romanization, for other scripts.
 * @property author the [CatalogAuthor.id].
 * @property genre a [BookGenre] id.
 * @property level difficulty, 1 (starter) to 5 (expert).
 * @property isPick an editor's pick, shown as the pick of the day.
 * @property summary a short summary in the study language.
 * @property summaryEn the same in English, null when the study language is English.
 * @property source the [LibrarySource.id] the book downloads from.
 * @property sourceId the book's id at that source (Aozora work id, Gutenberg number, Wikisource page).
 * @property url a direct link when the source needs one (Aozora XHTML, ws-export EPUB).
 * @property metrics what the catalog tool measured in the text.
 */
@Serializable
data class CatalogBook(
    val id: String,
    val title: String,
    val reading: String? = null,
    val latin: String? = null,
    val author: String,
    val genre: String,
    val level: Int,
    @SerialName("pick") val isPick: Boolean = false,
    val summary: String,
    val summaryEn: String? = null,
    val source: String,
    val sourceId: String,
    val url: String? = null,
    val metrics: BookMetrics,
) {
    /** The download key, also stored on the imported book. */
    val key: String get() = "$source:$sourceId"
}

/**
 * Numbers measured in a book's text (`build_catalog.py`).
 *
 * @property words word count (spaced languages).
 * @property chars character count without spaces (Japanese).
 * @property sentenceLength mean words (or characters) per sentence.
 * @property coverage share of words among the language's 3,000 most common.
 * @property kanjiShare share of characters that are kanji.
 * @property hardKanjiShare share of kanji beyond JLPT N3.
 * @property isOldKana written in historical kana orthography (旧仮名遣い).
 */
@Serializable
data class BookMetrics(
    val words: Int? = null,
    val chars: Int? = null,
    val sentenceLength: Double = 0.0,
    val coverage: Double? = null,
    val kanjiShare: Double? = null,
    val hardKanjiShare: Double? = null,
    @SerialName("oldKana") val isOldKana: Boolean = false,
) {
    /** Words or characters, whichever the language counts. */
    val length: Int get() = words ?: chars ?: 0
}
