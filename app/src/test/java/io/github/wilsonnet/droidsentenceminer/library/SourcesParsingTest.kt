package io.github.wilsonnet.droidsentenceminer.library

import io.github.wilsonnet.droidsentenceminer.library.sources.ProjectGutenberg
import io.github.wilsonnet.droidsentenceminer.library.sources.Wikisource
import io.github.wilsonnet.droidsentenceminer.library.sources.WikisourceHtml
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SourcesParsingTest {
    @Test
    fun `gutenberg OPDS entries become books without the language suffix`() {
        val feed =
            listOf(
                """<?xml version="1.0" encoding="utf-8"?>""",
                """<feed xmlns="http://www.w3.org/2005/Atom">""",
                """<entry><id>https://www.gutenberg.org/ebooks/search.opds/?sort_order=title</id>""",
                """<title>Sort by title</title></entry>""",
                """<entry><id>https://www.gutenberg.org/ebooks/800.opds</id>""",
                """<title>Le tour du monde en quatre-vingts jours (French)</title>""",
                """<content type="text">Jules Verne</content></entry>""",
                "</feed>",
            ).joinToString("\n")
        val hits = ProjectGutenberg.parseFeed(feed = feed, language = "fr")
        assertEquals(1, hits.size)
        assertEquals("gutenberg:800", hits[0].ref.key)
        assertEquals("Le tour du monde en quatre-vingts jours", hits[0].ref.title)
        assertEquals("Jules Verne", hits[0].ref.author)
    }

    @Test
    fun `wikisource search keeps works and drops their chapters`() {
        val answer = """{"query":{"search":[{"title":"Goldelse"},{"title":"Goldelse/Kapitel 1"},{"title":"Lieutenant Gustl"}]}}"""
        val titles = Wikisource.parseSearch(answer = answer, language = "de").map { it.ref.title }
        assertEquals(listOf("Goldelse", "Lieutenant Gustl"), titles)
    }

    @Test
    fun `wikisource html loses headers, page numbers and links but keeps the text`() {
        val html =
            listOf(
                """<div class="mw-parser-output"><div class="ws-noexport headertemplate"><div>nav <a href="/wiki/X">x</a></div></div>""",
                """<p>Es war <span class="pagenum ws-pagenum">[12]</span>einmal<sup class="reference">[1]</sup>.<br>""",
                """<a href="/wiki/Hund">Hund</a></p><p></p></div>""",
            ).joinToString("")
        val clean = WikisourceHtml.clean(html)
        assertFalse(clean.contains("nav"))
        assertFalse(clean.contains("[12]"))
        assertFalse(clean.contains("[1]"))
        assertFalse(clean.contains("<a "))
        assertTrue(clean.contains("Es war einmal.<br/>"))
        assertTrue(clean.contains("Hund"))
        assertFalse(clean.contains("<p></p>"))
    }

    @Test
    fun `subpages come in reading order, and a whole-text page wins`() {
        val html =
            """<a href="/wiki/Bel-Ami/I">I</a><a href="/wiki/Autre">x</a><a href="/wiki/Bel-Ami/II">II</a><a href="/wiki/Bel-Ami/I">I</a>"""
        assertEquals(listOf("Bel-Ami/I", "Bel-Ami/II"), WikisourceHtml.subpages(html = html, page = "Bel-Ami"))
        val whole = html + """<a href="/wiki/Bel-Ami/Texte_entier">tout</a>"""
        assertEquals(listOf("Bel-Ami/Texte entier"), WikisourceHtml.subpages(html = whole, page = "Bel-Ami"))
        assertEquals(
            listOf("Die Waffen nieder!/Erstes Buch"),
            WikisourceHtml.subpages(html = """<a href="/wiki/Die_Waffen_nieder%21/Erstes_Buch">1</a>""", page = "Die Waffen nieder!"),
        )
    }

    @Test
    fun `wikisource licence boxes and contents lists are dropped`() {
        val html =
            """<div class="toc"><ul><li>1장</li></ul></div><p>소년은 개울가에서</p>""" +
                """<h2>라이선스</h2><div class="licenseContainer"><p>이 저작물은 퍼블릭 도메인입니다</p></div>"""
        val clean = WikisourceHtml.clean(html)
        assertTrue(clean.contains("소년은 개울가에서"))
        assertFalse(clean.contains("1장"))
        assertFalse(clean.contains("퍼블릭"))
        assertFalse(clean.contains("라이선스"))
    }
}
