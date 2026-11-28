package io.github.wilsonnet.droidsentenceminer.video.library

import java.text.Normalizer

/**
 * Reads the series name and the episode number out of a video or subtitle file name, the way
 * release names are usually written: `Show - 05.mkv`, `[Group] Show - 05 (1080p) [ABCD1234].mkv`,
 * `Show.S01E05.1080p.WEB.mkv`, `Show Ep.05`, `Show #05`, `番組 第05話「題名」.mkv`, `Show 05 [1080p]`.
 *
 * Release-group tags, CRCs, resolutions, codecs and episode titles in brackets are dropped from
 * the series; a range (`Show 01-12.zip`, a batch) has no single episode.
 */
object EpisodeName {
    private val EXTENSION =
        Regex("""(?i)\.(?:mkv|mp4|m4v|avi|webm|mov|wmv|flv|ts|m2ts|mpe?g|ogv|srt|ass|ssa|vtt|sub|zip|7z|rar)$""")
    private val BRACKETS = Regex("""\[([^\]]*)]|【([^】]*)】|\(([^)]*)\)|「([^」]*)」|『([^』]*)』""")
    private val BARE_NUMBER = Regex("""(\d{1,3}|(?!19|20)\d{4})(?:v\d)?""")
    private val SEASON_EPISODE = Regex("""(?i)(?<![a-z0-9])s\d{1,2}\s*e(\d{1,4})(?!\d)""")
    private val CROSS_EPISODE = Regex("""(?<![\w.])\d{1,2}x(\d{2,3})(?![\w.])""")
    private val JAPANESE_EPISODE = Regex("""第?\s*([0-9一二三四五六七八九十百〇零]+)\s*[話回]""")
    private val WORD_EPISODE = Regex("""(?i)(?:^|(?<=[\s\-.]))(?:episode|episodio|ep|e)\s*\.?\s*(\d{1,4})(?!\d)""")
    private val HASH_EPISODE = Regex("""#\s*(\d{1,4})(?!\d)""")
    private val RANGE = Regex("""(?<![\w.])(\d{1,4})(?:-|\s*~\s*)(\d{1,4})(?![\w.])""")
    private val DASH_EPISODE = Regex("""(?:^|\s)[-–—~]\s*(\d{1,4})(?:v\d)?(?![\w.])""")
    private val LONE_NUMBER = Regex("""(?<![\w.])(\d{1,3})(?:v\d)?(?![\w.])""")
    private val NOISE =
        Regex(
            """(?i)(?<![a-z0-9])(?:\d{3,4}p|\d{3,4}x\d{3,4}|[xh]\.?26[45]|hevc|avc|aac|flac|web-?dl|web-?rip|""" +
                """blu-?ray|bd-?rip|dvd-?rip|dvd|hdtv|10-?bit|8-?bit|hi10p?|remux|dual[ -]audio)(?![a-z0-9])""",
        )
    private val SPACES = Regex("""\s+""")
    private val MARKERS = listOf(SEASON_EPISODE, CROSS_EPISODE, JAPANESE_EPISODE, WORD_EPISODE, HASH_EPISODE)
    private val CRC = Regex("""[0-9A-Fa-f]{8}""")
    private const val YEAR_DIGITS = 4
    private const val TRIM_CHARS = " -–—~_.:|,#"
    private const val YEAR_FIRST = 1900
    private const val YEAR_LAST = 2099
    private const val KANJI_TEN = 10
    private const val KANJI_HUNDRED = 100
    private const val KANJI_DIGITS = "〇一二三四五六七八九"

    /**
     * What [parse] found.
     *
     * @property series The series name (tags, resolution and episode removed); empty when the name holds nothing else.
     * @property episode The episode number, null when the name has none (or names a range of episodes).
     */
    data class Parsed(val series: String, val episode: Int?)

    // Where an episode marker was found in the bracket-free text: the series is what comes before it.
    private data class Hit(val start: Int, val end: Int, val episode: Int?)

