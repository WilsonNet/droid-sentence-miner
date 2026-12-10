package io.github.wilsonnet.droidsentenceminer.manga

import io.github.wilsonnet.droidsentenceminer.lang.fr.FrenchLanguage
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
}
