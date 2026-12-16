package io.github.wilsonnet.droidsentenceminer.ebook

import org.w3c.dom.Element

/** An EPUB's table of contents: the EPUB 3 navigation document, else the EPUB 2 NCX. */
internal object EpubToc {
    private val NAV_TOKEN = Regex("""<(/?)(ol|a|nav)\b([^>]*)>""", RegexOption.IGNORE_CASE)
    private val TOC_NAV = Regex("""type\s*=\s*["'][^"']*\btoc\b""", RegexOption.IGNORE_CASE)
    private const val TAG_NAME = 2
    private const val ATTRIBUTES = 3
    private val HREF = Regex("""href\s*=\s*["']([^"']*)["']""", RegexOption.IGNORE_CASE)

    /** The book's contents, empty when it has none. */
    fun read(manifest: List<ManifestItem>, spineToc: String?, read: (String) -> ByteArray?): List<TocEntry> =
        nav(manifest, read).ifEmpty { ncx(manifest = manifest, spineToc = spineToc, read = read) }

    // The `<nav epub:type="toc">`, read with a tolerant tokenizer: nav files often use HTML entities
    // (&nbsp;) that a strict XML parser refuses.
    private fun nav(manifest: List<ManifestItem>, read: (String) -> ByteArray?): List<TocEntry> {
        val nav = manifest.firstOrNull { "nav" in it.properties }
        val html = nav?.let { read(it.path) }?.toString(Charsets.UTF_8)
        return if (nav == null || html == null) emptyList() else NavTokens(html = html, navPath = nav.path).entries()
    }

    private fun ncx(manifest: List<ManifestItem>, spineToc: String?, read: (String) -> ByteArray?): List<TocEntry> {
        val ncx =
            manifest.firstOrNull { it.id == spineToc }
                ?: manifest.firstOrNull { it.mediaType == "application/x-dtbncx+xml" }
        val bytes = ncx?.let { read(it.path) }
        val doc = bytes?.let { runCatching { EpubPackage.xml(it) }.getOrNull() }
        val navMap = doc?.let { EpubPackage.elements(it, "navMap").firstOrNull() }
        val entries = mutableListOf<TocEntry>()
        if (ncx != null && navMap != null) collectNavPoints(parent = navMap, ncxPath = ncx.path, depth = 0, into = entries)
        return entries
    }

    private fun collectNavPoints(parent: Element, ncxPath: String, depth: Int, into: MutableList<TocEntry>) {
        val children = parent.childNodes
        for (i in 0 until children.length) {
            val point = children.item(i) as? Element
            if (point?.localName == "navPoint") {
                val labelNode = point.getElementsByTagNameNS("*", "text").item(0)
                val label = labelNode?.textContent.orEmpty()
                val content = point.getElementsByTagNameNS("*", "content").item(0) as? Element
                val src = content?.getAttribute("src").orEmpty()
                if (src.isNotEmpty()) {
                    val href = EpubPackage.resolveHref(base = ncxPath, href = src)
                    into.add(TocEntry(title = HtmlText.clean(label), href = href, depth = depth))
                }
                collectNavPoints(parent = point, ncxPath = ncxPath, depth = depth + 1, into = into)
            }
        }
    }

    // Walks `<ol>`/`<a>` tags inside the toc `<nav>`: each `<ol>` opens a level.
    private class NavTokens(private val html: String, private val navPath: String) {
        private val entries = mutableListOf<TocEntry>()
        private var isInToc = false
        private var isDone = false
        private var depth = -1
        private var openLink: Pair<String, Int>? = null

        fun entries(): List<TocEntry> {
            for (match in NAV_TOKEN.findAll(html)) {
                if (isDone) break
                token(match)
            }
            return entries
        }

        private fun token(match: MatchResult) {
            val isClosing = match.groupValues[1] == "/"
            when (match.groupValues[TAG_NAME].lowercase()) {
                "nav" -> {
                    if (!isClosing && TOC_NAV.containsMatchIn(match.groupValues[ATTRIBUTES])) isInToc = true
                    if (isClosing && isInToc) isDone = true
                }

                "ol" -> {
                    if (isInToc) depth += if (isClosing) -1 else 1
                }

                else -> {
                    if (isInToc) link(match = match, isClosing = isClosing)
                }
            }
        }

        // Opens a link on `<a href>`, closes it on `</a>` with the text between them.
        private fun link(match: MatchResult, isClosing: Boolean) {
            val open = openLink
            if (!isClosing) {
                val href = HREF.find(match.groupValues[ATTRIBUTES])?.run { groupValues[1] }
                openLink = href?.let { it to match.range.last + 1 }
            } else if (open != null) {
                val title = HtmlText.clean(html.substring(startIndex = open.second, endIndex = match.range.first))
                val href = EpubPackage.resolveHref(base = navPath, href = open.first)
                if (title.isNotEmpty()) entries.add(TocEntry(title = title, href = href, depth = depth.coerceAtLeast(0)))
                openLink = null
            }
        }
    }
}
