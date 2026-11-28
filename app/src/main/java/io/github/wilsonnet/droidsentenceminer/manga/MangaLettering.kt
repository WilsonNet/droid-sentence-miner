package io.github.wilsonnet.droidsentenceminer.manga

import kotlin.math.max
import kotlin.math.min

/** Typeface of re-lettered text in the reader's Paper and Ink overlays. */
enum class MangaLetteringFont(
    /** Persistent preference identifier. */
    val id: String,
    /** Human-readable label. */
    val label: String,
) {
    /** Mincho kana with Gothic kanji, the mix printed manga is lettered in. */
    MANGA("manga", "Manga"),

    /** The system Gothic throughout. */
    GOTHIC("gothic", "Gothic"),
    ;

    /** Lookup helpers. */
    companion object {
        /** Resolves [id] or defaults to [MANGA]. */
        fun fromId(id: String?): MangaLetteringFont = entries.firstOrNull { it.id == id } ?: MANGA
    }
}

/** Stroke weight of re-lettered text. */
enum class MangaLetteringWeight(
    /** Persistent preference identifier. */
    val id: String,
    /** Human-readable label. */
    val label: String,
    /** CSS-style font weight (100–900). */
    val weight: Int,
) {
    /** Medium strokes. */
    REGULAR("regular", "Regular", weight = 500),

    /** The weight speech-bubble lettering is usually printed in. */
    BOLD("bold", "Bold", weight = 700),

    /** Extra-bold, for small text on phones and faint scans. */
    HEAVY("heavy", "Heavy", weight = 800),
    ;

    /** Lookup helpers. */
    companion object {
        /** Resolves [id] or defaults to [BOLD]. */
        fun fromId(id: String?): MangaLetteringWeight = entries.firstOrNull { it.id == id } ?: BOLD
    }
}

/**
 * How the Paper and Ink overlays letter text.
 *
 * @property font typeface
 * @property weight stroke weight
 * @property sizePercent size relative to the page's own lettering (the patch grows past the
 *   bubble when the text needs it)
 * @property isTextured paper grain on the patch and ink grain in the letters
 */
data class MangaLetteringStyle(
    val font: MangaLetteringFont = MangaLetteringFont.MANGA,
    val weight: MangaLetteringWeight = MangaLetteringWeight.BOLD,
    val sizePercent: Int = DEFAULT_SIZE_PERCENT,
    val isTextured: Boolean = true,
) {
    /** Size limits. */
    companion object {
        /** Same size as the page's lettering. */
        const val DEFAULT_SIZE_PERCENT = 100

        /** Smallest size setting. */
        const val MIN_SIZE_PERCENT = 70

        /** Largest size setting. */
        const val MAX_SIZE_PERCENT = 160
    }
}

/**
 * Where each character of a block goes when it is re-lettered, in page pixels.
 *
 * Vertical blocks set columns right to left, top-aligned, one em per character, with a pair of
 * half-width marks or digits (!!, !?, 12) side by side in one cell (tate-chū-yoko). Horizontal
 * blocks set centered rows. The text is fitted to the bubble, never larger than the page's own
 * lettering ([MangaBlock.fontSize]), then scaled by the size setting; the patch is the bubble's box
 * grown to hold the text.
 */
object MangaLettering {
    private const val COLUMN_GAP = 0.2f
    private const val ROW_GAP = 0.3f
    private const val FILL = 0.9f
    private const val SOURCE_EM = 0.95f
    private const val NARROW_ADVANCE = 0.56f
    private const val PATCH_MARGIN = 0.3f
    private const val PATCH_COVER = 0.12f
    private const val PERCENT = 100f
    private const val PAIR = 2
    private const val FIRST_WIDE = 0x2E80
    private val pairable = "!?！？0123456789０１２３４５６７８９".toSet()

    /**
     * One character's cell.
     *
     * @property index position in [MangaBlock.text]
     * @property box the cell in page pixels
     */
    data class Cell(val index: Int, val box: Box)

    /**
     * A rectangle in page pixels.
     *
     * @property left left edge
     * @property top top edge
     * @property right right edge
     * @property bottom bottom edge
     */
    data class Box(val left: Float, val top: Float, val right: Float, val bottom: Float) {
        /** Width. */
        val width: Float get() = right - left

        /** Height. */
        val height: Float get() = bottom - top
    }

    /**
     * A laid-out block.
     *
     * @property patch the backing patch
     * @property em font size in page pixels
     * @property cells one cell per drawn character, in text order
     */
    data class Layout(val patch: Box, val em: Float, val cells: List<Cell>)

    // A run of characters sharing one cell along the column/row, [advance] in ems.
    private data class Unit(val indices: List<Int>, val advance: Float)

