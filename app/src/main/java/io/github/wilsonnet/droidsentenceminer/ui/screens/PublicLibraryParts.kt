package io.github.wilsonnet.droidsentenceminer.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.LocalLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import io.github.wilsonnet.droidsentenceminer.library.CatalogAuthor
import io.github.wilsonnet.droidsentenceminer.library.CatalogBook
import io.github.wilsonnet.droidsentenceminer.library.LibraryLevel
import io.github.wilsonnet.droidsentenceminer.library.LibraryProfile

private const val JACKET_RATIO = 2f / 3f
private const val FRAME_INSET = 6
private const val WORD_FIT = 7.5f
private const val TITLE_SP = 13
private const val TITLE_LINE_SP = 15
private const val AUTHOR_SP = 9
private const val VERTICAL_TITLE_SP = 15
private const val MONOGRAM_SHARE = 0.42f
private const val COLUMN_GAP = 4
internal const val VERTICAL_TITLE_MAX = 9
private const val HORIZONTAL_TITLE_LINES = 5
private const val FRAME_ALPHA = 0.35f
private const val PIP_OFF_ALPHA = 0.22f
private const val LEVELS = 5
private const val SMALL_JACKET_WIDTH = 96

/**
 * A [CatalogBook] list, stable for Compose.
 *
 * @property items the books.
 */
@Immutable
data class CatalogBooks(val items: List<CatalogBook>)

/**
 * A jacket's colours, when the place it sits in decides them (the filled pick card).
 *
 * @property container the jacket.
 * @property content its type and frame.
 */
@Immutable
data class JacketColors(val container: Color, val content: Color)

/**
 * A typographic jacket: the title set in serif on one of the theme's tonal colours, framed by a
 * thin rule, the author below. Japanese titles stand vertically, like a book spine.
 */
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
internal fun Jacket(
    book: CatalogBook,
    author: String,
    isVertical: Boolean,
    modifier: Modifier = Modifier,
    width: Dp = SMALL_JACKET_WIDTH.dp,
    colors: JacketColors? = null,
) {
    val palette = jacketColors(book.id)
    val container = colors?.container ?: palette.first
    val content = colors?.content ?: palette.second
    val scale = width.value / SMALL_JACKET_WIDTH
    Surface(
        shape = RoundedCornerShape(4.dp),
        color = container,
        contentColor = content,
        shadowElevation = 1.dp,
        modifier =
        modifier
            .size(width = width, height = width / JACKET_RATIO)
            .clearAndSetSemantics { contentDescription = "${book.title}, $author" },
    ) {
        Surface(
            shape = RoundedCornerShape(2.dp),
            color = Color.Transparent,
            contentColor = content,
            border = BorderStroke(width = 1.dp, color = content.copy(alpha = FRAME_ALPHA)),
            modifier = Modifier.padding((FRAME_INSET * scale).dp),
        ) {
            if (isVertical) {
                VerticalJacketText(title = book.title, author = author, scale = scale)
            } else {
                HorizontalJacketText(title = book.title, author = author, scale = scale)
            }
        }
    }
}

// Title top-right reading down, author in a thinner column to its left: a tategaki spine.
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
private fun VerticalJacketText(title: String, author: String, scale: Float) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(space = (COLUMN_GAP * scale).dp, alignment = Alignment.End),
        modifier = Modifier.fillMaxSize().padding(horizontal = (6 * scale).dp, vertical = (8 * scale).dp),
    ) {
        VerticalText(
            text = author,
            fontSize = fixedSp(AUTHOR_SP * scale),
            fontWeight = FontWeight.Normal,
            modifier = Modifier.align(Alignment.Bottom),
        )
        VerticalText(text = title.take(VERTICAL_TITLE_MAX), fontSize = fixedSp(VERTICAL_TITLE_SP * scale), fontWeight = FontWeight.SemiBold)
    }
}

// One character per line, with the long-vowel mark and dashes turned upright.
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
private fun VerticalText(text: String, fontSize: TextUnit, fontWeight: FontWeight, modifier: Modifier = Modifier) {
    val upright = text.map { VERTICAL_FORMS[it] ?: it }.joinToString(separator = "\n")
    Text(
        text = upright,
        fontSize = fontSize,
        lineHeight = fontSize * 1.08f,
        fontFamily = FontFamily.Serif,
        fontWeight = fontWeight,
        textAlign = TextAlign.Center,
        modifier = modifier,
    )
}

