package io.github.wilsonnet.droidsentenceminer.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.Density
import io.github.wilsonnet.droidsentenceminer.R
import io.github.wilsonnet.droidsentenceminer.manga.BoundingBoxDto
import io.github.wilsonnet.droidsentenceminer.manga.MangaBlock
import io.github.wilsonnet.droidsentenceminer.manga.MangaLettering
import io.github.wilsonnet.droidsentenceminer.manga.MangaLetteringFont
import io.github.wilsonnet.droidsentenceminer.manga.MangaLetteringStyle
import kotlin.math.min

/**
 * One block ready to letter.
 *
 * @property block the block, glyph boxes moved onto the drawn letters
 * @property layout where its letters go
 * @property tone its patch and ink colours
 */
@Immutable
internal data class LetteredBlock(val block: MangaBlock, val layout: MangaLettering.Layout, val tone: LetterTone)

/**
 * A page's lettering, aligned with its OCR blocks (null = not lettered).
 *
 * @property items one entry per OCR block
 */
@Immutable
internal data class LetteredPage(val items: List<LetteredBlock?>)

// One measured letter and where it is drawn, in surface pixels.
private data class DrawnGlyph(val layout: TextLayoutResult, val topLeft: Offset, val ink: Color)

// One patch in surface pixels.
private data class DrawnPatch(val rect: Rect, val radius: Float, val feather: Float, val color: Color)

private const val PATCH_RADIUS = 0.3f
private const val FEATHER = 0.09f
private const val RIM_INNER_ALPHA = 0.7f
private const val RIM_OUTER_ALPHA = 0.3f
private const val OFF_PAGE = -100_000

/** Hidden block stand-in that keeps the page's block indices: nothing on the page can hit it. */
internal fun MangaBlock.offPage(): MangaBlock {
    val nowhere = BoundingBoxDto(left = OFF_PAGE, top = OFF_PAGE, right = OFF_PAGE + 1, bottom = OFF_PAGE + 1)
    return copy(box = nowhere, glyphs = emptyList())
}

/**
 * Which tone the page's patches take.
 *
 * @property isNight the Ink overlay: dark patches, light letters
 * @property isPaperWhite the page filter lifts paper to white on screen
 */
internal data class PageTone(val isNight: Boolean, val isPaperWhite: Boolean)

/** Lays out every non-null block of [blocks] and samples its tone (Paper) or uses the night tone (Ink). */
internal fun letterPage(
    blocks: List<MangaBlock?>,
    bitmap: Bitmap,
    coords: PageCoords,
    style: MangaLetteringStyle,
    pageTone: PageTone,
): LetteredPage {
    val items =
        blocks.map { block ->
            if (block != null && block.text.isNotEmpty()) {
                val layout = MangaLettering.layout(block = block, sizePercent = style.sizePercent)
                val tone =
                    if (pageTone.isNight) {
                        LetterTone(patch = MangaLetteringPaint.NIGHT_PATCH, ink = MangaLetteringPaint.NIGHT_INK)
                    } else {
                        MangaLetteringPaint.toneAround(
                            bitmap = bitmap,
                            patch = layout.patch,
                            scale = coords.ocrToBmpX to coords.ocrToBmpY,
                            isPaperWhite = pageTone.isPaperWhite,
                        )
                    }
                LetteredBlock(block = MangaLettering.relettered(block = block, layout = layout), layout = layout, tone = tone)
            } else {
                null
            }
        }
    return LetteredPage(items)
}

/** The family a [MangaLetteringFont] draws with. */
internal fun letteringFamily(font: MangaLetteringFont): FontFamily {
    val family =
        when (font) {
            MangaLetteringFont.MANGA -> mangaKana
            MangaLetteringFont.GOTHIC -> FontFamily.SansSerif
        }
    return family
}

// Shippori Mincho B1 (OFL), kana and punctuation only: kanji fall back to the system Gothic, the
// mincho-kana / gothic-kanji mix manga is lettered in. 0.2 MB per weight.
private val mangaKana =
    FontFamily(
        Font(R.font.manga_kana_medium, FontWeight.Medium),
        Font(R.font.manga_kana_bold, FontWeight.Bold),
        Font(R.font.manga_kana_extrabold, FontWeight.ExtraBold),
    )

/** Draws [page]'s patches and letters over the artwork. */
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
internal fun LetteringLayer(page: LetteredPage, coords: PageCoords, style: MangaLetteringStyle, modifier: Modifier = Modifier) {
    val measurer = rememberTextMeasurer(cacheSize = 0)
    val density = LocalDensity.current
    val family = letteringFamily(style.font)
    val drawn =
        remember(page, coords, style, density) {
            val measure = GlyphMeasure(measurer = measurer, density = density, family = family, style = style)
            drawOps(page = page, coords = coords, measure = measure)
        }
    val grain = remember(style.isTextured) { if (style.isTextured) tiled(MangaLetteringPaint.paperGrain()) else null }
    val inks = remember(page, style.isTextured) { inkBrushes(page = page, isTextured = style.isTextured) }
    Canvas(modifier) {
        for (patch in drawn.first) drawPatch(patch = patch, grain = grain)
        for (glyph in drawn.second) {
            drawText(textLayoutResult = glyph.layout, brush = inks[glyph.ink] ?: SolidColor(glyph.ink), topLeft = glyph.topLeft)
        }
    }
}

