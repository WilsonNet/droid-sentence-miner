package io.github.wilsonnet.droidsentenceminer.ebook

import kotlinx.serialization.Serializable
import org.w3c.dom.Document
import org.w3c.dom.Element
import org.xml.sax.InputSource
import java.io.ByteArrayInputStream
import java.net.URLDecoder
import javax.xml.parsers.DocumentBuilderFactory

/**
 * What the reader needs from an EPUB (or a calibre HTMLZ): metadata, reading order and contents.
 *
 * @property title the book's `dc:title`, or the file name.
 * @property author the first `dc:creator`, empty when the book has none.
 * @property language the `dc:language` code, empty when the book has none.
 * @property spine the reading order: archive paths of the content documents.
 * @property toc the table of contents, in book order.
 * @property coverPath archive path of the cover image, null when there is none.
 * @property isRightToLeft whether the spine's `page-progression-direction` is `rtl` (tategaki books).
 */
data class EpubBook(
    val title: String,
    val author: String,
    val language: String,
    val spine: List<String>,
    val toc: List<TocEntry>,
    val coverPath: String?,
    val isRightToLeft: Boolean,
)

/**
 * One table-of-contents line.
 *
 * @property title what the line says.
 * @property href archive path of its document, with the `#fragment` when it has one.
 * @property depth nesting level, 0 for top-level chapters.
 */
@Serializable
data class TocEntry(val title: String, val href: String, val depth: Int)

/**
 * One `<item>` of the package manifest, its href resolved to an archive path.
 *
 * @property id the item's id.
 * @property path its archive path.
 * @property mediaType its MIME type.
 * @property properties its EPUB 3 properties (`nav`, `cover-image`…).
 */
internal data class ManifestItem(val id: String, val path: String, val mediaType: String, val properties: List<String>)

/** Reads an EPUB's `container.xml` and package document; the table of contents is [EpubToc]'s. */
object EpubPackage {
    private const val CONTAINER = "META-INF/container.xml"
    private const val HTMLZ_OPF = "metadata.opf"
    private const val HTMLZ_INDEX = "index.html"
    private const val COVER = "cover"
    private val DOCTYPE = Regex("""<!DOCTYPE[^>]*>""", RegexOption.IGNORE_CASE)
    private val SPACES = Regex("""\s+""")

    /**
     * Parses the book whose archive files [read] returns (null for a missing file); [fallbackTitle]
     * names a book without metadata. Throws [IllegalArgumentException] when it is not an EPUB/HTMLZ.
     */
    fun parse(fallbackTitle: String, read: (String) -> ByteArray?): EpubBook {
        val container = read(CONTAINER)
        val opfPath =
            if (container != null) {
                rootFile(container)
            } else {
                HTMLZ_OPF.takeIf { read(it) != null }
            }
        requireNotNull(opfPath) { "Not an EPUB: no META-INF/container.xml" }
        val opfBytes = requireNotNull(read(opfPath)) { "Missing package document $opfPath" }
        return packageOf(opfPath = opfPath, opf = xml(opfBytes), fallbackTitle = fallbackTitle, read = read)
    }

    /** Resolves [href] (URL-encoded, maybe with `../`) against the archive path [base] of the file that names it. */
    fun resolve(base: String, href: String): String {
        val escaped = href.replace(oldValue = "+", newValue = "%2B")
        val decoded = runCatching { URLDecoder.decode(escaped, "UTF-8") }.getOrDefault(href)
        val dir = base.substringBeforeLast('/', missingDelimiterValue = "")
        val parts = ArrayDeque<String>()
        if (!decoded.startsWith("/")) parts.addAll(dir.split('/').filter { it.isNotEmpty() })
        for (part in decoded.split('/')) {
            when (part) {
                "", "." -> {
                    // Empty or current-directory segment.
                }

                ".." -> {
                    parts.removeLastOrNull()
                }

                else -> {
                    parts.addLast(part)
                }
            }
        }
        return parts.joinToString("/")
    }

