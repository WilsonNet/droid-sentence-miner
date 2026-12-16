package io.github.wilsonnet.droidsentenceminer.ebook

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EpubPackageTest {
    private val container =
        listOf(
            """<?xml version="1.0"?>""",
            """<container version="1.0" xmlns="urn:oasis:names:tc:opendocument:xmlns:container">""",
            """<rootfiles><rootfile full-path="OEBPS/content.opf" media-type="application/oebps-package+xml"/></rootfiles>""",
            "</container>",
        ).joinToString("\n")

    private val epub3Opf =
        listOf(
            """<?xml version="1.0" encoding="UTF-8"?>""",
            """<package xmlns="http://www.idpf.org/2007/opf" version="3.0" unique-identifier="uid">""",
            """<metadata xmlns:dc="http://purl.org/dc/elements/1.1/">""",
            "<dc:title>走れメロス</dc:title><dc:creator>太宰治</dc:creator><dc:language>ja</dc:language>",
            "</metadata><manifest>",
            """<item id="nav" href="nav.xhtml" media-type="application/xhtml+xml" properties="nav"/>""",
            """<item id="img" href="images/cover%20art.jpg" media-type="image/jpeg" properties="cover-image"/>""",
            """<item id="c1" href="text/ch1.xhtml" media-type="application/xhtml+xml"/>""",
            """<item id="c2" href="text/ch2.xhtml" media-type="application/xhtml+xml"/>""",
            """</manifest><spine page-progression-direction="rtl"><itemref idref="c1"/><itemref idref="c2"/></spine>""",
            "</package>",
        ).joinToString("\n")

    // Entities a strict XML parser refuses, a landmarks nav after the toc, nested levels.
    private val nav =
        listOf(
            """<html xmlns="http://www.w3.org/1999/xhtml" xmlns:epub="http://www.idpf.org/2007/ops"><body>""",
            """<nav epub:type="toc"><h1>目次</h1><ol>""",
            """<li><a href="text/ch1.xhtml">第一章&nbsp;<span>出発</span></a>""",
            """<ol><li><a href="text/ch1.xhtml#s2">その二</a></li></ol></li>""",
            """<li><a href="text/ch2.xhtml">第二章</a></li></ol></nav>""",
            """<nav epub:type="landmarks"><ol><li><a href="text/ch2.xhtml">本文</a></li></ol></nav>""",
            "</body></html>",
        ).joinToString("\n")

    @Test
    fun `reads an EPUB 3 package with its nav table of contents`() {
        val files =
            mapOf("META-INF/container.xml" to container, "OEBPS/content.opf" to epub3Opf, "OEBPS/nav.xhtml" to nav)
        val book = EpubPackage.parse(fallbackTitle = "file") { files[it]?.toByteArray() }

        assertEquals("走れメロス", book.title)
        assertEquals("太宰治", book.author)
        assertEquals("ja", book.language)
        assertEquals(listOf("OEBPS/text/ch1.xhtml", "OEBPS/text/ch2.xhtml"), book.spine)
        assertEquals("OEBPS/images/cover art.jpg", book.coverPath)
        assertTrue(book.isRightToLeft)
        val expected =
            listOf(
                TocEntry(title = "第一章 出発", href = "OEBPS/text/ch1.xhtml", depth = 0),
                TocEntry(title = "その二", href = "OEBPS/text/ch1.xhtml#s2", depth = 1),
                TocEntry(title = "第二章", href = "OEBPS/text/ch2.xhtml", depth = 0),
            )
        assertEquals(expected, book.toc)
    }

    @Test
    fun `reads an EPUB 2 package with an NCX and a cover meta`() {
        val opf =
            listOf(
                """<?xml version="1.0"?><!DOCTYPE package>""",
                """<package xmlns="http://www.idpf.org/2007/opf" version="2.0">""",
                """<metadata xmlns:dc="http://purl.org/dc/elements/1.1/"><dc:title>Alice</dc:title>""",
                """<meta name="cover" content="pic"/></metadata><manifest>""",
                """<item id="ncx" href="toc.ncx" media-type="application/x-dtbncx+xml"/>""",
                """<item id="pic" href="a.jpg" media-type="image/jpeg"/>""",
                """<item id="c1" href="c1.html" media-type="application/xhtml+xml"/>""",
                """</manifest><spine toc="ncx"><itemref idref="c1"/></spine></package>""",
            ).joinToString("\n")
        val ncx =
            listOf(
                """<ncx xmlns="http://www.daisy.org/z3986/2005/ncx/"><navMap>""",
                """<navPoint id="a"><navLabel><text>Chapter I</text></navLabel><content src="c1.html"/>""",
                """<navPoint id="b"><navLabel><text>Part 2</text></navLabel><content src="c1.html#p2"/></navPoint>""",
                "</navPoint></navMap></ncx>",
            ).joinToString("\n")
        val files = mapOf("META-INF/container.xml" to container, "OEBPS/content.opf" to opf, "OEBPS/toc.ncx" to ncx)
        val book = EpubPackage.parse(fallbackTitle = "file") { files[it]?.toByteArray() }

        assertEquals("Alice", book.title)
        assertEquals("", book.author)
        assertEquals("OEBPS/a.jpg", book.coverPath)
        assertEquals(false, book.isRightToLeft)
        val expected =
            listOf(
                TocEntry(title = "Chapter I", href = "OEBPS/c1.html", depth = 0),
                TocEntry(title = "Part 2", href = "OEBPS/c1.html#p2", depth = 1),
            )
        assertEquals(expected, book.toc)
    }

    @Test
    fun `reads a calibre HTMLZ without a spine`() {
        val opf =
            listOf(
                """<package xmlns="http://www.idpf.org/2007/opf" version="2.0">""",
                """<metadata xmlns:dc="http://purl.org/dc/elements/1.1/"></metadata><manifest/><spine/></package>""",
            ).joinToString("\n")
        val files = mapOf("metadata.opf" to opf, "index.html" to "<html><body>本</body></html>")
        val book = EpubPackage.parse(fallbackTitle = "book") { files[it]?.toByteArray() }

        assertEquals("book", book.title)
        assertEquals(listOf("index.html"), book.spine)
        assertNull(book.coverPath)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `refuses an archive that is not a book`() {
        EpubPackage.parse(fallbackTitle = "x") { null }
    }

    @Test
    fun `resolves relative and encoded paths`() {
        assertEquals("OEBPS/images/a b.png", EpubPackage.resolve(base = "OEBPS/text/c.xhtml", href = "../images/a%20b.png"))
        assertEquals("OEBPS/text/d.xhtml", EpubPackage.resolve(base = "OEBPS/text/c.xhtml", href = "./d.xhtml"))
        assertEquals("root.css", EpubPackage.resolve(base = "OEBPS/text/c.xhtml", href = "/root.css"))
        assertEquals("a+b.xhtml", EpubPackage.resolve(base = "c.opf", href = "a+b.xhtml"))
    }
}
