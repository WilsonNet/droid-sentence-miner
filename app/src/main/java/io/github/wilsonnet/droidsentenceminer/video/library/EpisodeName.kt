package io.github.wilsonnet.droidsentenceminer.video.library

/**
 * Stub: series title and episode number from a video file name. Another agent owns the real
 * implementation; this one only takes the stem before " - <number>" and the trailing number.
 */
object EpisodeName {
    private val trailingNumber = Regex("""^(.*?)[\s._-]*(?:ep|e|#)?\s*(\d{1,4})\s*$""", RegexOption.IGNORE_CASE)

    /**
     * A parsed name.
     *
     * @property series series title, the whole stem when no episode number is found.
     * @property episode episode number, or null.
     */
    data class Parsed(val series: String, val episode: Int?)

    /** Parses [fileName] (with or without extension). */
    fun parse(fileName: String): Parsed {
        val stem = fileName.substringBeforeLast('.').trim()
        val match = trailingNumber.matchEntire(stem)
        val series = match?.run { groupValues[1].trim() }.orEmpty()
        val parsed =
            if (match == null || series.isEmpty()) {
                Parsed(series = stem, episode = null)
            } else {
                Parsed(series = series, episode = match.groupValues[2].toIntOrNull())
            }
        return parsed
    }
}
