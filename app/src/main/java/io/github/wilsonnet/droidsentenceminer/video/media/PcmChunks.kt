package io.github.wilsonnet.droidsentenceminer.video.media

/** Small PCM helpers for [AudioDecoder]. */
internal object PcmChunks {
    private const val SHORT_SCALE = 32_768f
    private const val SHORT_MAX = 32_767f

    /** Interleaved [pcm] with [channels] channels averaged to mono. */
    fun downmix(pcm: FloatArray, channels: Int): FloatArray {
        if (channels <= 1) return pcm
        val frames = pcm.size / channels
        return FloatArray(frames) { f ->
            var sum = 0f
            for (c in 0 until channels) sum += pcm[f * channels + c]
            sum / channels
        }
    }

    /** A −1..1 sample as 16-bit PCM (clipped). */
    fun toShort(sample: Float): Short {
        val scaled = (sample * SHORT_MAX).coerceIn(minimumValue = -SHORT_SCALE, maximumValue = SHORT_MAX)
        return scaled.toInt().toShort()
    }

    /** [chunks] in one array. */
    fun concat(chunks: List<FloatArray>): FloatArray {
        val out = FloatArray(chunks.sumOf { it.size })
        var at = 0
        for (chunk in chunks) {
            chunk.copyInto(destination = out, destinationOffset = at)
            at += chunk.size
        }
        return out
    }
}
