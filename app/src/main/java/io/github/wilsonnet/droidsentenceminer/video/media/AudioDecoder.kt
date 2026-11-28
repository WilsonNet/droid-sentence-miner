package io.github.wilsonnet.droidsentenceminer.video.media

import android.content.Context
import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import android.util.Log
import io.github.wilsonnet.droidsentenceminer.audio.AudioSegment
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Decoded mono audio.
 *
 * @property samples −1..1 samples at [sampleRate].
 * @property sampleRate samples per second.
 */
class DecodedAudio(val samples: FloatArray, val sampleRate: Int) {
    /** Length in milliseconds. */
    val durationMs: Long get() = samples.size * MS_PER_SECOND / sampleRate.coerceAtLeast(1)

    private companion object {
        const val MS_PER_SECOND = 1000L
    }
}

/**
 * A video's audio track through MediaExtractor + MediaCodec: the whole track as mono 16 kHz for
 * subtitle sync ([decodeForSync]), or one stretch at its native rate for a card ([extractClip]).
 * Sources are content:// or file:// Uris.
 */
object AudioDecoder {
    /** The rate [decodeForSync] produces (what the VADs expect). */
    const val SYNC_RATE = 16_000

    private const val TAG = "DSM-VideoAudio"
    private const val TIMEOUT_US = 10_000L
    private const val POLL_US = 1_000L
    private const val PERCENT = 100L
    private const val FEED_NONE = 0
    private const val FEED_QUEUED = 1
    private const val FEED_END = 2
    private const val US_PER_MS = 1000L
    private const val US_PER_SECOND = 1_000_000L
    private const val SHORT_SCALE = 32_768f
    private const val MIME_AUDIO = "audio/"

    /**
     * The first audio track of [uri], downmixed to mono and resampled (windowed-sinc low-pass) to
     * [SYNC_RATE], in one array (~3.8 MB per minute). [onProgress] gets 0..1 by presentation time.
     * Cancellable between buffers. Prefer [decodeMono] to process chunks as they come.
     */
    suspend fun decodeForSync(
        context: Context,
        uri: Uri,
        onProgress: (Float) -> Unit = {},
        io: CoroutineDispatcher = Dispatchers.IO,
    ): DecodedAudio {
        val chunks = ArrayList<FloatArray>()
        decodeMono(context = context, uri = uri, onChunk = { chunks += it }, onProgress = onProgress, io = io)
        return DecodedAudio(samples = PcmChunks.concat(chunks), sampleRate = SYNC_RATE)
    }

    /**
     * Streams [uri]'s first audio track as mono [SYNC_RATE] chunks to [onChunk] (on [io]), in order;
     * [onProgress] gets 0..1 by presentation time. Cancellable between buffers.
     */
    suspend fun decodeMono(
        context: Context,
        uri: Uri,
        onChunk: (FloatArray) -> Unit,
        onProgress: (Float) -> Unit = {},
        io: CoroutineDispatcher = Dispatchers.IO,
    ) {
        withContext(io) {
            var resampler: StreamingResampler? = null
            var reported = -1
            decode(context = context, uri = uri, startUs = 0L, endUs = Long.MAX_VALUE) {
                    pcm,
                    format,
                    ptsUs,
                    durationUs,
                ->
                val mono = PcmChunks.downmix(pcm = pcm, channels = format.channels)
                val active =
                    resampler ?: StreamingResampler(inputRate = format.sampleRate, outputRate = SYNC_RATE).also {
                        resampler = it
                    }
                onChunk(active.process(mono))
                // Whole percents only: a progress callback per AAC frame (67 k per episode) flooded the UI.
                val percent = if (durationUs > 0) (ptsUs * PERCENT / durationUs).toInt() else -1
                if (percent > reported) {
                    reported = percent
                    onProgress((percent / PERCENT.toFloat()).coerceIn(minimumValue = 0f, maximumValue = 1f))
                }
            }
            resampler?.let { onChunk(it.flush()) }
            onProgress(1f)
        }
    }

