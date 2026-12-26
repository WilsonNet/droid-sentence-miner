package io.github.wilsonnet.droidsentenceminer.manga

import io.github.wilsonnet.droidsentenceminer.lang.fr.FrenchLanguage
import io.github.wilsonnet.droidsentenceminer.lang.ko.KoreanLanguage
import io.github.wilsonnet.droidsentenceminer.ocr.BoundingBox
import io.github.wilsonnet.droidsentenceminer.ocr.OcrLine
import org.junit.Assert.assertEquals
import org.junit.Test

class MangaOcrGroupingTest {
    @Test
    fun spacedLanguageKeepsShortWordsButDropsLetterSpecks() {
        // Lens lines from a scanned French comic page (1820x2400): "DE" and "ÇA NE" are under the
        // tiny-box area limit but are words; "A" is a speck in the artwork.
        val lines =
            listOf(
                OcrLine(text = "ÇA NE", box = BoundingBox(left = 913, top = 765, right = 988, bottom = 787)),
                OcrLine(text = "A", box = BoundingBox(left = 488, top = 355, right = 504, bottom = 371)),
                OcrLine(text = "DE", box = BoundingBox(left = 1054, top = 1842, right = 1091, bottom = 1867)),
            )
        val groups =
            MangaOcrGrouping.groupSpeechBubbles(
                rawBlocks = lines.map { listOf(it) },
                usesSpaces = true,
                pageWidth = 1820,
                pageHeight = 2400,
                language = FrenchLanguage,
            )
        val kept = groups.flatten().map { it.text }.toSet()
        assertEquals(setOf("ÇA NE", "DE"), kept)
    }

    @Test
    fun `stacked webtoon bubbles stay apart and rows of one bubble stay together`() {
        val lines =
            listOf(
                OcrLine(text = "저번에 시킨 그거", box = BoundingBox(left = 60, top = 100, right = 460, bottom = 140)),
                OcrLine(text = "재고 없다고", box = BoundingBox(left = 60, top = 145, right = 460, bottom = 185)),
                OcrLine(text = "그럼 주말에 사 오자", box = BoundingBox(left = 80, top = 225, right = 480, bottom = 265)),
                OcrLine(text = "네", box = BoundingBox(left = 500, top = 900, right = 520, bottom = 920)),
            )
        val groups =
            MangaOcrGrouping.groupSpeechBubbles(
                rawBlocks = lines.map { listOf(it) },
                usesSpaces = true,
                pageWidth = 1380,
                pageHeight = 2400,
                language = KoreanLanguage,
            )
        assertEquals(listOf(2, 1, 1), groups.map { it.size })
    }
}