    /** Lays out [block] at [sizePercent] (100 = the page's own lettering size). */
    fun layout(block: MangaBlock, sizePercent: Int = MangaLetteringStyle.DEFAULT_SIZE_PERCENT): Layout {
        val runs = lineRuns(block)
        val lines =
            runs.map { run ->
                if (block.isVertical) verticalUnits(block.text, run) else horizontalUnits(block.text, run)
            }
        val count = lines.size.coerceAtLeast(1)
        val lengths = lines.map { line -> line.sumOf { it.advance.toDouble() }.toFloat() }
        val longest = (lengths.maxOrNull() ?: 1f).coerceAtLeast(1f)
        val gap = if (block.isVertical) COLUMN_GAP else ROW_GAP
        val across = count + (count - 1) * gap
        val box = block.box
        val unitsW = if (block.isVertical) across else longest
        val unitsH = if (block.isVertical) longest else across
        val fit = min(a = box.width * FILL / unitsW, b = box.height * FILL / unitsH)
        val base = if (block.fontSize > 0f) min(a = fit, b = block.fontSize * SOURCE_EM) else fit
        val em = base * sizePercent / PERCENT
        val cx = (box.left + box.right) / 2f
        val cy = (box.top + box.bottom) / 2f
        val textW = unitsW * em
        val textH = unitsH * em
        val cells =
            if (block.isVertical) {
                verticalCells(lines = lines, em = em, right = cx + textW / 2f, top = cy - textH / 2f)
            } else {
                horizontalCells(lines = lines, em = em, cx = cx, top = cy - textH / 2f)
            }
        val cover = em * PATCH_COVER
        val margin = em * PATCH_MARGIN
        val patch =
            Box(
                left = min(a = box.left - cover, b = cx - textW / 2f - margin),
                top = min(a = box.top - cover, b = cy - textH / 2f - margin),
                right = max(a = box.right + cover, b = cx + textW / 2f + margin),
                bottom = max(a = box.bottom + cover, b = cy + textH / 2f + margin),
            )
        return Layout(patch = patch, em = em, cells = cells)
    }

    /**
     * [block] with its glyph boxes moved onto the re-lettered cells, so taps and highlights land on
     * the drawn letters. Characters without a cell (spaces between lines) share the previous one.
     */
    fun relettered(block: MangaBlock, layout: Layout): MangaBlock {
        val byIndex = layout.cells.associateBy { it.index }
        var last = layout.cells.firstOrNull()?.box ?: return block
        val glyphs =
            block.text.indices.map { i ->
                val box = byIndex[i]?.box ?: last
                last = box
                BoundingBoxDto(left = box.left.toInt(), top = box.top.toInt(), right = box.right.toInt(), bottom = box.bottom.toInt())
            }
        return block.copy(glyphs = glyphs)
    }

    /**
     * The form a character is drawn in vertically: half-width marks lean or sit on the baseline;
     * their full-width forms stand centred in the cell (and in the half cells of a !! pair).
     */
    fun uprightForm(c: Char): Char {
        val form =
            when (c) {
                '!' -> '！'
                '?' -> '？'
                else -> c
            }
        return form
    }

    // Each line's character index range in the block's text; lines OCR joined with spaces or
    // breaks are found in order, anything else is one line.
    private fun lineRuns(block: MangaBlock): List<IntRange> {
        val text = block.text
        val runs = ArrayList<IntRange>()
        var at = 0
        for (line in block.lines) {
            val start = text.indexOf(string = line, startIndex = at)
            if (start < 0 || line.isEmpty()) return listOf(text.indices)
            runs += start until start + line.length
            at = start + line.length
        }
        return if (runs.isEmpty()) listOf(text.indices) else runs
    }

    private fun verticalUnits(text: String, run: IntRange): List<Unit> {
        val units = ArrayList<Unit>()
        var i = run.first
        while (i <= run.last) {
            val pairEnd = i + PAIR - 1
            val isPair =
                pairEnd <= run.last &&
                    text[i] in pairable &&
                    text[pairEnd] in pairable &&
                    (pairEnd + 1 > run.last || text[pairEnd + 1] !in pairable) &&
                    (i == run.first || text[i - 1] !in pairable)
            val size = if (isPair) PAIR else 1
            units += Unit(indices = (i until i + size).toList(), advance = 1f)
            i += size
        }
        return units
    }

    private fun horizontalUnits(text: String, run: IntRange): List<Unit> =
        run.map { i -> Unit(indices = listOf(i), advance = if (text[i].code >= FIRST_WIDE) 1f else NARROW_ADVANCE) }

    private fun verticalCells(lines: List<List<Unit>>, em: Float, right: Float, top: Float): List<Cell> {
        val cells = ArrayList<Cell>()
        lines.forEachIndexed { column, units ->
            val colRight = right - column * (1f + COLUMN_GAP) * em
            var y = top
            for (unit in units) {
                val share = em / unit.indices.size
                unit.indices.forEachIndexed { k, index ->
                    val left = colRight - em + k * share
                    cells += Cell(index = index, box = Box(left = left, top = y, right = left + share, bottom = y + em))
                }
                y += em
            }
        }
        return cells
    }

    private fun horizontalCells(lines: List<List<Unit>>, em: Float, cx: Float, top: Float): List<Cell> {
        val cells = ArrayList<Cell>()
        lines.forEachIndexed { row, units ->
            val rowTop = top + row * (1f + ROW_GAP) * em
            var x = cx - units.sumOf { it.advance.toDouble() }.toFloat() * em / 2f
            for (unit in units) {
                val w = unit.advance * em
                cells += Cell(index = unit.indices.first(), box = Box(left = x, top = rowTop, right = x + w, bottom = rowTop + em))
                x += w
            }
        }
        return cells
    }
}
