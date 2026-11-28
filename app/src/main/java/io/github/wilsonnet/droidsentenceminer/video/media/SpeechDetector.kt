package io.github.wilsonnet.droidsentenceminer.video.media

import android.content.Context
import android.net.Uri
import android.util.Log
import io.github.wilsonnet.droidsentenceminer.video.sync.ActivitySignal
import io.github.wilsonnet.droidsentenceminer.video.sync.ModulationVad
import io.github.wilsonnet.droidsentenceminer.video.sync.SpeechActivityDetector
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers

/**
 * A video's speech activity for [SubtitleSync.toAudio][io.github.wilsonnet.droidsentenceminer.video.sync.SubtitleSync.toAudio]:
 * the audio track decoded and resampled to 16 kHz mono in chunks, each chunk fed straight to the
 * [vad] (the episode's PCM never sits in memory; the VAD keeps ~50 numbers per second).
 */
class SpeechDetector(private val vad: SpeechActivityDetector = ModulationVad()) {
    /**
     * Speech activity of [uri]'s first audio track; [onProgress] gets 0..1 while decoding
     * ([durationMs] helps it, 0 = unknown). Decodes with a headless mpv ([MpvAudioDecoder], fast),
     * falling back to MediaCodec. Cancellable.
     */
    suspend fun detect(
        context: Context,
        uri: Uri,
        onProgress: (Float) -> Unit = {},
        io: CoroutineDispatcher = Dispatchers.IO,
        durationMs: Long = 0,
    ): ActivitySignal {
        val signal =
            try {
                val stream = vad.stream(MpvAudioDecoder.SAMPLE_RATE)
                MpvAudioDecoder.decodeMono16k(context = context, uri = uri, durationMs = durationMs, onChunk = {
                    stream.push(it)
                }, onProgress = onProgress, io = io)
                stream.finish()
            } catch (e: CancellationException) {
                throw e
            } catch (e: IllegalStateException) {
                Log.w(TAG, "mpv decode failed, using MediaCodec", e)
                val stream = vad.stream(AudioDecoder.SYNC_RATE)
                AudioDecoder.decodeMono(context = context, uri = uri, onChunk = {
                    stream.push(it)
                }, onProgress = onProgress, io = io)
                stream.finish()
            }
        return signal
    }

    /** Speech activity of already decoded [audio]. */
    fun detect(audio: DecodedAudio): ActivitySignal = vad.detect(samples = audio.samples, sampleRate = audio.sampleRate)
}

private const val TAG = "DSM-VideoAudio"
