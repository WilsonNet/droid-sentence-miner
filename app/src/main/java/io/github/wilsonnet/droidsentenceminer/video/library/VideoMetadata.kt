package io.github.wilsonnet.droidsentenceminer.video.library

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.core.graphics.scale
import java.io.File
import java.io.IOException

/** Duration and a thumbnail frame of a video, read with [MediaMetadataRetriever]. Call off the main thread. */
internal object VideoMetadata {
    private const val TAG = "DSM-Video"
    private const val THUMB_WIDTH = 480
    private const val JPEG_QUALITY = 82
    private const val US_PER_MS = 1000L
    private const val THUMB_AT_FRACTION = 4

    /**
     * What was read.
     *
     * @property durationMs duration in ms, 0 when unknown.
     * @property frame a frame about 25 % in, about 480 px wide, or null.
     */
    data class Info(val durationMs: Long, val frame: Bitmap?)

    /** Reads [uri]'s duration and a frame a quarter in. Never throws: unknown values come back empty. */
    @Suppress(
        "TooGenericExceptionCaught", // MediaMetadataRetriever reports unreadable files with a bare RuntimeException.
        "MissingUseCall", // MediaMetadataRetriever is AutoCloseable only from API 29 (minSdk 26); released in finally.
    )
    fun read(context: Context, uri: Uri): Info {
        val retriever = MediaMetadataRetriever()
        val info =
            try {
                retriever.setDataSource(context, uri)
                val duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0
                Info(durationMs = duration, frame = frameAt(retriever = retriever, timeUs = duration * US_PER_MS / THUMB_AT_FRACTION))
            } catch (e: RuntimeException) {
                Log.w(TAG, "Could not read $uri", e)
                Info(durationMs = 0, frame = null)
            } finally {
                runCatching { retriever.release() }
            }
        return info
    }

    /** Writes [frame] as a JPEG to [file]; true on success. */
    fun saveThumbnail(frame: Bitmap, file: File): Boolean {
        val isSaved =
            try {
                file.parentFile?.mkdirs()
                file.outputStream().use { out -> frame.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out) }
            } catch (e: IOException) {
                Log.w(TAG, "Could not save thumbnail $file", e)
                false
            }
        return isSaved
    }

    private fun frameAt(retriever: MediaMetadataRetriever, timeUs: Long): Bitmap? {
        val option = MediaMetadataRetriever.OPTION_CLOSEST_SYNC
        val frame =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                retriever.getScaledFrameAtTime(timeUs, option, THUMB_WIDTH, THUMB_WIDTH)
            } else {
                retriever.getFrameAtTime(timeUs, option)?.let { full -> downscale(full) }
            }
        return frame
    }

    private fun downscale(full: Bitmap): Bitmap {
        val scaled =
            if (full.width > THUMB_WIDTH) {
                full.scale(width = THUMB_WIDTH, height = full.height * THUMB_WIDTH / full.width).also { full.recycle() }
            } else {
                full
            }
        return scaled
    }
}
