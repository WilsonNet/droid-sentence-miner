package io.github.wilsonnet.droidsentenceminer.manga

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapRegionDecoder
import android.graphics.Rect
import android.os.Build
import java.io.File
import java.io.InputStream
import java.util.zip.ZipFile
import kotlin.math.abs

/**
 * Webtoon episodes saved as one very tall image. Decoded whole, such an image is shrunk until its
 * letters can't be read, so it becomes several pages, each a strip of the original pixels. A strip is
 * a synthetic entry, `episode.jpg#strip=0-1840`, that [CbzArchive] hands back to [decode].
 */
internal object PageStrips {
    private const val MARK = "#strip="
    private const val TALL_RATIO = 3
    private const val STRIP_RATIO = 2
    private const val PROBE_WIDTH = 64
    private const val CHANNEL_MASK = 0xFF
    private const val GREEN_SHIFT = 8

    /** Whether [entry] is part of a tall image. */
    fun isStrip(entry: String): Boolean = MARK in entry

    /** [entries] of [archive] with every very tall image replaced by its strips. */
    fun split(archive: File, entries: List<String>): List<String> {
        val pages =
            ZipFile(archive).use { zip ->
                entries.flatMap { name -> stripsOf(zip = zip, name = name).ifEmpty { listOf(name) } }
            }
        return pages
    }

    /** The original pixels of strip [entry], or null when its image can't be decoded in parts. */
    fun decode(zip: ZipFile, entry: String, maxSide: Int): Bitmap? {
        val (top, bottom) = entry.substringAfter(MARK).split('-').map { it.toInt() }
        val decoder = open(zip = zip, name = entry.substringBefore(MARK)) { regionDecoder(it) }
        return decoder?.let { source ->
            val area = Rect(0, top, source.width, bottom)
            val options = BitmapFactory.Options()
            options.inSampleSize = sampleSize(longest = maxOf(a = area.width(), b = area.height()), maxSide = maxSide)
            try {
                source.decodeRegion(area, options)
            } finally {
                source.recycle()
            }
        }
    }

    /**
     * Rows where an image of [height] rows is cut into strips of about [target] rows. Each cut takes
     * the calmest row near its even position ([busyness] is per probed row), so bubbles stay whole.
     */
    fun cuts(busyness: IntArray, height: Int, target: Int): List<Int> {
        val count = (height + target - 1) / target
        val rowsPerProbe = height.toDouble() / busyness.size
        val step = busyness.size / count
        val inner =
            (1 until count).map { index ->
                val even = busyness.size * index / count
                val near = (even - step / 3..even + step / 3).filter { it in busyness.indices }
                val calmest = near.minWith(compareBy({ busyness[it] }, { abs(it - even) }))
                (calmest * rowsPerProbe).toInt()
            }
        return listOf(0) + inner + height
    }

    private fun stripsOf(zip: ZipFile, name: String): List<String> {
        val bounds = BitmapFactory.Options()
        bounds.inJustDecodeBounds = true
        open(zip = zip, name = name) { BitmapFactory.decodeStream(it, null, bounds) }
        val isTall = bounds.outWidth > 0 && bounds.outHeight > bounds.outWidth * TALL_RATIO
        val probe = if (isTall) probe(zip = zip, name = name, width = bounds.outWidth) else null
        val target = bounds.outWidth * STRIP_RATIO
        val cuts = probe?.let { cuts(busyness = busyness(it), height = bounds.outHeight, target = target) }
        probe?.recycle()
        return cuts.orEmpty().zipWithNext { top, bottom -> "$name$MARK$top-$bottom" }
    }

    private fun probe(zip: ZipFile, name: String, width: Int): Bitmap? {
        val options = BitmapFactory.Options()
        options.inSampleSize = sampleSize(longest = width, maxSide = PROBE_WIDTH)
        return open(zip = zip, name = name) { BitmapFactory.decodeStream(it, null, options) }
    }

    // How much brightness changes along each row: 0 in the gutter between panels.
    private fun busyness(probe: Bitmap): IntArray {
        val row = IntArray(probe.width)
        val rows =
            IntArray(probe.height) { y ->
                probe.getPixels(row, 0, probe.width, 0, y, probe.width, 1)
                (1 until row.size).sumOf { abs(green(row[it]) - green(row[it - 1])) }
            }
        return rows
    }

    private fun green(pixel: Int): Int = pixel shr GREEN_SHIFT and CHANNEL_MASK

    private fun sampleSize(longest: Int, maxSide: Int): Int {
        var sample = 1
        while (longest / (sample * 2) >= maxSide) sample *= 2
        return sample
    }

    private fun <T> open(zip: ZipFile, name: String, read: (InputStream) -> T): T? =
        zip.getEntry(name)?.let { entry -> zip.getInputStream(entry).use(read) }

    private fun regionDecoder(stream: InputStream): BitmapRegionDecoder? {
        val decoder =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                BitmapRegionDecoder.newInstance(stream)
            } else {
                @Suppress("DEPRECATION") // The one-argument form is API 31+.
                BitmapRegionDecoder.newInstance(stream, false)
            }
        return decoder
    }
}
