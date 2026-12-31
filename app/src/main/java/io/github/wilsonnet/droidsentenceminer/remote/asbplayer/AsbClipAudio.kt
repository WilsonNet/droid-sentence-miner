package io.github.wilsonnet.droidsentenceminer.remote.asbplayer

import android.content.Context
import androidx.core.net.toUri
import io.github.wilsonnet.droidsentenceminer.audio.AudioPcm
import io.github.wilsonnet.droidsentenceminer.audio.M4aEncoder
import io.github.wilsonnet.droidsentenceminer.core.DsmPrefs
import io.github.wilsonnet.droidsentenceminer.video.media.AudioDecoder
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Brings asbplayer's recordings to the loudness of this app's own clips. The browser records the tab
 * at the video's volume, so a player turned down gave clips near -37 dB.
 */
class AsbClipAudio(
    private val context: Context,
    private val prefs: DsmPrefs,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) {
    /** [recorded] at the usual loudness; as it came when the setting is off or it can't be decoded. */
    suspend fun leveled(recorded: M4aEncoder.EncodedAudio): M4aEncoder.EncodedAudio {
        val leveled = if (prefs.audioNormalize.first()) withContext(io) { normalized(recorded) } else null
        return leveled ?: recorded
    }

    private suspend fun normalized(recorded: M4aEncoder.EncodedAudio): M4aEncoder.EncodedAudio? {
        val name = "remote-clip-${System.nanoTime()}"
        val source = File(context.cacheDir, "$name.${recorded.extension}")
        val output = File(context.cacheDir, "$name-out.m4a")
        try {
            source.writeBytes(recorded.bytes)
            val decoded = AudioDecoder.extractClip(context = context, uri = source.toUri(), startMs = 0L, endMs = MAX_MS, io = io)
            val segment = decoded?.takeIf { it.pcm.isNotEmpty() }
            return segment?.let { M4aEncoder.encode(AudioPcm.normalize(it), output) }
        } finally {
            source.delete()
            output.delete()
            File(context.cacheDir, "$name-out.wav").delete()
        }
    }

    private companion object {
        // Longer than any subtitle line.
        const val MAX_MS = 600_000L
    }
}
