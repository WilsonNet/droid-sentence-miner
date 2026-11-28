package io.github.wilsonnet.droidsentenceminer.video.sync

/**
 * Lines grouped by pauses: one block shares one offset.
 *
 * @property firstCue first scored line (index into the [Spans]).
 * @property lastCue last scored line (inclusive).
 * @property startFrame earliest start of the block's lines.
 * @property endFrame latest end of the block's lines.
 */
internal data class Block(val firstCue: Int, val lastCue: Int, val startFrame: Int, val endFrame: Int)

/**
 * alass-style split alignment: dynamic programming over `blocks`, choosing one offset per block
 * among candidates so that matched activity minus split penalties is maximal, and no block starts
 * before the previous one has ended (lines never overlap or reorder).
 *
 * The score of a line at an offset is Σ (target − τ) over its frames, τ = the target's mean: lines
 * over speech gain, lines over silence lose — the correlation the global stage maximizes, block by
 * block. Frames outside the target count as silence.
 */
internal class SplitAligner(target: FloatArray, private val spans: Spans, private val blocks: List<Block>) {
    private val length = target.size
    private val tau = target.average()
    private val prefix = DoubleArray(length + 1)

    init {
        for (i in target.indices) prefix[i + 1] = prefix[i] + target[i] - tau
    }

    /** Score of a perfectly matched frame: what one second of matched speech is worth is this × frames per second. */
    val matchedFrameScore: Double get() = 1.0 - tau

    /** Σ over the block's lines of their score at [offset] frames. */
    fun blockScore(block: Block, offset: Int): Double {
        var score = 0.0
        for (i in block.firstCue..block.lastCue) score += spanScore(start = spans.starts[i] + offset, end = spans.ends[i] + offset)
        return score
    }

    private fun spanScore(start: Int, end: Int): Double {
        val a = start.coerceIn(minimumValue = 0, maximumValue = length)
        val b = end.coerceIn(minimumValue = 0, maximumValue = length)
        val inside = if (b > a) prefix[b] - prefix[a] else 0.0
        val outside = end - start - (b - a).coerceAtLeast(0)
        return inside - outside * tau
    }

    /**
     * The best offset per block among [candidates] (frames, ascending, distinct). [penalties] is the
     * cost of changing the offset at each block boundary (index i = between block i − 1 and i).
     * Returns the chosen offset per block and the total score.
     */
    fun solve(candidates: IntArray, penalties: DoubleArray): Pair<IntArray, Double> {
        val count = candidates.size
        val back = Array(blocks.size) { IntArray(count) }
        var previous = DoubleArray(count) { blockScore(block = blocks[0], offset = candidates[it]) }
        for (b in 1 until blocks.size) {
            previous = step(block = b, candidates = candidates, previous = previous, penalty = penalties[b], back = back[b])
        }
        var best = 0
        for (c in 1 until count) if (previous[c] > previous[best]) best = c
        val chosen = IntArray(blocks.size)
        var c = best
        for (b in blocks.indices.reversed()) {
            chosen[b] = candidates[c]
            c = back[b][c]
        }
        return chosen to previous[best]
    }

    // One DP step: the best total for block [block] at each candidate, from the previous block's
    // totals; [back] gets the previous candidate each one came from.
    private fun step(
        block: Int,
        candidates: IntArray,
        previous: DoubleArray,
        penalty: Double,
        back: IntArray,
    ): DoubleArray {
        val count = candidates.size
        val gap = blocks[block].startFrame - blocks[block - 1].endFrame
        val prefixArg = prefixArgMax(previous)
        val current = DoubleArray(count)
        // The previous block may sit at most `gap` (> 0) frames later than this one's offset, so
        // candidate c itself is always feasible and `feasible` never drops below c.
        var feasible = 0
        for (c in 0 until count) {
            while (feasible + 1 < count && candidates[feasible + 1] <= candidates[c] + gap) feasible++
            val from = prefixArg[feasible]
            val move = previous[from] - penalty
            val isStay = previous[c] >= move
            back[c] = if (isStay) c else from
            current[c] = blockScore(block = blocks[block], offset = candidates[c]) + if (isStay) previous[c] else move
        }
        return current
    }

    // Index of the largest of values[0..i], for every i.
    private fun prefixArgMax(values: DoubleArray): IntArray {
        val arg = IntArray(values.size)
        for (i in 1 until values.size) arg[i] = if (values[i] > values[arg[i - 1]]) i else arg[i - 1]
        return arg
    }

    /** Block building. */
    companion object {
        /** Groups `spans` (sorted by start) into blocks wherever a pause is longer than [gapFrames]. */
        fun blocksOf(spans: Spans, gapFrames: Int): List<Block> {
            val blocks = ArrayList<Block>()
            var first = 0
            var start = spans.starts.firstOrNull() ?: 0
            var end = spans.ends.firstOrNull() ?: 0
            for (i in 1 until spans.size) {
                if (spans.starts[i] - end > gapFrames) {
                    blocks += Block(firstCue = first, lastCue = i - 1, startFrame = start, endFrame = end)
                    first = i
                    start = spans.starts[i]
                }
                end = maxOf(a = end, b = spans.ends[i])
            }
            if (spans.size > 0) blocks += Block(firstCue = first, lastCue = spans.size - 1, startFrame = start, endFrame = end)
            return blocks
        }
    }
}
