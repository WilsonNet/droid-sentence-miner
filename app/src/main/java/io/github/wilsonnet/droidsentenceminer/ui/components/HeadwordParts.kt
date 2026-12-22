package io.github.wilsonnet.droidsentenceminer.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.LinkInteractionListener
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import io.github.wilsonnet.droidsentenceminer.AppContainer
import io.github.wilsonnet.droidsentenceminer.dict.KanjiHtml

private const val SHORT_HEADWORD = 3
private val ROW_HEIGHT = 36.dp
private val ICON_SIZE = 22.dp
private val SPINNER_SIZE = 18.dp

/**
 * A headword's kanji that have a page.
 *
 * @property characters the kanji, one character each.
 */
@Immutable
internal data class TappableKanji(val characters: Set<String>)

/**
 * What a headword in the popup can do besides being mined: open a kanji's page and play its pronunciation.
 *
 * @property fetching the entry whose pronunciation is being fetched, null when none is.
 * @property onKanji tap on a kanji of the headword.
 * @property onPlay tap on the speaker of the entry with this index.
 * @property onRecording tap on another recording of the entry played last.
 */
@Immutable
class HeadwordActions(
    val fetching: Int?,
    val onKanji: (String) -> Unit,
    val onPlay: (Int) -> Unit,
    val onRecording: (Int) -> Unit,
) {
    /** Opens [character]'s page. */
    fun openKanji(character: String) {
        onKanji(character)
    }

    /** Plays entry [index]. */
    fun play(index: Int) {
        onPlay(index)
    }
}

/**
 * The headwords inside the definition (several entries): kanji and speaker taps, in the capture phase so
 * they never reach the lookup scanner, and `dsmSetFetching`, which marks the speaker being fetched.
 */
internal const val HEADWORD_SCRIPT = """<script>
function dsmSetFetching(index) {
  document.querySelectorAll('.dsm-play').forEach(function (b) { b.dataset.fetching = b.dataset.index === String(index) ? '1' : '0'; });
}
document.addEventListener('click', function (e) {
  var t = e.target.closest && e.target.closest('.dsm-kanji, .dsm-play');
  if (!t) return;
  e.stopPropagation(); e.preventDefault();
  if (t.classList.contains('dsm-play')) dsm.play(parseInt(t.dataset.index, 10)); else dsm.kanji(t.dataset.kanji);
}, true);
</script>"""

/** The popup's headword; its [kanji] are underlined and open their page. */
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
internal fun HeadwordText(text: String, kanji: TappableKanji, onKanji: (String) -> Unit, modifier: Modifier = Modifier) {
    val styles = TextLinkStyles(SpanStyle(textDecoration = TextDecoration.Underline))
    val open = LinkInteractionListener { link -> onKanji((link as LinkAnnotation.Clickable).tag) }
    val headword =
        buildAnnotatedString {
            for (character in KanjiHtml.characters(text)) {
                if (character in kanji.characters) {
                    val link = LinkAnnotation.Clickable(tag = character, styles = styles, linkInteractionListener = open)
                    withLink(link) { append(character) }
                } else {
                    append(character)
                }
            }
        }
    // Four characters fit beside the buttons on a phone at the smaller size.
    val isShort = text.length <= SHORT_HEADWORD
    val style = if (isShort) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleLarge
    Text(text = headword, modifier = modifier, fontWeight = FontWeight.Bold, style = style)
}

/** The headword's [reading] behind a speaker: a tap anywhere on the row plays the pronunciation. */
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
internal fun PronunciationRow(reading: String, isFetching: Boolean, onPlay: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier =
        modifier
            .clip(MaterialTheme.shapes.small)
            .clickable(onClickLabel = "Play pronunciation", role = Role.Button, onClick = onPlay)
            .heightIn(min = ROW_HEIGHT)
            .padding(end = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(modifier = Modifier.size(ICON_SIZE), contentAlignment = Alignment.Center) {
            if (isFetching) {
                CircularProgressIndicator(modifier = Modifier.size(SPINNER_SIZE), strokeWidth = 2.dp)
            } else {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                    contentDescription = "Play pronunciation",
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
        }
        if (reading.isNotBlank()) {
            Text(text = reading, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/**
 * The recordings of the headword played last.
 *
 * @property headword the headword, when the popup has several and the choice would be ambiguous.
 * @property names one label per recording, in the collection's order.
 * @property playing index of the one played last.
 */
@Immutable
internal data class RecordingChoice(val headword: String?, val names: List<String>, val playing: Int)

/** A word's recordings when there are several (two pitches, several speakers): one scrolling line, tap to hear. */
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
internal fun RecordingChips(choice: RecordingChoice, onRecording: (Int) -> Unit, modifier: Modifier = Modifier) {
    LazyRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (choice.headword != null) {
            item { Text(text = choice.headword, style = MaterialTheme.typography.titleSmall) }
        }
        itemsIndexed(choice.names) { index, name ->
            FilterChip(selected = index == choice.playing, onClick = { onRecording(index) }, label = { Text(name) })
        }
    }
}

/** The head of a kanji's page: the kanji, large enough to count its strokes, and the [word] it was tapped in. */
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
internal fun KanjiHeading(character: String, word: String, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.padding(start = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Japanese glyph shapes, whatever the phone's language.
        Text(text = character, style = MaterialTheme.typography.displayMedium.copy(localeList = LocaleList("ja")))
        if (word != character) {
            Text(
                text = "Kanji in $word",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** The HTML of [character]'s page, or null when no kanji dictionary has it. */
internal suspend fun kanjiPage(container: AppContainer, character: String, isDark: Boolean): String? {
    val entries = container.lookup.lookupKanji(listOf(character))
    val tags = container.db.tagDao().categorized(entries.map { it.dictId }.distinct())
    val page = KanjiHtml.page(entries = entries, tags = tags.groupBy { it.dictId }, isDark = isDark)
    return page.takeIf { entries.isNotEmpty() }
}
