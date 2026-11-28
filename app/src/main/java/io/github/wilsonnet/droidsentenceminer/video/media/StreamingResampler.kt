package io.github.wilsonnet.droidsentenceminer.video.media

import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

/**
 * Mono sample-rate conversion in chunks (decoder output → 16 kHz for sync): windowed-sinc low-pass
 * at [CUTOFF] of the lower Nyquist frequency, evaluated from a [PHASES]-phase table, so downsampling
 * 48 → 16 kHz doesn't fold 8–24 kHz content (music, hiss) into the speech band. Pure Kotlin.
 */
class StreamingResampler(private val inputRate: Int, private val outputRate: Int) {
    private val step = inputRate.toDouble() / outputRate

    // Kernel half-width in input samples: ZERO_CROSSINGS lobes of the (lower-rate) sinc.
    private val scale = minOf(a = 1.0, b = 1.0 / step) * CUTOFF
    private val halfWidth = ceil(ZERO_CROSSINGS / scale).toInt()
    private val table = kernelTable()
    private var buffer = FloatArray(INITIAL_CAPACITY)
    private var size = 0

    // Input position (relative to buffer[0]) of the next output sample. Starts at -halfWidth's
    // mirror so the first output lines up with the first input sample (zeros before it).
    private var position = 0.0

    init {
        require(inputRate > 0 && outputRate > 0) { "rates must be positive" }
        // Pretend halfWidth zeros came before the first sample.
        size = halfWidth
        position = halfWidth.toDouble()
    }

    /** Feeds [input] (count [length] from [offset]) and returns the output samples it completes. */
    fun process(input: FloatArray, offset: Int = 0, length: Int = input.size - offset): FloatArray {
        ensureCapacity(size + length)
        input.copyInto(destination = buffer, destinationOffset = size, startIndex = offset, endIndex = offset + length)
        size += length
        return drain(limit = size - halfWidth)
    }

    /** The remaining output: the tail of the input, padded with zeros. */
    fun flush(): FloatArray {
        ensureCapacity(size + halfWidth)
        buffer.fill(element = 0f, fromIndex = size, toIndex = size + halfWidth)
        val end = size
        size += halfWidth
        return drain(limit = end)
    }

    private fun drain(limit: Int): FloatArray {
        val count = if (position >= limit) 0 else ceil((limit - position) / step).toInt()
        val out = FloatArray(count)
        for (n in 0 until count) {
            out[n] = sampleAt(position)
            position += step
        }
        // Keep the halfWidth samples before the next position.
        val keepFrom = (floor(position).toInt() - halfWidth).coerceIn(minimumValue = 0, maximumValue = size)
        if (keepFrom > 0) {
            buffer.copyInto(destination = buffer, destinationOffset = 0, startIndex = keepFrom, endIndex = size)
            size -= keepFrom
            position -= keepFrom
        }
        return out
    }

    private fun sampleAt(at: Double): Float {
        val center = floor(at).toInt()
        val fraction = at - center
        var sum = 0.0
        for (k in -halfWidth + 1..halfWidth) {
            val i = center + k
            val distance = k - fraction
            val phase = ((distance + halfWidth) * PHASES).toInt().coerceIn(minimumValue = 0, maximumValue = table.lastIndex)
            if (i in 0 until size) sum += buffer[i] * table[phase]
        }
        return sum.toFloat()
    }

    // Windowed sinc (Blackman) sampled at PHASES points per input sample over [-halfWidth, halfWidth].
    private fun kernelTable(): FloatArray {
        val points = 2 * halfWidth * PHASES + 1
        return FloatArray(points) { p ->
            val x = p.toDouble() / PHASES - halfWidth
            val t = x * scale
            val sinc = if (t == 0.0) 1.0 else sin(PI * t) / (PI * t)
            val w = x / halfWidth
            val blackman = BLACKMAN_A0 + BLACKMAN_A1 * cos(PI * w) + BLACKMAN_A2 * cos(2 * PI * w)
            (scale * sinc * blackman).toFloat()
        }
    }

    private fun ensureCapacity(needed: Int) {
        if (needed > buffer.size) buffer = buffer.copyOf(maxOf(a = needed, b = buffer.size * 2))
    }

    /** Filter design. */
    companion object {
        /** Passband edge as a share of the lower Nyquist frequency. */
        const val CUTOFF = 0.8
        private const val ZERO_CROSSINGS = 4
        private const val PHASES = 64
        private const val INITIAL_CAPACITY = 1 shl 16
        private const val BLACKMAN_A0 = 0.42
        private const val BLACKMAN_A1 = 0.5
        private const val BLACKMAN_A2 = 0.08
    }
}
