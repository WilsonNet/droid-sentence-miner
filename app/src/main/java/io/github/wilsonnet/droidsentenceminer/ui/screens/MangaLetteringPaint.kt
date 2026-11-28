package io.github.wilsonnet.droidsentenceminer.ui.screens

import android.graphics.Bitmap
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.createBitmap
import androidx.core.graphics.get
import io.github.wilsonnet.droidsentenceminer.manga.MangaLettering
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * Colours of one re-lettered block.
 *
 * @property patch the patch's fill
 * @property ink the letters
 */
@Immutable
internal data class LetterTone(val patch: Color, val ink: Color)

/**
 * Paper and ink for the Paper and Ink overlays, and the grain that keeps a patch from looking
 * pasted on: Paper takes each bubble's own tone (sampled just outside the text), so a patch on a
 * white bubble disappears into it, a yellowed scan stays yellowed and a black flashback bubble gets
 * light letters.
 */
internal object MangaLetteringPaint {
    /** Letters on Paper, a warm near-black like printed ink. */
    val PRINT_INK = Color(0xFF1B1A18)

    /** Ink overlay patch. */
    val NIGHT_PATCH = Color(0xFF1C1B19)

    /** Ink overlay letters, the paper tone. */
    val NIGHT_INK = Color(0xFFECE7DC)

    /** Fallback paper. */
    val PAPER = Color(0xFFFBF9F4)

    private const val SAMPLES_PER_SIDE = 12
    private const val BRIGHT_QUANTILE = 0.85f
    private const val BRIGHT_BAND = 0.06f
    private const val LIGHT_PAPER = 0.55f
    private const val DARK_PAPER = 0.25f
    private const val LIGHT_SHARE = 0.35f
    private const val DARK_SHARE = 0.5f
    private const val NEUTRAL_SPREAD = 0.08f
    private const val RING = 0.18f
    private const val GRAIN_SIZE = 128
    private const val GRAIN_SEED = 7
    private const val BLUR_PASSES = 2
    private const val PAPER_GRAIN_ALPHA = 22
    private const val INK_SPREAD = 0.16f
    private const val SIDES = 4
    private const val ALPHA_SHIFT = 24
    private const val WHITE_RGB = 0xFFFFFF

    /**
     * The tone a block's patch and letters take, from [bitmap] around [patch] (page pixels, scaled
     * by [toBitmapX] / [toBitmapY]). The ring just outside the text is mostly bubble, so a bubble
     * counts as light when enough of it is light (outline, tones and art reach in), and its paper
     * is the mean of the brightest samples. [isPaperWhite]: the page filter lifts paper to white,
     * so a near-neutral light paper is drawn white to match the page on screen.
     */
    fun toneAround(
        bitmap: Bitmap,
        patch: MangaLettering.Box,
        scale: Pair<Float, Float>,
        isPaperWhite: Boolean,
    ): LetterTone {
        val colors = ringSamples(bitmap = bitmap, patch = patch, scale = scale)
        val byLum = colors.sortedBy { it.luminance() }
        val lums = byLum.map { it.luminance() }
        val top = lums[((lums.size - 1) * BRIGHT_QUANTILE).roundToInt()]
        val lightShare = lums.count { it >= LIGHT_PAPER }.toFloat() / lums.size
        val darkShare = lums.count { it <= DARK_PAPER }.toFloat() / lums.size
        val tone =
            when {
                lightShare >= LIGHT_SHARE -> {
                    val paper = average(byLum.filter { it.luminance() >= top - BRIGHT_BAND })
                    val shown = if (isPaperWhite && isNeutral(paper)) Color.White else paper
                    LetterTone(patch = shown, ink = PRINT_INK)
                }

                darkShare >= DARK_SHARE -> {
                    LetterTone(patch = byLum[byLum.size / 2], ink = NIGHT_INK)
                }

                else -> {
                    LetterTone(patch = lerp(start = byLum[byLum.size / 2], stop = PAPER, fraction = LIGHT_PAPER), ink = PRINT_INK)
                }
            }
        return tone
    }

