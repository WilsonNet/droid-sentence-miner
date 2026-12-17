package io.github.wilsonnet.droidsentenceminer.library

import java.io.File
import java.util.UUID
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * A book to write as EPUB 3, for sources that only offer text or HTML (Aozora Bunko).
 *
 * @property title the title.
 * @property author the author.
 * @property language the `dc:language` code.
 * @property chapters the content documents, in reading order.
 * @property isVertical vertical writing (`writing-mode: vertical-rl`, right-to-left page order).
 * @property css extra style rules, appended after the base sheet.
 */
data class EpubDraft(
    val title: String,
    val author: String,
    val language: String,
    val chapters: List<EpubChapter>,
    val isVertical: Boolean = false,
    val css: String = "",
)

/**
 * One content document.
 *
 * @property title its line in the table of contents.
 * @property body XHTML body content (well-formed XML, no `<body>` tag).
 */
data class EpubChapter(val title: String, val body: String)

/** Writes [EpubDraft]s as EPUB 3 files the ebook reader imports like any other. */
object EpubWriter {
    private const val OPF = "OEBPS/content.opf"
    private const val NL = "\n"
    private const val XML_DECLARATION = """<?xml version="1.0" encoding="UTF-8"?>"""
    private val BASE_CSS =
        listOf(
            "body { margin: 0 1em; line-height: 1.8; }",
            "ruby rt { font-size: 0.5em; }",
            "h1, h2, h3 { line-height: 1.4; }",
            ".colophon { font-size: 0.85em; margin-top: 3em; }",
            "",
        ).joinToString(separator = NL)
    private const val VERTICAL_CSS = "html { writing-mode: vertical-rl; -webkit-writing-mode: vertical-rl; }"

    private val CONTAINER =
        listOf(
            XML_DECLARATION,
            """<container version="1.0" xmlns="urn:oasis:names:tc:opendocument:xmlns:container">""",
            """  <rootfiles><rootfile full-path="$OPF" media-type="application/oebps-package+xml"/></rootfiles>""",
            "</container>",
        ).joinToString(separator = NL)

    /** Writes [draft] to [into]. */
    fun write(draft: EpubDraft, into: File) {
        into.parentFile?.mkdirs()
        ZipOutputStream(into.outputStream().buffered()).use { zip ->
            storeMimetype(zip)
            zip.text(name = "META-INF/container.xml", text = CONTAINER)
            zip.text(name = OPF, text = opf(draft))
            zip.text(name = "OEBPS/nav.xhtml", text = nav(draft))
            val css = BASE_CSS + (if (draft.isVertical) VERTICAL_CSS + NL else "") + draft.css
            zip.text(name = "OEBPS/style.css", text = css)
            draft.chapters.forEachIndexed { index, chapter ->
                zip.text(name = "OEBPS/${chapterFile(index)}", text = xhtml(draft = draft, title = chapter.title, body = chapter.body))
            }
        }
    }

    /** Escapes text for XML content and attributes. */
    fun escape(text: String): String {
        val amp = text.replace(oldValue = "&", newValue = "&amp;")
        val tags = amp.replace(oldValue = "<", newValue = "&lt;").replace(oldValue = ">", newValue = "&gt;")
        return tags.replace(oldValue = "\"", newValue = "&quot;")
    }

    // The mimetype entry must come first and be stored uncompressed (EPUB OCF).
    private fun storeMimetype(zip: ZipOutputStream) {
        val bytes = "application/epub+zip".toByteArray(Charsets.US_ASCII)
        val crc32 = CRC32()
        crc32.update(bytes)
        val checksum = crc32.value
        val entry =
            ZipEntry("mimetype").apply {
                method = ZipEntry.STORED
                size = bytes.size.toLong()
                compressedSize = bytes.size.toLong()
                crc = checksum
            }
        zip.putNextEntry(entry)
        zip.write(bytes)
        zip.closeEntry()
    }

    private fun ZipOutputStream.text(name: String, text: String) {
        putNextEntry(ZipEntry(name))
        write(text.toByteArray(Charsets.UTF_8))
        closeEntry()
    }

    private fun chapterFile(index: Int): String = "chapter-${index + 1}.xhtml"

    private fun opf(draft: EpubDraft): String {
        val items =
            draft.chapters.indices.joinToString(separator = NL) { index ->
                """    <item id="c${index + 1}" href="${chapterFile(index)}" media-type="application/xhtml+xml"/>"""
            }
        val refs =
            draft.chapters.indices.joinToString(separator = NL) { index ->
                """    <itemref idref="c${index + 1}"/>"""
            }
        val direction = if (draft.isVertical) """ page-progression-direction="rtl"""" else ""
        val lines =
            listOf(
                XML_DECLARATION,
                """<package xmlns="http://www.idpf.org/2007/opf" version="3.0" unique-identifier="uid">""",
                """  <metadata xmlns:dc="http://purl.org/dc/elements/1.1/">""",
                """    <dc:identifier id="uid">urn:uuid:${UUID.randomUUID()}</dc:identifier>""",
                "    <dc:title>${escape(draft.title)}</dc:title>",
                "    <dc:creator>${escape(draft.author)}</dc:creator>",
                "    <dc:language>${escape(draft.language)}</dc:language>",
                """    <meta property="dcterms:modified">2000-01-01T00:00:00Z</meta>""",
                "  </metadata>",
                "  <manifest>",
                """    <item id="nav" href="nav.xhtml" media-type="application/xhtml+xml" properties="nav"/>""",
                """    <item id="css" href="style.css" media-type="text/css"/>""",
                items,
                "  </manifest>",
                "  <spine$direction>",
                refs,
                "  </spine>",
                "</package>",
            )
        return lines.joinToString(separator = NL)
    }

    private fun nav(draft: EpubDraft): String {
        val lines =
            draft.chapters.withIndex().joinToString(separator = NL) { (index, chapter) ->
                """      <li><a href="${chapterFile(index)}">${escape(chapter.title)}</a></li>"""
            }
        val body = listOf("""    <nav epub:type="toc"><ol>""", lines, "    </ol></nav>").joinToString(separator = NL)
        return xhtml(draft = draft, title = draft.title, body = body)
    }

    private fun xhtml(draft: EpubDraft, title: String, body: String): String {
        val lines =
            listOf(
                XML_DECLARATION,
                """<html xmlns="http://www.w3.org/1999/xhtml" xmlns:epub="http://www.idpf.org/2007/ops" """ +
                    """xml:lang="${escape(draft.language)}" lang="${escape(draft.language)}">""",
                """<head><meta charset="UTF-8"/><title>${escape(title)}</title>""",
                """<link rel="stylesheet" type="text/css" href="style.css"/></head>""",
                "<body>",
                body,
                "</body>",
                "</html>",
            )
        return lines.joinToString(separator = NL)
    }
}