    /** A document path plus its `#fragment`, the fragment kept as written. */
    internal fun resolveHref(base: String, href: String): String {
        val path = href.substringBefore('#')
        val fragment = href.substringAfter('#', missingDelimiterValue = "")
        val resolved = if (path.isEmpty()) base else resolve(base = base, href = path)
        return if (fragment.isEmpty()) resolved else "$resolved#$fragment"
    }

    /** A namespace-aware DOM that never loads a DTD or external entity. */
    internal fun xml(bytes: ByteArray): Document {
        val factory = DocumentBuilderFactory.newInstance()
        factory.isNamespaceAware = true
        factory.isExpandEntityReferences = false
        val builder = factory.newDocumentBuilder()
        builder.setEntityResolver { _, _ -> InputSource(ByteArrayInputStream(ByteArray(0))) }
        val text = bytes.toString(Charsets.UTF_8).removePrefix("\uFEFF").replace(DOCTYPE, "")
        val source = InputSource(ByteArrayInputStream(text.toByteArray(Charsets.UTF_8)))
        source.encoding = "UTF-8"
        return builder.parse(source)
    }

    /** Every element named [name] (any namespace). */
    internal fun elements(doc: Document, name: String): List<Element> {
        val nodes = doc.getElementsByTagNameNS("*", name)
        return (0 until nodes.length).map { nodes.item(it) as Element }
    }

    private fun rootFile(container: ByteArray): String? {
        val rootFiles = elements(xml(container), "rootfile")
        return rootFiles.firstOrNull { it.getAttribute("full-path").isNotEmpty() }?.getAttribute("full-path")
    }

    private fun packageOf(
        opfPath: String,
        opf: Document,
        fallbackTitle: String,
        read: (String) -> ByteArray?,
    ): EpubBook {
        val manifest = manifestOf(opf, opfPath)
        val byId = manifest.associateBy { it.id }
        val spineElement = elements(opf, "spine").firstOrNull()
        val spineIds = elements(opf, "itemref").map { it.getAttribute("idref") }
        val spine = spineIds.mapNotNull { byId[it]?.path }.ifEmpty { listOf(HTMLZ_INDEX).filter { read(it) != null } }
        require(spine.isNotEmpty()) { "The book has no readable pages" }
        return EpubBook(
            title = metadata(opf, "title").ifEmpty { fallbackTitle },
            author = metadata(opf, "creator"),
            language = metadata(opf, "language"),
            spine = spine,
            toc = EpubToc.read(manifest = manifest, spineToc = spineElement?.getAttribute("toc"), read = read),
            coverPath = coverOf(opf, manifest),
            isRightToLeft = spineElement?.getAttribute("page-progression-direction") == "rtl",
        )
    }

    private fun manifestOf(opf: Document, opfPath: String): List<ManifestItem> {
        val items =
            elements(opf, "item").map { item ->
                ManifestItem(
                    id = item.getAttribute("id"),
                    path = resolve(base = opfPath, href = item.getAttribute("href")),
                    mediaType = item.getAttribute("media-type"),
                    properties = item.getAttribute("properties").split(' ').filter { it.isNotEmpty() },
                )
            }
        return items
    }

    private fun metadata(opf: Document, name: String): String {
        val first = elements(opf, name).firstOrNull()?.textContent.orEmpty()
        return first.replace(SPACES, " ").trim()
    }

    // EPUB 3 `properties="cover-image"`, then EPUB 2 `<meta name="cover" content="id">`, then an image named cover.
    private fun coverOf(opf: Document, manifest: List<ManifestItem>): String? {
        val images = manifest.filter { it.mediaType.startsWith("image/") }
        val coverId = elements(opf, "meta").firstOrNull { it.getAttribute("name") == COVER }?.getAttribute("content")
        val item =
            images.firstOrNull { "cover-image" in it.properties }
                ?: images.firstOrNull { it.id == coverId }
                ?: images.firstOrNull {
                    it.id.contains(COVER, ignoreCase = true) || it.path.contains(COVER, ignoreCase = true)
                }
        return item?.path
    }
}
