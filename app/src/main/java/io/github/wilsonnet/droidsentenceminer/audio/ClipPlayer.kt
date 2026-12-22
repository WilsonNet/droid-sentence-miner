package io.github.wilsonnet.droidsentenceminer.audio

import android.media.AudioAttributes
import android.media.MediaDataSource
import android.media.MediaPlayer
import android.os.Build
import android.util.Log
import java.io.IOException

/** Plays short clips (word pronunciations), one at a time: a new clip stops the previous one. Main thread only. */
object ClipPlayer {
    private const val TAG = "DSM-ClipPlayer"
    private var current: MediaPlayer? = null

    /** Plays the encoded audio [bytes] (MP3, Ogg, AAC, WAV); false when they can't be opened. */
    fun play(bytes: ByteArray): Boolean {
        stop()
        val player = MediaPlayer()
        current = player
        player.setAudioAttributes(attributes())
        player.setOnPreparedListener { it.start() }
        player.setOnCompletionListener { release(it) }
        player.setOnErrorListener { failed, what, extra ->
            Log.w(TAG, "playback error $what/$extra")
            release(failed)
            true
        }
        @Suppress("MissingUseCall") // MediaPlayer reads the source while playing and closes it on release.
        val isOpened =
            try {
                player.setDataSource(BytesSource(bytes))
                player.prepareAsync()
                true
            } catch (e: IOException) {
                Log.w(TAG, "clip not opened: $e")
                release(player)
                false
            }
        return isOpened
    }

    /** Stops the clip being played, if any. */
    fun stop() {
        current?.let(::release)
    }

    private fun release(player: MediaPlayer) {
        if (current === player) current = null
        player.release()
    }

    // Not capturable: DSM records media audio for sentence clips, and a pronunciation must not end up in one.
    private fun attributes(): AudioAttributes {
        val builder =
            AudioAttributes
                .Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            builder.setAllowedCapturePolicy(AudioAttributes.ALLOW_CAPTURE_BY_NONE)
        }
        return builder.build()
    }

    // A clip in memory, so playing it writes no file.
    private class BytesSource(private val bytes: ByteArray) : MediaDataSource() {
        override fun getSize(): Long = bytes.size.toLong()

        override fun readAt(position: Long, buffer: ByteArray, offset: Int, size: Int): Int {
            val count = minOf(a = size.toLong(), b = bytes.size - position).toInt()
            if (count > 0) {
                val start = position.toInt()
                bytes.copyInto(destination = buffer, destinationOffset = offset, startIndex = start, endIndex = start + count)
            }
            return if (count > 0) count else -1
        }

        override fun close() {
            // Nothing to close: the bytes are in memory.
        }
    }
}
