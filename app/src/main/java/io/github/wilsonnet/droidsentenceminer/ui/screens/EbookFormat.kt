package io.github.wilsonnet.droidsentenceminer.ui.screens

import java.text.NumberFormat

private const val MS_PER_MINUTE = 60_000L
private const val MINUTES_PER_HOUR = 60L

/** [value] with the locale's digit grouping (1,210). */
internal fun number(value: Int): String = NumberFormat.getIntegerInstance().format(value)

/** A reading time: "<1 min", "7 min" or "2 h 5 min". */
internal fun duration(ms: Long): String {
    val minutes = ms / MS_PER_MINUTE
    val text =
        when {
            minutes < 1 -> "<1 min"
            minutes < MINUTES_PER_HOUR -> "$minutes min"
            else -> "${minutes / MINUTES_PER_HOUR} h ${minutes % MINUTES_PER_HOUR} min"
        }
    return text
}
