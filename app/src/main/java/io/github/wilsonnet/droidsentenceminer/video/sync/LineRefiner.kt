package io.github.wilsonnet.droidsentenceminer.video.sync

import io.github.wilsonnet.droidsentenceminer.video.subs.SubtitleCue

/**
 * Per-line onset snapping after the block offsets: each spoken line's start moves (within
 * ±[radiusMs]) to the strongest silence → speech edge of the target, when that edge is clear.
 * The line's end stays (or moves with it when the start would pass it); the previous line is cut
 * so lines never overlap.
 */
internal class LineRefiner(
    target: FloatArray,
    private val radiusMs: Long,
    private val edgeMs: Long,
    private val minContrast: Double,
) {
    private val length = target.size
    private val prefix = DoubleArray(length + 1)

    init {
        for (i in target.indices) prefix[i + 1] = prefix[i] + target[i]
    }

    /** [cues] with the starts of the lines in [scored] snapped to speech onsets. */
    fun refine(cues: List<SubtitleCue>, scored: Set<Int>): List<SubtitleCue> {
        val out = cues.toMutableList()
        val radius = (radiusMs / ActivitySignal.FRAME_MS).toInt()
        val edge = (edgeMs / ActivitySignal.FRAME_MS).toInt()
        for (i in out.indices) {
            if (i !in scored) continue
            val cue = out[i]
            val start = (cue.startMs / ActivitySignal.FRAME_MS).toInt()
            var best = 0
            var bestContrast = Double.NEGATIVE_INFINITY
            for (d in -radius..radius) {
                val t = start + d
                val contrast = mean(from = t, to = t + edge) - mean(from = t - edge, to = t)
                if (contrast > bestContrast) {
                    bestContrast = contrast
                    best = d
                }
            }
            if (bestContrast >= minContrast && best != 0) {
                val newStart = cue.startMs + best * ActivitySignal.FRAME_MS
                val previous = out.getOrNull(i - 1)
                val floor = previous?.startMs ?: Long.MIN_VALUE
                val clamped = maxOf(a = newStart, b = floor + 1)
                out[i] = cue.copy(startMs = clamped, endMs = maxOf(a = cue.endMs, b = clamped + 1))
                if (previous != null && previous.endMs > clamped) out[i - 1] = previous.copy(endMs = clamped)
            }
        }
        return out
    }

    private fun mean(from: Int, to: Int): Double {
        val a = from.coerceIn(minimumValue = 0, maximumValue = length)
        val b = to.coerceIn(minimumValue = 0, maximumValue = length)
        return if (b > a) (prefix[b] - prefix[a]) / (b - a) else 0.0
    }
}
