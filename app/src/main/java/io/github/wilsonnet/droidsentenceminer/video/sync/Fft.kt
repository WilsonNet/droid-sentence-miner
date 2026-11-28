package io.github.wilsonnet.droidsentenceminer.video.sync

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** In-place iterative radix-2 complex FFT on split real/imaginary arrays. */
internal class Fft(val size: Int) {
    private val cosTable: DoubleArray
    private val sinTable: DoubleArray
    private val bitReversed: IntArray

    init {
        require(size >= 2 && size and size - 1 == 0) { "FFT size must be a power of two: $size" }
        val half = size / 2
        cosTable = DoubleArray(half) { cos(2 * PI * it / size) }
        sinTable = DoubleArray(half) { sin(2 * PI * it / size) }
        val bits = Integer.numberOfTrailingZeros(size)
        bitReversed = IntArray(size) { Integer.reverse(it) ushr Int.SIZE_BITS - bits }
    }

    /** Forward transform (e^-i) of ([re], [im]) in place. */
    fun forward(re: DoubleArray, im: DoubleArray) {
        transform(re = re, im = im, sign = -1.0)
    }

    /** Inverse transform (e^+i) of ([re], [im]) in place, scaled by 1/size. */
    fun inverse(re: DoubleArray, im: DoubleArray) {
        transform(re = re, im = im, sign = 1.0)
        val scale = 1.0 / size
        for (i in 0 until size) {
            re[i] *= scale
            im[i] *= scale
        }
    }

    private fun transform(re: DoubleArray, im: DoubleArray, sign: Double) {
        for (i in 0 until size) {
            val j = bitReversed[i]
            if (j > i) {
                val tr = re[i]
                re[i] = re[j]
                re[j] = tr
                val ti = im[i]
                im[i] = im[j]
                im[j] = ti
            }
        }
        var length = 2
        while (length <= size) {
            butterflies(re = re, im = im, length = length, sign = sign)
            length = length shl 1
        }
    }

    private fun butterflies(re: DoubleArray, im: DoubleArray, length: Int, sign: Double) {
        val half = length / 2
        val step = size / length
        var start = 0
        while (start < size) {
            for (k in 0 until half) {
                val wr = cosTable[k * step]
                val wi = sign * sinTable[k * step]
                val a = start + k
                val b = a + half
                val xr = re[b] * wr - im[b] * wi
                val xi = re[b] * wi + im[b] * wr
                re[b] = re[a] - xr
                im[b] = im[a] - xi
                re[a] += xr
                im[a] += xi
            }
            start += length
        }
    }

    /** Helpers for sizing transforms. */
    companion object {
        /** The smallest power of two ≥ [n] (at least 2). */
        fun sizeFor(n: Int): Int {
            var size = 2
            while (size < n) size = size shl 1
            return size
        }
    }
}
