package io.github.wilsonnet.droidsentenceminer.video.media

import android.content.Context
import android.net.Uri
import android.system.ErrnoException
import android.system.Os
import android.system.OsConstants
import android.util.Log
import dev.jdtech.mpv.MPVLib
import io.github.wilsonnet.droidsentenceminer.video.player.PlayerSources
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileDescriptor
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Whole-file audio decode for subtitle sync through a headless libmpv instance: FFmpeg decodes,
 * mpv resamples to 16 kHz mono s16 and its `pcm` output writes into a FIFO that is read here as
 * it fills (`untimed`, so as fast as the CPU allows). The device's MediaCodec AAC decoder
 * (a software Codec2 component behind one binder round trip per frame) managed ~5× real time on
 * the Xiaomi Pad 7, over two minutes for a 24-minute episode.
 */
object MpvAudioDecoder {
    /** Output sample rate (the sync engine's VAD rate). */
    const val SAMPLE_RATE = 16_000
    private const val PERCENT = 100L
    private const val TAG = "DSM-VideoAudio"
    private const val BYTES_PER_SAMPLE = 2
    private const val CHUNK_BYTES = 64 * 1024
    private const val SHORT_SCALE = 32_768f
    private const val FIFO_MODE = 384 // 0600
    private const val MS_PER_SECOND = 1000L
    private const val IDLE_WAIT_MS = 2L

    /**
     * Streams [uri]'s audio as 16 kHz mono floats to [onChunk]; [durationMs] (0 = unknown) drives
     * [onProgress]. Throws IllegalStateException when mpv can't start or delivers no audio.
     */
    suspend fun decodeMono16k(
        context: Context,
        uri: Uri,
        durationMs: Long,
        onChunk: (FloatArray) -> Unit,
        onProgress: (Float) -> Unit = {},
        io: CoroutineDispatcher = Dispatchers.IO,
    ) {
        withContext(io) {
            val fifo = File(context.cacheDir, "sync-audio-${System.nanoTime()}.pcm")
            Os.mkfifo(fifo.path, FIFO_MODE)
            val mpv = checkNotNull(MPVLib.create(context.applicationContext)) { "libmpv could not be created" }
            try {
                configure(mpv, fifo)
                val watcher = EndWatcher()
                mpv.addObserver(watcher)
                mpv.init()
                val source = checkNotNull(PlayerSources.mpvSource(context, uri)) { "cannot open $uri" }
                // Non-blocking read end: opening it never waits for mpv, and reads never hang.
                val fd = Os.open(fifo.path, OsConstants.O_RDONLY or OsConstants.O_NONBLOCK, 0)
                mpv.command(arrayOf("loadfile", source))
                val total =
                    try {
                        read(fd = fd, watcher = watcher, durationMs = durationMs, onChunk = onChunk, onProgress = onProgress)
                    } finally {
                        Os.close(fd)
                    }
                check(total > 0) { "no audio decoded" }
                onProgress(1f)
            } finally {
                mpv.destroy()
                fifo.delete()
            }
        }
    }

    private fun configure(mpv: MPVLib, fifo: File) {
        val options =
            linkedMapOf(
                "config" to "no",
                "idle" to "no",
                "vid" to "no",
                "sid" to "no",
                "sub-auto" to "no",
                "vo" to "null",
                "ao" to "pcm",
                "ao-pcm-file" to fifo.path,
                "ao-pcm-waveheader" to "no",
                "untimed" to "yes",
                "audio-buffer" to "30",
                "audio-samplerate" to SAMPLE_RATE.toString(),
                "audio-channels" to "mono",
                "audio-format" to "s16",
                "audio-display" to "no",
                "load-scripts" to "no",
                "ytdl" to "no",
                "input-default-bindings" to "no",
                "msg-level" to "all=warn",
            )
        options.forEach { (key, value) -> mpv.setOptionString(key, value) }
    }

    // Reads the FIFO until mpv reports the end and the pipe is empty; returns the number of samples.
    private suspend fun read(
        fd: FileDescriptor,
        watcher: EndWatcher,
        durationMs: Long,
        onChunk: (FloatArray) -> Unit,
        onProgress: (Float) -> Unit,
    ): Long {
        val progress = Progress(expected = durationMs * SAMPLE_RATE / MS_PER_SECOND, onProgress = onProgress)
        var samples = 0L
        val bytes = ByteArray(CHUNK_BYTES)
        var pending = 0
        var isDone = false
        while (!isDone) {
            currentCoroutineContext().ensureActive()
            val hasEndedBefore = watcher.hasEnded
            val read = readOnce(fd, bytes, pending)
            if (read > 0) {
                val available = pending + read
                val whole = available - available % BYTES_PER_SAMPLE
                onChunk(toFloats(bytes, whole))
                samples += whole / BYTES_PER_SAMPLE
                pending = available - whole
                if (pending > 0) bytes[0] = bytes[whole]
                progress.update(samples)
            } else {
                // Empty pipe: finished if mpv had already ended before this read, else wait a little.
                isDone = hasEndedBefore
                if (!isDone) delay(IDLE_WAIT_MS)
            }
        }
        if (Log.isLoggable(TAG, Log.INFO)) {
            Log.i(TAG, "mpv decoded $samples samples (${samples * MS_PER_SECOND / SAMPLE_RATE} ms)")
        }
        return samples
    }

    // Reports whole percents of [expected] samples (none when unknown), each once, below 100 %.
    private class Progress(private val expected: Long, private val onProgress: (Float) -> Unit) {
        private var reported = -1

        fun update(samples: Long) {
            val percent = if (expected > 0) (samples * PERCENT / expected).toInt().coerceAtMost(PERCENT.toInt() - 1) else -1
            if (percent > reported) {
                reported = percent
                onProgress(percent / PERCENT.toFloat())
            }
        }
    }

    // One non-blocking read after [offset]; 0 when the pipe is empty or has no writer yet.
    private fun readOnce(fd: FileDescriptor, bytes: ByteArray, offset: Int): Int {
        val read =
            try {
                Os.read(fd, bytes, offset, bytes.size - offset)
            } catch (e: ErrnoException) {
                if (e.errno != OsConstants.EAGAIN) throw IllegalStateException("audio pipe read failed", e)
                0
            }
        return read.coerceAtLeast(0)
    }

    // Flags the end of playback: mpv keeps the FIFO open after the file ends (no EOF), so the
    // reader stops once this is set and the pipe is drained.
    private class EndWatcher : MPVLib.EventObserver {
        @Volatile var hasEnded = false

        override fun event(eventId: Int) {
            if (eventId == MPVLib.MpvEvent.MPV_EVENT_END_FILE || eventId == MPVLib.MpvEvent.MPV_EVENT_SHUTDOWN) hasEnded = true
        }

        override fun eventProperty(property: String) {
            // Nothing observed.
        }

        override fun eventProperty(property: String, value: Long) {
            // Nothing observed.
        }

        override fun eventProperty(property: String, value: Double) {
            // Nothing observed.
        }

        override fun eventProperty(property: String, value: Boolean) {
            // Nothing observed.
        }

        override fun eventProperty(property: String, value: String) {
            // Nothing observed.
        }
    }

    private fun toFloats(bytes: ByteArray, length: Int): FloatArray {
        val shorts = ByteBuffer.wrap(bytes, 0, length).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
        val out = ShortArray(shorts.remaining()).also { shorts.get(it) }
        return FloatArray(out.size) { out[it] / SHORT_SCALE }
    }
}
