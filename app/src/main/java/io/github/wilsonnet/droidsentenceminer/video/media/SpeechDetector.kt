package io.github.wilsonnet.droidsentenceminer.video.media

import android.content.Context
import android.net.Uri
import io.github.wilsonnet.droidsentenceminer.video.sync.ActivitySignal
import io.github.wilsonnet.droidsentenceminer.video.sync.ModulationVad
import io.github.wilsonnet.droidsentenceminer.video.sync.SpeechActivityDetector
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers

/**
 * A video's speech activity for [SubtitleSync.toAudio][io.github.wilsonnet.droidsentenceminer.video.sync.SubtitleSync.toAudio]:
 * the audio track decoded and resampled to 16 kHz mono in chunks, each chunk fed straight to the
 * [vad] (the episode's PCM never sits in memory; the VAD keeps ~50 numbers per second).
 */
class SpeechDetector(private val vad: SpeechActivityDetector = ModulationVad()) {
    /** Speech activity of [uri]'s first audio track; [onProgress] gets 0..1 while decoding. Cancellable. */
    suspend fun detect(
        context: Context,
        uri: Uri,
        onProgress: (Float) -> Unit = {},
        io: CoroutineDispatcher = Dispatchers.IO,
    ): ActivitySignal {
        val stream = vad.stream(AudioDecoder.SYNC_RATE)
        AudioDecoder.decodeMono(context = context, uri = uri, onChunk = {
            stream.push(it)
        }, onProgress = onProgress, io = io)
        return stream.finish()
    }

    /** Speech activity of already decoded [audio]. */
    fun detect(audio: DecodedAudio): ActivitySignal = vad.detect(samples = audio.samples, sampleRate = audio.sampleRate)
}