    private fun ringSamples(bitmap: Bitmap, patch: MangaLettering.Box, scale: Pair<Float, Float>): List<Color> {
        val ring = min(a = patch.width, b = patch.height) * RING
        val left = (patch.left - ring) * scale.first
        val top = (patch.top - ring) * scale.second
        val right = (patch.right + ring) * scale.first
        val bottom = (patch.bottom + ring) * scale.second
        val colors = ArrayList<Color>(SAMPLES_PER_SIDE * SIDES)
        for (i in 0 until SAMPLES_PER_SIDE) {
            val t = (i + 0.5f) / SAMPLES_PER_SIDE
            val x = left + (right - left) * t
            val y = top + (bottom - top) * t
            colors += pixel(bitmap = bitmap, x = x, y = top)
            colors += pixel(bitmap = bitmap, x = x, y = bottom)
            colors += pixel(bitmap = bitmap, x = left, y = y)
            colors += pixel(bitmap = bitmap, x = right, y = y)
        }
        return colors
    }

    private fun average(colors: List<Color>): Color {
        val mean =
            Color(
                red = colors.map { it.red }.average().toFloat(),
                green = colors.map { it.green }.average().toFloat(),
                blue = colors.map { it.blue }.average().toFloat(),
            )
        return mean
    }

    private fun isNeutral(c: Color): Boolean {
        val channels = listOf(c.red, c.green, c.blue)
        return channels.max() - channels.min() <= NEUTRAL_SPREAD
    }

    /** Soft light speckle laid over a dark patch, like fibre in printed black. */
    fun paperGrain(): ImageBitmap {
        val noise = smoothNoise()
        val pixels =
            IntArray(noise.size) { i ->
                (noise[i] * PAPER_GRAIN_ALPHA).roundToInt() shl ALPHA_SHIFT or WHITE_RGB
            }
        return toImage(pixels)
    }

    /** Opaque [ink] with uneven density, the way ink sits in printed letters. */
    fun inkGrain(ink: Color): ImageBitmap {
        val noise = smoothNoise()
        val isLight = ink.luminance() > LIGHT_PAPER
        val pixels =
            IntArray(noise.size) { i ->
                val shade = (noise[i] - 0.5f) * INK_SPREAD
                val c = if (isLight) lerp(start = ink, stop = Color.Black, fraction = shade.coerceAtLeast(0f)) else lighten(ink, shade)
                c.toArgb()
            }
        return toImage(pixels)
    }

    private fun lighten(ink: Color, amount: Float): Color =
        lerp(start = ink, stop = Color.White, fraction = amount.coerceAtLeast(0f))

    private fun pixel(bitmap: Bitmap, x: Float, y: Float): Color {
        val px = x.roundToInt().coerceIn(minimumValue = 0, maximumValue = bitmap.width - 1)
        val py = y.roundToInt().coerceIn(minimumValue = 0, maximumValue = bitmap.height - 1)
        return Color(bitmap[px, py])
    }

    // Value noise in [0, 1]: random cells box-blurred twice, so the grain is a few pixels wide
    // instead of single-pixel digital noise. Fixed seed: every page shares one texture.
    private fun smoothNoise(): FloatArray {
        val random = Random(GRAIN_SEED)
        var values = FloatArray(GRAIN_SIZE * GRAIN_SIZE) { random.nextFloat() }
        repeat(BLUR_PASSES) { values = boxBlur(values) }
        val lo = values.min()
        val span = (values.max() - lo).coerceAtLeast(Float.MIN_VALUE)
        return FloatArray(values.size) { i -> (values[i] - lo) / span }
    }

    private fun boxBlur(src: FloatArray): FloatArray {
        val out = FloatArray(src.size)
        for (y in 0 until GRAIN_SIZE) {
            for (x in 0 until GRAIN_SIZE) {
                var sum = 0f
                for (dy in -1..1) {
                    for (dx in -1..1) {
                        val sx = (x + dx + GRAIN_SIZE) % GRAIN_SIZE
                        val sy = (y + dy + GRAIN_SIZE) % GRAIN_SIZE
                        sum += src[sy * GRAIN_SIZE + sx]
                    }
                }
                out[y * GRAIN_SIZE + x] = sum / (SIDES * 2 + 1)
            }
        }
        return out
    }

    private fun toImage(pixels: IntArray): ImageBitmap {
        val bitmap = createBitmap(width = GRAIN_SIZE, height = GRAIN_SIZE)
        bitmap.setPixels(pixels, 0, GRAIN_SIZE, 0, 0, GRAIN_SIZE, GRAIN_SIZE)
        return bitmap.asImageBitmap()
    }
}