@Suppress("FunctionName") // Composables are PascalCase.
@Composable
private fun HorizontalJacketText(title: String, author: String, scale: Float) {
    // A word longer than the jacket is wide shrinks the title rather than breaking mid-word.
    val longestWord = title.split(' ').maxOfOrNull { it.length } ?: 1
    val fit = (WORD_FIT / longestWord).coerceAtMost(maximumValue = 1f)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxSize().padding(horizontal = (6 * scale).dp, vertical = (10 * scale).dp),
    ) {
        Text(
            text = title,
            fontSize = fixedSp(TITLE_SP * scale * fit),
            lineHeight = fixedSp(TITLE_LINE_SP * scale * fit),
            fontFamily = FontFamily.Serif,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            maxLines = HORIZONTAL_TITLE_LINES,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = author.substringAfterLast(' '),
            fontSize = fixedSp(AUTHOR_SP * scale),
            letterSpacing = 0.08.em,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

// The jacket colours: a stable pick among the theme's tonal containers.
@Composable
private fun jacketColors(seed: String): Pair<Color, Color> {
    val scheme = MaterialTheme.colorScheme
    val options =
        listOf(
            scheme.primaryContainer to scheme.onPrimaryContainer,
            scheme.tertiaryContainer to scheme.onTertiaryContainer,
            scheme.secondaryContainer to scheme.onSecondaryContainer,
            scheme.surfaceContainerHighest to scheme.onSurface,
            scheme.primary to scheme.onPrimary,
            scheme.tertiary to scheme.onTertiary,
        )
    return options[Math.floorMod(seed.hashCode(), options.size)]
}

/** Five pips, the first [level] filled: the book's rung on the ladder. */
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
internal fun LevelPips(level: Int, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.primary) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        modifier = modifier.semantics { contentDescription = "Level $level of $LEVELS" },
    ) {
        repeat(LEVELS) { index ->
            Box(
                Modifier
                    .size(6.dp)
                    .background(color = if (index < level) color else color.copy(alpha = PIP_OFF_ALPHA), shape = CircleShape),
            )
        }
    }
}

/** The level's pips, name and band on one line: "●●●○○ Intermediate · B2". */
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
internal fun LevelLine(
    level: Int,
    profile: LibraryProfile,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier,
    ) {
        LevelPips(level = level)
        // Non-breaking spaces: at large font scales the label wraps whole, never "Advanced ·" / "C1".
        Text(
            text = "${LibraryLevel.from(level).title}\u00A0·\u00A0${profile.band(level)}",
            style = MaterialTheme.typography.labelMedium,
            color = color,
        )
    }
}

/** An author's initial in a circle, for author rows and the author page. */
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
internal fun Monogram(author: CatalogAuthor, size: Dp, modifier: Modifier = Modifier) {
    val (container, content) = jacketColors(author.id)
    Surface(shape = CircleShape, color = container, contentColor = content, modifier = modifier.size(size)) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = author.name.take(1),
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.SemiBold,
                fontSize = fixedSp(size.value * MONOGRAM_SHARE),
            )
        }
    }
}

// Characters that lie down in a column of horizontal glyphs; their upright forms.
private val VERTICAL_FORMS =
    mapOf('ー' to '丨', '－' to '丨', '—' to '丨', '…' to '︙', '、' to '︑', '。' to '︒', '「' to '﹁', '」' to '﹂')

/** The way into the Public Library from the user's books: "Free classics in Japanese". */
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
internal fun PublicLibraryCard(languageName: String, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        onClick = onOpen,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
        ) {
            Icon(imageVector = Icons.Outlined.LocalLibrary, contentDescription = null, modifier = Modifier.size(28.dp))
            Column(Modifier.weight(1f)) {
                Text(text = "Public library", style = MaterialTheme.typography.titleMedium)
                Text(
                    text = "Free classics written in $languageName, sorted from first book to masterpiece",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            Icon(imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
        }
    }
}

// Type on jackets and monograms is part of the picture: sized in dp so the user's font scale doesn't
// overflow it (the jacket's content description carries the title for accessibility).
@Composable
@ReadOnlyComposable
private fun fixedSp(dp: Float): TextUnit = with(LocalDensity.current) { dp.dp.toSp() }
