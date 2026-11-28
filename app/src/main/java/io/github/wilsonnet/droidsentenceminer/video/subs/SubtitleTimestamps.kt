package io.github.wilsonnet.droidsentenceminer.video.subs

/** Timestamp parsing shared by the SRT, ASS and WebVTT readers. */
internal object SubtitleTimestamps {
    // [h:]mm:ss[,.]fraction — SRT uses ',', WebVTT '.', ASS 'h:mm:ss.cc'. Hours optional (WebVTT).
    private val TIME = Regex("""(?:(\d+):)?(\d{1,2}):(\d{1,2})(?:[,.](\d{1,9}))?""")

    /** A cue timing line: `start --> end`, anything after the end (WebVTT settings, SRT coordinates) ignored. */
    val ARROW_LINE = Regex("""^\s*([\d:.,]+)\s*-{1,2}>\s*([\d:.,]+)""")

    private const val MS_PER_SECOND = 1000L
    private const val SECONDS_PER_MINUTE = 60L
    private const val MINUTES_PER_HOUR = 60L
    private const val FRACTION_DIGITS = 3
    private const val GROUP_HOURS = 1
    private const val GROUP_MINUTES = 2
    private const val GROUP_SECONDS = 3
    private const val GROUP_FRACTION = 4

    /** Milliseconds of [text] (`01:02:03,456`, `02:03.456`, `1:02:03.45`), or null when it isn't a time. */
    fun parse(text: String): Long? {
        val match = TIME.matchEntire(text.trim()) ?: return null
        val groups = match.groupValues
        val hours = groups[GROUP_HOURS].toLongOrNull() ?: 0L
        val minutes = groups[GROUP_MINUTES].toLong()
        val seconds = groups[GROUP_SECONDS].toLong()
        // The fraction is a decimal fraction of a second: ",5" is 500 ms, ASS ".45" is 450 ms.
        val fraction = groups[GROUP_FRACTION].take(FRACTION_DIGITS).padEnd(FRACTION_DIGITS, '0')
        val totalSeconds = (hours * MINUTES_PER_HOUR + minutes) * SECONDS_PER_MINUTE + seconds
        return totalSeconds * MS_PER_SECOND + fraction.toLong()
    }

    /** `start --> end` of a timing line in milliseconds, or null when [line] isn't one. */
    fun parseArrow(line: String): Pair<Long, Long>? {
        val match = ARROW_LINE.find(line) ?: return null
        val start = parse(match.groupValues[1])
        val end = parse(match.groupValues[2])
        return if (start == null || end == null) null else start to end
    }
}
