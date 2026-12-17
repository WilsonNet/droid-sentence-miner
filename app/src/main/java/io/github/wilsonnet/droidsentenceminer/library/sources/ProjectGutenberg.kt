package io.github.wilsonnet.droidsentenceminer.library.sources

import io.github.wilsonnet.droidsentenceminer.library.LibraryEnv
import io.github.wilsonnet.droidsentenceminer.library.LibraryHttp
import io.github.wilsonnet.droidsentenceminer.library.LibrarySource
import io.github.wilsonnet.droidsentenceminer.library.SourceHit
import io.github.wilsonnet.droidsentenceminer.library.SourceRef
import org.w3c.dom.Element
import org.xml.sax.InputSource
import org.xml.sax.SAXException
import java.io.File
import java.io.IOException
import java.io.StringReader
import java.net.URLEncoder
import java.util.UUID
import javax.xml.parsers.DocumentBuilderFactory

/**
 * Project Gutenberg: 75,000+ public-domain books, every one with a generated EPUB. Search uses the
 * site's own OPDS feed (`search.opds/?query=… l.<code>`), which answers in under a second; the
 * EPUB comes from `ebooks/<n>.epub3.images`.
 */
object ProjectGutenberg : LibrarySource {
    override val id = "gutenberg"
    override val name = "Project Gutenberg"
    override val homepage = "https://www.gutenberg.org"

    private const val BASE = "https://www.gutenberg.org"
    private val BOOK_ID = Regex("""/ebooks/(\d+)\.opds$""")
    private val LANGUAGE_SUFFIX = Regex("""\s*\([A-Z][a-z]+\)$""")

    override suspend fun search(env: LibraryEnv, query: String, language: String): List<SourceHit> {
        val terms = URLEncoder.encode("$query l.$language", "UTF-8")
        val feed = LibraryHttp.text(http = env.http, url = "$BASE/ebooks/search.opds/?query=$terms")
        return parseFeed(feed = feed, language = language)
    }

    override suspend fun fetchEpub(env: LibraryEnv, ref: SourceRef, onProgress: (Float?) -> Unit): File {
        val into = File(env.cacheDir, "library/gutenberg-${ref.sourceId}-${UUID.randomUUID()}.epub")
        val urls = listOf("epub3.images", "epub.images", "epub.noimages").map { "$BASE/ebooks/${ref.sourceId}.$it" }
        var failure: IOException? = null
        for (url in urls) {
            try {
                LibraryHttp.download(http = env.http, url = url, into = into, onProgress = onProgress)
                failure = null
                break
            } catch (e: IOException) {
                failure = e
            }
        }
        failure?.let { throw it }
        return into
    }

    override fun pageOf(ref: SourceRef): String = "$BASE/ebooks/${ref.sourceId}"

    /** The books in an OPDS search [feed] (navigation entries such as "sort by" are skipped). */
    internal fun parseFeed(feed: String, language: String): List<SourceHit> {
        val factory = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
        val doc =
            try {
                StringReader(feed).use { reader -> factory.newDocumentBuilder().parse(InputSource(reader)) }
            } catch (e: SAXException) {
                throw IOException("Unreadable answer from Project Gutenberg", e)
            }
        val entries = doc.getElementsByTagNameNS("*", "entry")
        return (0 until entries.length).mapNotNull { index ->
            val entry = entries.item(index) as Element
            val bookId = BOOK_ID.find(childText(entry, "id"))?.run { groupValues[1] }
            bookId?.let { number ->
                val title = childText(entry, "title").replace(LANGUAGE_SUFFIX, "")
                val author = childText(entry, "content")
                SourceHit(
                    ref = SourceRef(source = id, sourceId = number, title = title, author = author, language = language),
                )
            }
        }
    }

    private fun childText(entry: Element, name: String): String {
        val node = entry.getElementsByTagNameNS("*", name).item(0)
        return node?.textContent?.trim().orEmpty()
    }
}