    /**
     * [startMs]..[endMs] of [uri]'s first audio track as 16-bit interleaved PCM at the track's own
     * rate and channel count: seeks to the previous sync sample, then drops decoded audio before
     * [startMs]. Null when the source can't be read or decoded.
     */
    suspend fun extractClip(
        context: Context,
        uri: Uri,
        startMs: Long,
        endMs: Long,
        io: CoroutineDispatcher = Dispatchers.IO,
    ): AudioSegment? {
        var clip: AudioSegment? = null
        try {
            clip = decodeClip(context = context, uri = uri, startMs = startMs, endMs = endMs, io = io)
        } catch (e: CancellationException) {
            throw e
        } catch (e: IOException) {
            logClipFailure(uri = uri, startMs = startMs, error = e)
        } catch (e: IllegalStateException) {
            logClipFailure(uri = uri, startMs = startMs, error = e)
        } catch (e: IllegalArgumentException) {
            logClipFailure(uri = uri, startMs = startMs, error = e)
        }
        return clip
    }

    private fun logClipFailure(uri: Uri, startMs: Long, error: Exception) {
        Log.w(TAG, "clip at $startMs ms of $uri failed", error)
    }

    private suspend fun decodeClip(
        context: Context,
        uri: Uri,
        startMs: Long,
        endMs: Long,
        io: CoroutineDispatcher,
    ): AudioSegment {
        val startUs = startMs * US_PER_MS
        val endUs = endMs * US_PER_MS
        val out = ArrayList<ShortArray>()
        var rate = 0
        var channels = 0
        withContext(io) {
            decode(context = context, uri = uri, startUs = startUs, endUs = endUs) { pcm, format, ptsUs, _ ->
                rate = format.sampleRate
                channels = format.channels
                out += clipPart(pcm = pcm, format = format, ptsUs = ptsUs, startUs = startUs, endUs = endUs)
            }
        }
        val pcm = ShortArray(out.sumOf { it.size })
        var at = 0
        for (chunk in out) {
            chunk.copyInto(destination = pcm, destinationOffset = at)
            at += chunk.size
        }
        return AudioSegment(pcm = pcm, sampleRate = rate, channels = channels.coerceAtLeast(1))
    }

    // The part of one decoded buffer (starting at [ptsUs]) inside [startUs, endUs), as 16-bit PCM.
    private fun clipPart(pcm: FloatArray, format: PcmFormat, ptsUs: Long, startUs: Long, endUs: Long): ShortArray {
        val frames = pcm.size / format.channels
        val bufferEndUs = ptsUs + frames * US_PER_SECOND / format.sampleRate
        val skip = ((startUs - ptsUs).coerceAtLeast(0L) * format.sampleRate / US_PER_SECOND).toInt().coerceAtMost(frames)
        val keepUs = endUs.coerceAtMost(bufferEndUs) - ptsUs
        val keep = (keepUs * format.sampleRate / US_PER_SECOND).toInt().coerceIn(minimumValue = skip, maximumValue = frames)
        return ShortArray((keep - skip) * format.channels) { PcmChunks.toShort(pcm[skip * format.channels + it]) }
    }

    // Decodes [startUs, endUs) (by presentation time) and hands every output buffer to [sink] as
    // interleaved floats with its format, presentation time and the track duration.
    private suspend fun decode(
        context: Context,
        uri: Uri,
        startUs: Long,
        endUs: Long,
        sink: (FloatArray, PcmFormat, Long, Long) -> Unit,
    ) {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            extractor.setDataSource(context, uri, null)
            val track = (0 until extractor.trackCount).firstOrNull { isAudio(extractor = extractor, track = it) }
            if (track == null) throw IOException("no audio track in $uri")
            extractor.selectTrack(track)
            val trackFormat = extractor.getTrackFormat(track)
            val durationUs = if (trackFormat.containsKey(MediaFormat.KEY_DURATION)) trackFormat.getLong(MediaFormat.KEY_DURATION) else 0L
            if (startUs > 0) extractor.seekTo(startUs, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
            val decoder = MediaCodec.createDecoderByType(trackFormat.getString(MediaFormat.KEY_MIME).orEmpty())
            codec = decoder
            decoder.configure(trackFormat, null, null, 0)
            decoder.start()
            val initial = PcmFormat.from(format = trackFormat, fallback = null)
            pump(
                extractor = extractor,
                codec = decoder,
                initial = initial,
                endUs = endUs,
            ) { pcm, format, ptsUs -> sink(pcm, format, ptsUs, durationUs) }
        } finally {
            codec?.let { active ->
                runCatching { active.stop() }
                active.release()
            }
            extractor.release()
        }
    }

