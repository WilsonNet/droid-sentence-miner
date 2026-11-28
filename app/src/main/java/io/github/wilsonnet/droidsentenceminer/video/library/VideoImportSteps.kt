package io.github.wilsonnet.droidsentenceminer.video.library

import android.content.Context
import android.net.Uri
import android.os.storage.StorageManager
import android.provider.OpenableColumns
import android.util.Log
import androidx.core.content.getSystemService
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream

/** Storage Access Framework helpers of [VideoImportQueue]: names, sizes, copies. Blocking; call on I/O. */
internal object VideoImportSteps {
    private const val TAG = "DSM-VideoImport"
    private const val BUFFER_BYTES = 256 * 1024
    private const val REPORT_EVERY_BYTES = 4L * 1024 * 1024
    private const val MAX_SUBTITLE_BYTES = 8 * 1024 * 1024
    private const val SPARE_BYTES = 64L * 1024 * 1024

    /**
     * A picked document's metadata.
     *
     * @property name display name.
     * @property sizeBytes size, 0 when the provider doesn't say.
     * @property mimeType provider MIME type, or null.
     */
    data class Doc(val name: String, val sizeBytes: Long, val mimeType: String?)

    /** Display name, size and MIME type of [uri]. */
    fun describe(context: Context, uri: Uri): Doc {
        val resolver = context.contentResolver
        val columns = arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE)
        var name: String? = null
        var size = 0L
        runCatching {
            resolver.query(uri, columns, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    name = cursor.getString(0)
                    size = if (cursor.isNull(1)) 0 else cursor.getLong(1)
                }
            }
        }
        val mime = runCatching { resolver.getType(uri) }.getOrNull()
        return Doc(name = name ?: uri.lastPathSegment?.substringAfterLast('/') ?: "video", sizeBytes = size, mimeType = mime)
    }

    /** Reads a subtitle document (at most 8 MB: anything bigger isn't a subtitle). */
    fun readSubtitle(context: Context, uri: Uri): ByteArray {
        val bytes =
            context.contentResolver.openInputStream(uri)?.use { input ->
                val data = input.readNBytesCompat(MAX_SUBTITLE_BYTES + 1)
                if (data.size > MAX_SUBTITLE_BYTES) throw IOException("Subtitle file is larger than 8 MB")
                data
            } ?: throw IOException("Could not open the subtitle file")
        return bytes
    }

    /** A free file name for [name] in [dir] ("x.mkv", "x (2).mkv", …). */
    fun freeFile(dir: File, name: String): File {
        val safe = VideoFiles.safeFileName(name)
        val base = safe.substringBeforeLast('.')
        val ext = safe.substringAfterLast('.', missingDelimiterValue = "")
        val dot = if (ext.isEmpty()) "" else ".$ext"
        var file = File(dir, safe)
        var n = 2
        while (file.exists()) {
            file = File(dir, "$base ($n)$dot")
            n++
        }
        return file
    }

    /**
     * Throws when [dir] lacks room for [sizeBytes] plus a margin. Counts cached data the system
     * would clear ([StorageManager.getAllocatableBytes]); skips the check when the volume is unknown.
     */
    fun checkSpace(context: Context, dir: File, sizeBytes: Long) {
        val storage = context.getSystemService<StorageManager>()
        val free =
            try {
                storage?.run { getAllocatableBytes(getUuidForPath(dir)) } ?: Long.MAX_VALUE
            } catch (e: IOException) {
                Log.w(TAG, "Unknown storage volume for $dir", e)
                Long.MAX_VALUE
            }
        if (sizeBytes > 0 && free < sizeBytes + SPARE_BYTES) {
            throw IOException("Not enough free space: needs ${VideoFormat.size(sizeBytes)}, ${VideoFormat.size(free)} free")
        }
    }

    /**
     * Copies [uri] into [target] through a `.part` file, calling [onProgress] with the bytes copied
     * every 4 MB. Cancellable between chunks; a cancelled or failed copy leaves no file.
     */
    suspend fun copy(context: Context, uri: Uri, target: File, onProgress: (Long) -> Unit) {
        val part = File(target.parentFile, "${target.name}.part")
        try {
            val copied =
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    part.outputStream().use { out -> pump(input = stream, output = out, onProgress = onProgress) }
                }
            if (copied == null) throw IOException("Could not open ${target.name}")
            if (!part.renameTo(target)) throw IOException("Could not save ${target.name}")
        } finally {
            part.delete()
        }
    }

    private suspend fun pump(input: InputStream, output: OutputStream, onProgress: (Long) -> Unit): Long {
        val buffer = ByteArray(BUFFER_BYTES)
        var copied = 0L
        var reported = 0L
        var read = input.read(buffer)
        while (read >= 0) {
            output.write(buffer, 0, read)
            copied += read
            if (copied - reported >= REPORT_EVERY_BYTES) {
                currentCoroutineContext().ensureActive()
                reported = copied
                onProgress(copied)
            }
            read = input.read(buffer)
        }
        onProgress(copied)
        return copied
    }

    private fun InputStream.readNBytesCompat(limit: Int): ByteArray {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(BUFFER_BYTES)
        while (out.size() < limit) {
            val read = read(buffer, 0, minOf(a = buffer.size, b = limit - out.size()))
            if (read < 0) break
            out.write(buffer, 0, read)
        }
        return out.toByteArray()
    }
}
