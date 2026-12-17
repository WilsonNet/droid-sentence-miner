package io.github.wilsonnet.droidsentenceminer.lang.ja

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class AozoraTest {
    private val gaiji = AozoraEpub.parseGaiji(File("src/main/assets/library/jisx0213.tsv").readText())

    private val page =
        listOf(
            """<?xml version="1.0" encoding="Shift_JIS"?>""",
            """<html><body><div class="metadata"><h1 class="title">羅生門</h1></div>""",
            """<div class="main_text"><br />""",
            """<h3 class="o-midashi"><a class="midashi_anchor" id="midashi10">一</a></h3>""",
            """ある日の<ruby><rb>暮方</rb><rp>（</rp><rt>くれがた</rt><rp>）</rp></ruby>の事である。""",
            """<img src="../../../gaiji/1-84/1-84-77.png" alt="※(「てへん＋劣」、第3水準1-84-77)" class="gaiji" />""",
            """<span class="notes">［＃「劣」に傍点］</span>""",
            """<h3 class="o-midashi"><a class="midashi_anchor" id="midashi20">二</a></h3><div style="margin-left: 3em">下人は</div>""",
            """</div>""",
            """<div class="bibliographical_information">底本：「芥川龍之介全集1」</div>""",
            """<div class="notation_notes"></div></body></html>""",
        ).joinToString("\n")

    @Test
    fun `aozora xhtml becomes vertical chapters with ruby, gaiji and the colophon`() {
        val draft = AozoraEpub(gaiji).convert(bytes = page.toByteArray(charset("windows-31j")), title = "羅生門", author = "芥川竜之介")
        assertTrue(draft.isVertical)
        assertEquals(listOf("一", "二"), draft.chapters.map { it.title })
        val first = draft.chapters[0].body
        assertTrue(first.contains("<rt>くれがた</rt>"))
        assertTrue(first.contains("挘"))
        assertFalse(first.contains("notes"))
        assertFalse(first.contains("midashi_anchor"))
        val last = draft.chapters[1].body
        assertTrue(last.contains("margin-inline-start: 3em"))
        assertTrue(last.contains("底本"))
    }

    @Test
    fun `the index keeps public-domain works, marks translations and searches readings`() {
        val csv =
            listOf(
                "作品ID,作品名,作品名読み,副題,作品著作権フラグ,姓,名,姓読み,名読み,役割フラグ,文字遣い種別,XHTML/HTMLファイルURL",
                "000127,羅生門,らしょうもん,,なし,芥川,竜之介,あくたがわ,りゅうのすけ,著者,新字旧仮名,http://www.aozora.gr.jp/cards/000879/files/127_15260.html",
                "042000,\"Quoted, title\",くおーと,,なし,某,,ぼう,,著者,新字新仮名,http://x/files/1.html",
                "042001,翻訳物,ほんやく,,なし,外国,人,がいこく,じん,著者,新字新仮名,http://x/files/2.html",
                "042001,翻訳物,ほんやく,,なし,訳,者,やく,しゃ,翻訳者,新字新仮名,http://x/files/2.html",
                "042002,著作権あり,ちょさく,,あり,現代,人,げんだい,じん,著者,新字新仮名,http://x/files/3.html",
            ).joinToString("\n")
        val works = AozoraIndex.fromCsv(csv.reader().buffered())
        assertEquals(listOf("127", "42000", "42001"), works.map { it.workId })
        assertEquals("Quoted, title", works[1].title)
        assertTrue(works[2].isTranslation)
        assertEquals("https://www.aozora.gr.jp/cards/000879/files/127_15260.html", works[0].xhtmlUrl)
        assertEquals("127", AozoraIndex.search(works = works, query = "ラショウモン").first().workId)
        assertEquals("127", AozoraIndex.search(works = works, query = "あくたがわ").first().workId)
        val file = File.createTempFile("aozora", ".tsv")
        AozoraIndex.save(works = works, file = file)
        assertEquals(works.map { it.fullTitle }, AozoraIndex.load(file).map { it.fullTitle })
        file.delete()
    }
}