    /** The series and episode of [fileName] (a bare name or a path; the extension is optional). */
    fun parse(fileName: String): Parsed {
        val name = Normalizer.normalize(fileName.substringAfterLast('/'), Normalizer.Form.NFKC).trim()
        val stem = EXTENSION.replace(input = name, replacement = "")
        val brackets = BRACKETS.findAll(stem).toList()
        val outside = spaced(BRACKETS.replace(input = stem, replacement = " "))
        val episodeBracket = brackets.indexOfFirst { BARE_NUMBER.matchEntire(content(it)) != null }
        val bracketMatch = brackets.getOrNull(episodeBracket)?.let { BARE_NUMBER.matchEntire(content(it)) }
        val bracketEpisode = bracketMatch?.run { groupValues[1].toInt() }
        val hit =
            markerHit(outside) ?: bracketEpisode?.let {
                Hit(start = outside.length, end = outside.length, episode = it)
            }
        val found = hit ?: loneNumberHit(outside)
        val series =
            if (found == null) {
                cleanSeries(outside)
            } else {
                val before = outside.substring(startIndex = 0, endIndex = found.start)
                cleanSeries(before).ifEmpty { cleanSeries(outside.substring(startIndex = found.end)) }
            }
        return Parsed(
            series = series.ifEmpty { bracketSeries(brackets = brackets, episodeBracket = episodeBracket) },
            episode = found?.episode,
        )
    }

    // Underscores are spaces; so are dots in a name without spaces (`Show.S01E05.1080p`).
    private fun spaced(text: String): String {
        val underscored = text.replace(oldChar = '_', newChar = ' ')
        val dotted = if (' ' in underscored.trim()) underscored else underscored.replace(oldChar = '.', newChar = ' ')
        return dotted.replace(SPACES, " ").trim()
    }

    private fun content(match: MatchResult): String {
        val group = match.groupValues.drop(1).firstOrNull { it.isNotEmpty() }
        return group.orEmpty().trim()
    }

    // The explicit markers, most specific first; a range stops the search with no episode.
    private fun markerHit(text: String): Hit? {
        val explicit = MARKERS.firstNotNullOfOrNull { regex -> regex.find(text)?.let { match -> numberHit(match) } }
        return explicit ?: rangeHit(text) ?: DASH_EPISODE.findAll(text).firstNotNullOfOrNull { numberHit(it) }
    }

    private fun numberHit(match: MatchResult): Hit? {
        val episode = number(match.groupValues[1])
        val isYear = match.groupValues[1].length == YEAR_DIGITS && episode in YEAR_FIRST..YEAR_LAST
        return if (episode == null || isYear) null else Hit(start = match.range.first, end = match.range.last + 1, episode = episode)
    }

    private fun rangeHit(text: String): Hit? {
        val match = RANGE.find(text) ?: return null
        val first = match.groupValues[1].toInt()
        val last = match.groupValues[2].toInt()
        return if (last > first) Hit(start = match.range.first, end = match.range.last + 1, episode = null) else null
    }

    // No marker at all: the last 1-3 digit number standing on its own (`Show 05 1080p`, `Show 2 05`).
    private fun loneNumberHit(text: String): Hit? {
        val match = LONE_NUMBER.findAll(text).lastOrNull() ?: return null
        return Hit(start = match.range.first, end = match.range.last + 1, episode = match.groupValues[1].toInt())
    }

    // Arabic digits or kanji numerals (二十四 = 24, 百五 = 105).
    private fun number(text: String): Int? {
        val digits = text.toIntOrNull()
        return digits ?: kanjiNumber(text)
    }

    private fun kanjiNumber(text: String): Int? {
        var total = 0
        var pending = 0
        var isValid = text.isNotEmpty()
        for (char in text) {
            when (char) {
                '十' -> {
                    total += (if (pending == 0) 1 else pending) * KANJI_TEN
                    pending = 0
                }

                '百' -> {
                    total += (if (pending == 0) 1 else pending) * KANJI_HUNDRED
                    pending = 0
                }

                '零' -> {
                    pending = 0
                }

                else -> {
                    val digit = KANJI_DIGITS.indexOf(char)
                    isValid = isValid && digit >= 0
                    pending = pending * KANJI_TEN + digit
                }
            }
        }
        return if (isValid) total + pending else null
    }

    private fun cleanSeries(text: String): String {
        val noise = NOISE.find(text)
        val cut = if (noise == null) text else text.substring(startIndex = 0, endIndex = noise.range.first)
        return cut.replace(SPACES, " ").trim { it in TRIM_CHARS }
    }

    // `[Group][Show][05][BIG5]`: nothing outside the brackets, so the last bracket before the episode's
    // that is neither a number, a CRC nor technical noise names the series. Episode titles in 「」 never do.
    private fun bracketSeries(brackets: List<MatchResult>, episodeBracket: Int): String {
        val names =
            brackets
                .subList(fromIndex = 0, toIndex = if (episodeBracket >= 0) episodeBracket else brackets.size)
                .asSequence()
                .filter { !it.value.startsWith('「') }
                .map { cleanSeries(spaced(content(it))) }
                .filter { it.isNotEmpty() && BARE_NUMBER.matchEntire(it) == null && !CRC.matches(it) }
        return names.lastOrNull().orEmpty()
    }
}