// Every patch and letter of [page] in surface pixels.
private fun drawOps(
    page: LetteredPage,
    coords: PageCoords,
    measure: GlyphMeasure,
): Pair<List<DrawnPatch>, List<DrawnGlyph>> {
    val items = page.items.filterNotNull()
    val patches = items.map { patchOf(item = it, coords = coords) }
    val glyphs = items.flatMap { glyphsOf(item = it, coords = coords, measure = measure) }
    return patches to glyphs
}

// One brush per ink colour on the page.
private fun inkBrushes(page: LetteredPage, isTextured: Boolean): Map<Color, Brush> {
    val inkColors = HashSet<Color>()
    for (item in page.items) if (item != null) inkColors += item.tone.ink
    return inkColors.associateWith { ink ->
        if (isTextured) tiled(MangaLetteringPaint.inkGrain(ink)) else SolidColor(ink)
    }
}

// Measuring state for one page's letters.
private class GlyphMeasure(
    val measurer: TextMeasurer,
    val density: Density,
    val family: FontFamily,
    val style: MangaLetteringStyle,
) {
    private val cache = HashMap<Pair<String, Int>, TextLayoutResult>()

    fun measure(text: String, emPx: Float, isVertical: Boolean): TextLayoutResult {
        val key = text to (emPx * if (isVertical) -1f else 1f).toBits()
        return cache.getOrPut(key) {
            val size = with(density) { emPx.toSp() }
            val textStyle =
                TextStyle(
                    fontFamily = family,
                    fontWeight = FontWeight(style.weight.weight),
                    fontSize = size,
                    lineHeight = size,
                    lineHeightStyle = LineHeightStyle(alignment = LineHeightStyle.Alignment.Center, trim = LineHeightStyle.Trim.Both),
                    fontFeatureSettings = if (isVertical) "vert" else null,
                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                )
            measurer.measure(text = text, style = textStyle, softWrap = false, maxLines = 1)
        }
    }
}

private fun toLocal(box: MangaLettering.Box, coords: PageCoords): Rect {
    val sx = coords.fit * coords.ocrToBmpX
    val sy = coords.fit * coords.ocrToBmpY
    return Rect(
        left = coords.fitOffset.x + box.left * sx,
        top = coords.fitOffset.y + box.top * sy,
        right = coords.fitOffset.x + box.right * sx,
        bottom = coords.fitOffset.y + box.bottom * sy,
    )
}

private fun patchOf(item: LetteredBlock, coords: PageCoords): DrawnPatch {
    val rect = toLocal(box = item.layout.patch, coords = coords)
    val em = item.layout.em * coords.fit * coords.ocrToBmpY
    val radius = min(a = min(a = rect.width, b = rect.height) * PATCH_RADIUS, b = em)
    return DrawnPatch(rect = rect, radius = radius, feather = em * FEATHER, color = item.tone.patch)
}

private fun glyphsOf(item: LetteredBlock, coords: PageCoords, measure: GlyphMeasure): List<DrawnGlyph> {
    val em = item.layout.em * coords.fit * coords.ocrToBmpY
    val text = item.block.text
    return item.layout.cells.map { cell ->
        val rect = toLocal(box = cell.box, coords = coords)
        val glyph = if (item.block.isVertical) MangaLettering.uprightForm(text[cell.index]) else text[cell.index]
        val result = measure.measure(text = glyph.toString(), emPx = em, isVertical = item.block.isVertical)
        val topLeft = Offset(x = rect.center.x - result.size.width / 2f, y = rect.center.y - result.size.height / 2f)
        DrawnGlyph(layout = result, topLeft = topLeft, ink = item.tone.ink)
    }
}

// The patch with a two-step soft rim, so its edge melts into the bubble instead of cutting a box.
// Grain only on the Ink overlay's own patch: a Paper patch takes the bubble's tone to vanish into
// it, and speckle there reads as a grey box.
private fun DrawScope.drawPatch(patch: DrawnPatch, grain: Brush?) {
    val outer = patch.rect.inflate(patch.feather * 2f)
    val inner = patch.rect.inflate(patch.feather)
    drawRoundRect(
        color = patch.color.copy(alpha = RIM_OUTER_ALPHA),
        topLeft = outer.topLeft,
        size = outer.size,
        cornerRadius = CornerRadius(patch.radius + patch.feather * 2f),
    )
    drawRoundRect(
        color = patch.color.copy(alpha = RIM_INNER_ALPHA),
        topLeft = inner.topLeft,
        size = inner.size,
        cornerRadius = CornerRadius(patch.radius + patch.feather),
    )
    drawRoundRect(color = patch.color, topLeft = patch.rect.topLeft, size = patch.rect.size, cornerRadius = CornerRadius(patch.radius))
    if (grain != null && patch.color == MangaLetteringPaint.NIGHT_PATCH) {
        drawRoundRect(brush = grain, topLeft = patch.rect.topLeft, size = patch.rect.size, cornerRadius = CornerRadius(patch.radius))
    }
}

private fun tiled(image: ImageBitmap): Brush {
    val shader = ImageShader(image = image, tileModeX = TileMode.Repeated, tileModeY = TileMode.Repeated)
    return ShaderBrush(shader)
}
