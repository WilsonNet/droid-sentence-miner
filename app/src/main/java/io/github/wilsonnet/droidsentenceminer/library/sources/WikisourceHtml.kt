package io.github.wilsonnet.droidsentenceminer.library.sources

import java.net.URLDecoder

/**
 * Turns the HTML MediaWiki's parse API renders for a Wikisource page into an EPUB chapter body:
 * the wiki's header, navigation, page numbers, edit links and footnote markers out, links reduced
 * to their text, void tags closed for XHTML. Also finds the work's subpages (chapters) in order.
 */
internal object WikisourceHtml {
    private val DROPPED_CLASSES =
        listOf(
            "ws-noexport", "noprint", "headertemplate", "footertemplate", "mw-cite-backlink", "PageNumber", "pagenum", "reference",
            "toc", "licenseContainer", "licensetpl",
        )

    // Korean pages end in a licence section: its box goes by class, its heading here.
    private val LICENCE_HEADING = Regex("""<h2\b[^>]*>\s*(?:라이선스|저작권)\s*</h2>""")
    private val OPEN_TAG = Regex("""<(div|span|sup|table|p|ul|ol|li)\b[^>]*\bclass="([^"]*)"[^>]*>""")
    private val COMMENT = Regex("""<!--.*?-->""", RegexOption.DOT_MATCHES_ALL)
    private val STYLE = Regex("""<(style|script)\b.*?</\1>""", RegexOption.DOT_MATCHES_ALL)
    private val LINK_TAG = Regex("""<link\b[^>]*>|<meta\b[^>]*>""")
    private val IMAGE = Regex("""<img\b[^>]*>""")
    private val ANCHOR = Regex("""</?a\b[^>]*>""")
    private val VOID = Regex("""<(br|hr)\b([^>]*?)/?>""")
    private val WBR = Regex("""<wbr\s*/?>""")
    private val NBSP = Regex("""&nbsp;""")
    private val ATTR_ID = Regex("""\s(id|about|typeof|data-[\w-]+)="[^"]*"""")
    private val EMPTY_BLOCKS = Regex("""<(p|div|span)\b[^>]*>\s*</\1>""")
    private val WIKI_LINK = Regex("""href="/wiki/([^"#?]+)"""")
    private val TAG = Regex("""<[^>]+>""")
    private val SPACES = Regex("""\s+""")
    private const val FULL_TEXT = "texte entier"

    /** [html] cleaned into a chapter body. */
    fun clean(html: String): String {
        val bare = COMMENT.replace(input = html, replacement = "")
        var text = STYLE.replace(input = bare, replacement = "")
        text = LINK_TAG.replace(input = text, replacement = "")
        text = LICENCE_HEADING.replace(input = dropClasses(text), replacement = "")
        text = IMAGE.replace(input = text, replacement = "")
        text = ANCHOR.replace(input = text, replacement = "")
        text = WBR.replace(input = text, replacement = "")
        text = VOID.replace(input = text) { "<${it.groupValues[1]}/>" }
        text = NBSP.replace(input = text, replacement = "&#160;")
        text = ATTR_ID.replace(input = text, replacement = "")
        repeat(times = 2) { text = EMPTY_BLOCKS.replace(input = text, replacement = "") }
        return text.trim()
    }

    /** Words of running text in [html], to tell a contents page from a chapter. */
    fun words(html: String): Int {
        val text = TAG.replace(input = dropClasses(html), replacement = " ").trim()
        return SPACES.split(text).count { it.isNotEmpty() }
    }

    /**
     * The subpages of [page] that [html] links to, in reading order and without repeats. When
     * one is the whole text ("Texte entier"), only that one.
     */
    fun subpages(html: String, page: String): List<String> {
        val prefix = page.replace(oldChar = ' ', newChar = '_') + "/"
        val links =
            WIKI_LINK
                .findAll(html)
                .map { URLDecoder.decode(it.groupValues[1], "UTF-8") }
                .filter { it.startsWith(prefix) }
                .map { it.replace(oldChar = '_', newChar = ' ') }
                .distinct()
                .toList()
        val whole = links.firstOrNull { it.substringAfterLast('/').lowercase() == FULL_TEXT }
        return whole?.let { listOf(it) } ?: links
    }

    /** A subpage's chapter title: its last path segment. */
    fun chapterTitle(page: String): String = page.substringAfterLast('/')

    // Removes every element whose class list has one of DROPPED_CLASSES, with its whole subtree.
    private fun dropClasses(html: String): String {
        val out = StringBuilder(html.length)
        var from = 0
        while (true) {
            val match = nextDropped(html, from)
            if (match == null) {
                out.append(html, from, html.length)
                break
            }
            out.append(html, from, match.range.first)
            from = endOfElement(html = html, tag = match.groupValues[1], openEnd = match.range.last + 1)
        }
        return out.toString()
    }

    private fun nextDropped(html: String, from: Int): MatchResult? {
        var match = OPEN_TAG.find(html, from)
        while (match != null && !isDropped(match.groupValues[2])) match = match.next()
        return match
    }

    private fun isDropped(classes: String): Boolean = classes.split(' ').any { it in DROPPED_CLASSES }

    // The index just past the tag that closes the element opened right before openEnd.
    private fun endOfElement(html: String, tag: String, openEnd: Int): Int {
        val tags = Regex("""<(/?)$tag\b[^>]*?(/?)>""")
        var depth = 1
        var match = tags.find(html, openEnd)
        var end = html.length
        while (match != null) {
            val isClose = match.groupValues[1] == "/"
            val isSelfClosing = match.groupValues[2] == "/"
            if (isClose) {
                depth--
            } else if (!isSelfClosing) {
                depth++
            }
            if (depth == 0) {
                end = match.range.last + 1
                break
            }
            match = match.next()
        }
        return end
    }
}