    private suspend fun pump(
        extractor: MediaExtractor,
        codec: MediaCodec,
        initial: PcmFormat,
        endUs: Long,
        sink: (FloatArray, PcmFormat, Long) -> Unit,
    ) {
        val info = MediaCodec.BufferInfo()
        var format = initial
        var isInputDone = false
        var isOutputDone = false
        while (!isOutputDone) {
            currentCoroutineContext().ensureActive()
            // Keep every free input buffer filled: feeding one sample and then waiting for its
            // output (lock-step) stalled ~1.7 ms per AAC frame, 2 minutes for a 24-minute episode.
            var fed = FEED_QUEUED
            while (!isInputDone && fed == FEED_QUEUED) {
                fed = feed(extractor = extractor, codec = codec, endUs = endUs)
                isInputDone = fed == FEED_END
            }
            val index = codec.dequeueOutputBuffer(info, if (isInputDone) TIMEOUT_US else POLL_US)
            when {
                index == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                    format = PcmFormat.from(format = codec.outputFormat, fallback = format)
                }

                index >= 0 -> {
                    val buffer = codec.getOutputBuffer(index)
                    if (buffer != null && info.size > 0 && info.presentationTimeUs < endUs) {
                        buffer.position(info.offset)
                        buffer.limit(info.offset + info.size)
                        sink(readPcm(buffer = buffer, format = format), format, info.presentationTimeUs)
                    }
                    codec.releaseOutputBuffer(index, false)
                    isOutputDone = info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0 || info.presentationTimeUs >= endUs
                }
            }
        }
    }

    // Queues one input sample without waiting: FEED_NONE (no free buffer), FEED_QUEUED or FEED_END
    // (end of stream or [endUs] queued).
    private fun feed(extractor: MediaExtractor, codec: MediaCodec, endUs: Long): Int {
        val index = codec.dequeueInputBuffer(0L)
        val buffer = if (index >= 0) codec.getInputBuffer(index) else null
        var result = FEED_NONE
        if (buffer != null) {
            val size = extractor.readSampleData(buffer, 0)
            val isEnd = size < 0 || extractor.sampleTime >= endUs
            if (isEnd) {
                codec.queueInputBuffer(index, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                result = FEED_END
            } else {
                codec.queueInputBuffer(index, 0, size, extractor.sampleTime, 0)
                extractor.advance()
                result = FEED_QUEUED
            }
        }
        return result
    }

    private fun readPcm(buffer: ByteBuffer, format: PcmFormat): FloatArray {
        val ordered = buffer.order(ByteOrder.nativeOrder())
        return if (format.isFloat) {
            val floats = ordered.asFloatBuffer()
            FloatArray(floats.remaining()).also { floats.get(it) }
        } else {
            val view = ordered.asShortBuffer()
            val shorts = ShortArray(view.remaining()).also { view.get(it) }
            FloatArray(shorts.size) { shorts[it] / SHORT_SCALE }
        }
    }

    private fun isAudio(extractor: MediaExtractor, track: Int): Boolean {
        val mime = extractor.getTrackFormat(track).getString(MediaFormat.KEY_MIME)
        return mime?.startsWith(MIME_AUDIO) == true
    }

    // A decoder output format.
    private data class PcmFormat(val sampleRate: Int, val channels: Int, val isFloat: Boolean) {
        companion object {
            private const val DEFAULT_RATE = 44_100

            // Keys missing from [format] keep [fallback]'s values (the track's, before the decoder reports).
            fun from(format: MediaFormat, fallback: PcmFormat?): PcmFormat {
                val encoding =
                    intOr(format = format, key = MediaFormat.KEY_PCM_ENCODING, default = AudioFormat.ENCODING_PCM_16BIT)
                val channels =
                    intOr(format = format, key = MediaFormat.KEY_CHANNEL_COUNT, default = fallback?.channels ?: 1)
                return PcmFormat(
                    sampleRate = intOr(format = format, key = MediaFormat.KEY_SAMPLE_RATE, default = fallback?.sampleRate ?: DEFAULT_RATE),
                    channels = channels.coerceAtLeast(1),
                    isFloat = encoding == AudioFormat.ENCODING_PCM_FLOAT,
                )
            }

            private fun intOr(format: MediaFormat, key: String, default: Int): Int {
                val isPresent = format.containsKey(key)
                return if (isPresent) format.getInteger(key) else default
            }
        }
    }
}
