package io.github.wilsonnet.droidsentenceminer.manga

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.core.graphics.createBitmap
import java.io.File
import java.io.IOException
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * PDF comic volumes: each page is rendered to a bitmap with the platform [PdfRenderer], so a PDF
 * goes through the same reader, OCR and cache paths as a `.cbz`. Pages are addressed by synthetic
 * entry names (`pdf-page-0001`) stored in the volume's entry list like zip entry names.
 *
 * [PdfRenderer] allows one open page at a time and is not thread-safe, so every call holds one lock
 * and the last opened document stays open for the next page.
 */
internal object PdfPages {
    private const val ENTRY_PREFIX = "pdf-page-"
    private const val ENTRY_DIGITS = 4

    // Renders above this long side cost memory without helping OCR on a tablet screen.
    private const val MAX_RENDER_SIDE = 2400
    private val MAGIC = "%PDF-".toByteArray(Charsets.US_ASCII)
    private val lock = Any()

    // The document currently held open; guarded by lock.
    private var openPath: String? = null
    private var openFd: ParcelFileDescriptor? = null
    private var openRenderer: PdfRenderer? = null

    /** True when [file] starts with the `%PDF-` header. */
    fun isPdf(file: File): Boolean {
        val header = ByteArray(MAGIC.size)
        val read = runCatching { file.inputStream().use { it.read(header) } }.getOrDefault(-1)
        return read == MAGIC.size && header.contentEquals(MAGIC)
    }

    /** One synthetic entry name per page of [file]; throws [IOException] for unreadable or protected PDFs. */
    @Suppress("MissingUseCall") // The renderer stays open for the next page; close() releases it.
    fun pageEntries(file: File): List<String> {
        val count =
            synchronized(lock) {
                try {
                    rendererFor(file).pageCount
                } catch (e: SecurityException) {
                    throw IOException("Password-protected PDFs can't be opened", e)
                }
            }
        return (0 until count).map { entryName(it) }
    }

    /** Renders the page named by [entryName] with its long side at most [maxSide] pixels, on white. */
    fun render(file: File, entryName: String, maxSide: Int): Bitmap? {
        val index = entryName.removePrefix(ENTRY_PREFIX).toIntOrNull()?.minus(1)
        return if (index == null || !entryName.startsWith(ENTRY_PREFIX)) {
            null
        } else {
            synchronized(lock) { renderLocked(file = file, index = index, maxSide = maxSide) }
        }
    }

    /** Closes [file] if it is the open document (before deleting it). */
    fun close(file: File) {
        synchronized(lock) {
            if (openPath == file.absolutePath) closeLocked()
        }
    }

    private fun entryName(index: Int): String = ENTRY_PREFIX + (index + 1).toString().padStart(ENTRY_DIGITS, '0')

    // Caller holds lock.
    @Suppress("MissingUseCall") // The renderer stays open for the next page; close() releases it.
    private fun renderLocked(file: File, index: Int, maxSide: Int): Bitmap? {
        val renderer = rendererFor(file)
        if (index !in 0 until renderer.pageCount) return null
        return renderer.openPage(index).use { page ->
            val longSide = max(a = page.width, b = page.height).coerceAtLeast(1)
            val scale = minOf(a = maxSide, b = MAX_RENDER_SIDE).toFloat() / longSide
            val width = (page.width * scale).roundToInt().coerceAtLeast(1)
            val height = (page.height * scale).roundToInt().coerceAtLeast(1)
            val bitmap = createBitmap(width = width, height = height)
            // PdfRenderer leaves unpainted areas transparent; comics expect white paper.
            bitmap.eraseColor(Color.WHITE)
            page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
            bitmap
        }
    }

    // Caller holds lock.
    private fun rendererFor(file: File): PdfRenderer {
        val path = file.absolutePath
        val current = openRenderer
        if (current != null && openPath == path) return current
        closeLocked()
        val fd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
        val renderer =
            try {
                PdfRenderer(fd)
            } catch (e: IOException) {
                fd.close()
                throw e
            } catch (e: SecurityException) {
                fd.close()
                throw e
            }
        openPath = path
        openFd = fd
        openRenderer = renderer
        return renderer
    }

    // Caller holds lock.
    private fun closeLocked() {
        runCatching { openRenderer?.close() }
        runCatching { openFd?.close() }
        openRenderer = null
        openFd = null
        openPath = null
    }
}
