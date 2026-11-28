package io.github.wilsonnet.droidsentenceminer.video.sync

import kotlin.math.abs
import kotlin.math.sqrt

/** Cue spans in frames: `[starts[i], ends[i])`, framerate scaling already applied. */
internal class Spans(val starts: IntArray, val ends: IntArray) {
    val size: Int get() = starts.size

    /** One past the last covered frame. */
    val extent: Int get() = ends.maxOrNull() ?: 0
}

/** A correlation maximum: shift in frames and its normalized score. */
internal data class Peak(val offsetFrames: Int, val score: Double)

/**
 * The global stage's answer for one framerate ratio.
 *
 * @property ratio the ratio the spans were scaled by.
 * @property peaks the best offsets, strongest first, at least [GlobalAligner.PEAK_SEPARATION_FRAMES] apart.
 * @property sidelobeRatio peak-to-sidelobe ratio of the strongest peak (how many standard deviations
 *   it stands above the rest of the search window).
 */
internal data class GlobalFit(val ratio: Double, val peaks: List<Peak>, val sidelobeRatio: Double) {
    val best: Peak get() = peaks.first()
}

/**
 * One global offset by FFT cross-correlation of zero-mean signals: the target activity (speech or a
 * reference track) against the cue spans, over ±`maxOffsetFrames`. Runs at 1/[DECIMATION] of the
 * frame rate (40 ms steps: 16× less FFT work); the split stage refines the peaks to 10 ms.
 * Frame counts in and out are full-rate frames.
 */
internal class GlobalAligner(target: FloatArray, maxOffsetFrames: Int, maxSpanExtent: Int) {
    private val window = maxOffsetFrames / DECIMATION
    private val size = Fft.sizeFor((maxOf(a = target.size, b = maxSpanExtent) + maxOffsetFrames) / DECIMATION + 2)
    private val fft = Fft(size)
    private val targetRe = DoubleArray(size)
    private val targetIm = DoubleArray(size)

    init {
        val sums = DoubleArray(target.size / DECIMATION + 1)
        for (i in target.indices) sums[i / DECIMATION] += target[i].toDouble() / DECIMATION
        val mean = sums.average()
        for (i in sums.indices) targetRe[i] = sums[i] - mean
        fft.forward(re = targetRe, im = targetIm)
    }

    /** Correlates [spans] (already scaled by [ratio]) with the target. */
    fun fit(spans: Spans, ratio: Double): GlobalFit {
        val correlation = correlate(spans)
        val scores = DoubleArray(2 * window + 1) { correlation[index(it - window)] }
        val peaks = topPeaks(scores)
        val fullRate = peaks.map { it.copy(offsetFrames = it.offsetFrames * DECIMATION) }
        return GlobalFit(ratio = ratio, peaks = fullRate, sidelobeRatio = sidelobeRatio(scores = scores, peak = peaks.first()))
    }

    // Normalized correlation: Σ s'(t)·target'(t + d) / ‖s'‖, where ' = zero mean.
    private fun correlate(spans: Spans): DoubleArray {
        val re = DoubleArray(size)
        val im = DoubleArray(size)
        // Each decimated frame holds the share of its DECIMATION frames inside a line.
        val extent = (spans.extent / DECIMATION + 1).coerceAtMost(size)
        for (i in 0 until spans.size) {
            for (t in spans.starts[i].coerceAtLeast(
                0,
            ) until spans.ends[i].coerceAtMost(extent * DECIMATION)) {
                re[t / DECIMATION] += 1.0 / DECIMATION
            }
        }
        val mean = (0 until extent).sumOf { re[it] } / extent.coerceAtLeast(1)
        var norm = 0.0
        for (t in 0 until extent) {
            re[t] -= mean
            norm += re[t] * re[t]
        }
        fft.forward(re = re, im = im)
        for (k in 0 until size) {
            // target · conj(spans)
            val r = targetRe[k] * re[k] + targetIm[k] * im[k]
            val i = targetIm[k] * re[k] - targetRe[k] * im[k]
            re[k] = r
            im[k] = i
        }
        fft.inverse(re = re, im = im)
        val scale = 1.0 / sqrt(norm.coerceAtLeast(1.0))
        for (k in 0 until size) re[k] *= scale
        return re
    }

    private fun index(offset: Int): Int = if (offset >= 0) offset else size + offset

    private fun topPeaks(scores: DoubleArray): List<Peak> {
        // K passes of "largest value not within PEAK_SEPARATION_FRAMES of a kept peak": O(K·n).
        val peaks = ArrayList<Peak>()
        while (peaks.size < MAX_PEAKS) {
            var best = -1
            for (i in scores.indices) {
                val offset = i - window
                val isFree = peaks.none { abs(it.offsetFrames - offset) * DECIMATION < PEAK_SEPARATION_FRAMES }
                if (isFree && (best < 0 || scores[i] > scores[best])) best = i
            }
            if (best < 0) break
            peaks += Peak(offsetFrames = best - window, score = scores[best])
        }
        return peaks
    }

    // [peak] in decimated frames.
    private fun sidelobeRatio(scores: DoubleArray, peak: Peak): Double {
        var sum = 0.0
        var squares = 0.0
        var count = 0
        for (i in scores.indices) {
            if (abs(i - window - peak.offsetFrames) * DECIMATION > SIDELOBE_EXCLUSION_FRAMES) {
                sum += scores[i]
                squares += scores[i] * scores[i]
                count++
            }
        }
        val mean = sum / count.coerceAtLeast(1)
        val std = sqrt((squares / count.coerceAtLeast(1) - mean * mean).coerceAtLeast(MIN_VARIANCE))
        return (peak.score - mean) / std
    }

    /** Peak picking constants. */
    companion object {
        /** Frames averaged into one correlation step. */
        const val DECIMATION = 4

        /** Peaks kept per ratio. */
        const val MAX_PEAKS = 8

        /** Minimum distance between kept peaks (2 s). */
        const val PEAK_SEPARATION_FRAMES = 200

        // The main lobe's width: speech/line spans are seconds long, so their correlation is too.
        private const val SIDELOBE_EXCLUSION_FRAMES = 300
        private const val MIN_VARIANCE = 1e-12
    }
}
