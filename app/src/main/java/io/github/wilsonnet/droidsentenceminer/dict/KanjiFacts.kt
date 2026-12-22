package io.github.wilsonnet.droidsentenceminer.dict

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/** Reads a kanji entry's meanings and stats, and puts KANJIDIC's main stats in words. */
internal object KanjiFacts {
    /** The stats a learner reads, in this order; the others are codes and book numbers. */
    val MAIN_STATS = listOf("strokes", "grade", "jlpt", "freq")
    private const val LAST_PRIMARY_GRADE = 6
    private const val SECONDARY_GRADE = 8

    /** Label and value of each of the [MAIN_STATS] in [stats]. */
    fun main(stats: Map<String, String>): List<Pair<String, String>> =
        MAIN_STATS.mapNotNull { key -> stats[key]?.let { value -> mainStat(key = key, value = value) } }

    // Label and value of a KANJIDIC stat, in words. Its JLPT levels are the four of the test before 2010.
    private fun mainStat(key: String, value: String): Pair<String, String> {
        val stat =
            when (key) {
                "strokes" -> "Strokes" to value
                "grade" -> "School" to grade(value)
                "jlpt" -> "Old JLPT" to "Level $value (4 is easiest)"
                else -> "Newspapers" to "No. $value by frequency"
            }
        return stat
    }

    private fun grade(value: String): String {
        val number = value.toIntOrNull()
        val name =
            when {
                number == null -> value
                number <= LAST_PRIMARY_GRADE -> "Grade $number"
                number == SECONDARY_GRADE -> "Secondary school"
                else -> "Used in names"
            }
        return name
    }

    /** The meanings in a kanji bank's `meanings` array; empty when it can't be read. */
    fun meanings(json: String): List<String> = (parse(json) as? JsonArray).orEmpty().mapNotNull(::text)

    /** The `stats` of a kanji bank entry, blank values left out. */
    fun stats(json: String): Map<String, String> {
        val stats = (parse(json) as? JsonObject).orEmpty()
        return stats.mapValues { (_, value) -> text(value).orEmpty() }.filterValues { it.isNotBlank() }
    }

    private fun text(element: JsonElement): String? = (element as? JsonPrimitive)?.contentOrNull

    private fun parse(json: String): JsonElement? = runCatching { Json.parseToJsonElement(json) }.getOrNull()
}
