package io.github.wilsonnet.droidsentenceminer.ui.screens

import androidx.compose.ui.text.TextStyle
import io.github.wilsonnet.droidsentenceminer.library.BookMetrics
import io.github.wilsonnet.droidsentenceminer.library.CatalogAuthor
import io.github.wilsonnet.droidsentenceminer.library.LibraryProfile
import java.text.NumberFormat
import java.util.Locale

private const val MINUTES_PER_HOUR = 60
private const val PERCENT = 100
private const val LABEL_WORD_FIT = 9f

/** "1854–1900": the author's years. */
internal fun yearsOf(author: CatalogAuthor): String = "${author.born}–${author.died}"

/** "62,000 words · about 7 h" (characters for Japanese). */
internal fun lengthLabel(metrics: BookMetrics, profile: LibraryProfile): String {
    val format = NumberFormat.getIntegerInstance(Locale.getDefault())
    val unit = if (metrics.chars != null) "characters" else "words"
    val minutes = metrics.length / profile.pacePerMinute.coerceAtLeast(minimumValue = 1)
    val shortMinutes = minutes.coerceAtLeast(minimumValue = 1)
    val time = if (minutes < MINUTES_PER_HOUR) "about $shortMinutes min" else "about ${minutes / MINUTES_PER_HOUR} h"
    return "${format.format(metrics.length)} $unit · $time"
}

/** The measured reasons behind a level, one line each. */
internal fun levelReasons(metrics: BookMetrics): List<String> {
    val reasons = mutableListOf<String>()
    val coverage = metrics.coverage
    val kanji = metrics.kanjiShare
    val hard = metrics.hardKanjiShare
    if (metrics.chars != null) {
        reasons += "About ${metrics.sentenceLength.toInt()} characters between full stops"
    } else {
        reasons += "Sentences average ${metrics.sentenceLength.toInt()} words"
    }
    if (coverage != null) reasons += "${(coverage * PERCENT).toInt()} % of its words are among the 3,000 most common"
    if (kanji != null) reasons += "${(kanji * PERCENT).toInt()} % of its characters are kanji"
    if (hard != null) reasons += "${(hard * PERCENT).toInt()} % of its kanji are beyond JLPT N3"
    if (metrics.isOldKana) reasons += "Old kana spelling (旧仮名遣い)"
    return reasons
}

/** Whether a jacket cuts [title] short (vertical jackets hold nine characters). */
internal fun isTitleCut(title: String, isVertical: Boolean): Boolean = isVertical && title.length > VERTICAL_TITLE_MAX

/** [base] shrunk so the longest word of [text] fits an author cell instead of breaking mid-word. */
internal fun fittedLabel(text: String, base: TextStyle): TextStyle {
    val longestWord = text.split(' ').maxOfOrNull { it.length } ?: 1
    val fit = (LABEL_WORD_FIT / longestWord).coerceAtMost(maximumValue = 1f)
    return base.copy(fontSize = base.fontSize * fit)
}
