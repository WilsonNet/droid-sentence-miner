package io.github.wilsonnet.droidsentenceminer.book

import io.github.wilsonnet.droidsentenceminer.ocr.OcrLine

/**
 * Paragraphs of a horizontal page from an engine that only gives lines (PaddleOCR): a line joins the
 * paragraph above it when it starts within about a line height and shares its column.
 */
internal object PageLines {
    private const val MAX_GAP = 1.1

    /** [lines] as paragraphs, top to bottom. */
    fun paragraphs(lines: List<OcrLine>): List<List<OcrLine>> {
        val paragraphs = mutableListOf<MutableList<OcrLine>>()
        for (line in lines.sortedWith(compareBy({ it.box.top }, { it.box.left }))) {
            val above = paragraphs.firstOrNull { continues(above = it.last(), line = line) }
            if (above == null) paragraphs += mutableListOf(line) else above += line
        }
        return paragraphs
    }

    private fun continues(above: OcrLine, line: OcrLine): Boolean {
        val gap = line.box.top - above.box.bottom
        val height = minOf(a = above.box.height, b = line.box.height)
        val isBelow = gap < height * MAX_GAP && line.box.top > above.box.top + height / 2
        val isSameColumn = line.box.left < above.box.right && above.box.left < line.box.right
        return isBelow && isSameColumn
    }
}
