package io.github.wilsonnet.droidsentenceminer.video.sync

import kotlin.math.sqrt

/** Moving-window statistics over per-frame feature series. */
internal object SignalWindows {
    /** Centered moving average of [values] over [width] frames (the window shrinks at the edges). */
    fun movingAverage(values: DoubleArray, width: Int): DoubleArray {
        val prefix = DoubleArray(values.size + 1)
        for (i in values.indices) prefix[i + 1] = prefix[i] + values[i]
        val half = width / 2
        return DoubleArray(values.size) { i ->
            val a = (i - half).coerceAtLeast(0)
            val b = (i + half + 1).coerceAtMost(values.size)
            (prefix[b] - prefix[a]) / (b - a)
        }
    }

    /** Centered sliding minimum of [values] over [width] frames, O(n) with a monotone deque. */
    fun slidingMin(values: DoubleArray, width: Int): DoubleArray {
        val half = width / 2
        val out = DoubleArray(values.size)
        val deque = ArrayDeque<Int>()
        var next = 0
        for (i in values.indices) {
            val last = (i + half).coerceAtMost(values.lastIndex)
            while (next <= last) {
                while (deque.isNotEmpty() && values[deque.last()] >= values[next]) deque.removeLast()
                deque.addLast(next)
                next++
            }
            while (deque.first() < i - half) deque.removeFirst()
            out[i] = values[deque.first()]
        }
        return out
    }

    /** The upper median of [values] (0 when empty). */
    fun median(values: DoubleArray): Double = if (values.isEmpty()) 0.0 else values.sortedArray()[values.size / 2]

    /** Population standard deviation of [values]. */
    fun standardDeviation(values: DoubleArray): Double {
        if (values.isEmpty()) return 0.0
        val mean = values.average()
        return sqrt(values.sumOf { (it - mean) * (it - mean) } / values.size)
    }
}

/** An append-only DoubleArray. */
internal class GrowableDoubles {
    private var values = DoubleArray(INITIAL_CAPACITY)
    private var size = 0

    /** Appends [value]. */
    fun add(value: Double) {
        if (size == values.size) values = values.copyOf(values.size * 2)
        values[size++] = value
    }

    /** The first [count] values (zeros past the end). */
    fun toArray(count: Int): DoubleArray = DoubleArray(count) { if (it < size) values[it] else 0.0 }

    private companion object {
        const val INITIAL_CAPACITY = 4096
    }
}
