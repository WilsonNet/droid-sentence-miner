package io.github.wilsonnet.droidsentenceminer.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.wilsonnet.droidsentenceminer.ebook.EbookEntity
import io.github.wilsonnet.droidsentenceminer.ebook.EbookTheme
import io.github.wilsonnet.droidsentenceminer.ebook.TocEntry
import java.util.Locale

private const val BAR_ALPHA = 0.97f
private const val DIVIDER_ALPHA = 0.12f
private const val TRACK_ALPHA = 0.2f
private const val PERCENT = 100f

/** The table of contents for a composable parameter (a plain List isn't stable). */
@Immutable
internal data class TocList(
    /** Entries in book order. */
    val items: List<TocEntry>,
)

/** The reader's bars, drawn in the page's own colors so the book stays the focus. */
@Suppress("FunctionName", "LongParameterList") // Composables are PascalCase; one callback per bar action.
@Composable
internal fun EbookReaderHud(
    book: EbookEntity,
    toc: TocList,
    progress: ReaderProgress,
    theme: EbookTheme,
    isVertical: Boolean,
    isVisible: Boolean,
    onBack: () -> Unit,
    onOpenSheet: (ReaderSheet) -> Unit,
    onToggleBookmark: () -> Unit,
    onSeek: (Int) -> Unit,
) {
    val background = Color(theme.background).copy(alpha = BAR_ALPHA)
    val foreground = Color(theme.foreground)
    val muted = Color(theme.muted)
    Box(Modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = isVisible,
            enter = fadeIn() + slideInVertically { -it },
            exit = fadeOut() + slideOutVertically { -it },
            modifier = Modifier.align(Alignment.TopCenter),
        ) {
            Surface(color = background, contentColor = foreground) {
                val chapter = toc.items.getOrNull(progress.chapterIndex())
                TopBarRow(
                    book = book,
                    chapter = chapter?.title.orEmpty(),
                    isBookmarked = book.bookmarkChars >= 0 && book.bookmarkChars == progress.position,
                    colors = foreground to muted,
                    onBack = onBack,
                    onOpenSheet = onOpenSheet,
                    onToggleBookmark = onToggleBookmark,
                )
            }
        }
        AnimatedVisibility(
            visible = isVisible,
            enter = fadeIn() + slideInVertically { it },
            exit = fadeOut() + slideOutVertically { it },
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            Surface(color = background, contentColor = foreground) {
                ProgressBar(progress = progress, colors = foreground to muted, isRightToLeft = isVertical, onSeek = onSeek)
            }
        }
    }
}

@Suppress("FunctionName", "LongParameterList") // Composables are PascalCase; one callback per action.
@Composable
private fun TopBarRow(
    book: EbookEntity,
    chapter: String,
    isBookmarked: Boolean,
    colors: Pair<Color, Color>,
    onBack: () -> Unit,
    onOpenSheet: (ReaderSheet) -> Unit,
    onToggleBookmark: () -> Unit,
) {
    val (foreground, muted) = colors
    Row(
        modifier =
        Modifier
            .fillMaxWidth()
            .barEdge(color = foreground, isBottom = true)
            .statusBarsPadding()
            .padding(horizontal = 4.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to your books")
        }
        Column(Modifier.weight(1f)) {
            Text(text = book.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (chapter.isNotEmpty()) {
                Text(
                    text = chapter,
                    style = MaterialTheme.typography.labelMedium,
                    color = muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        IconButton(onClick = { onOpenSheet(ReaderSheet.CONTENTS) }) {
            Icon(Icons.AutoMirrored.Filled.List, contentDescription = "Contents and bookmark")
        }
        IconButton(onClick = onToggleBookmark) {
            Icon(
                imageVector = if (isBookmarked) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                contentDescription = if (isBookmarked) "Remove the bookmark" else "Bookmark this page",
            )
        }
        IconButton(onClick = { onOpenSheet(ReaderSheet.SETTINGS) }) {
            Icon(Icons.Default.FormatSize, contentDescription = "Reader settings")
        }
    }
}

// Percentage, characters and page, over a slider that jumps anywhere in the book (right to left for
// tategaki, like the book's pages). [colors] = text and secondary text.
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
private fun ProgressBar(progress: ReaderProgress, colors: Pair<Color, Color>, isRightToLeft: Boolean, onSeek: (Int) -> Unit) {
    val (foreground, muted) = colors
    var dragging by remember { mutableStateOf<Float?>(null) }
    val total = progress.total.coerceAtLeast(1)
    val fraction = dragging ?: (progress.position.toFloat() / total).coerceIn(minimumValue = 0f, maximumValue = 1f)
    Column(
        modifier =
        Modifier
            .fillMaxWidth()
            .barEdge(color = foreground, isBottom = false)
            .navigationBarsPadding()
            .padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 4.dp),
        verticalArrangement = Arrangement.spacedBy(0.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "%.1f%%".format(Locale.ROOT, fraction * PERCENT),
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.weight(1f),
            )
            val chars = "${number((fraction * total).toInt())} / ${number(progress.total)}"
            val pages = if (progress.pages > 0) " · ${progress.page + 1} / ${progress.pages}" else ""
            CompositionLocalProvider(LocalContentColor provides muted) {
                Text(text = chars + pages, style = MaterialTheme.typography.labelMedium)
            }
        }
        val direction = if (isRightToLeft) LayoutDirection.Rtl else LayoutDirection.Ltr
        CompositionLocalProvider(LocalLayoutDirection provides direction) {
            SeekSlider(fraction = fraction, foreground = foreground, onDrag = { dragging = it }) {
                dragging?.let { onSeek((it * progress.total).toInt()) }
                dragging = null
            }
        }
    }
}

@Suppress("FunctionName") // Composables are PascalCase.
@Composable
private fun SeekSlider(fraction: Float, foreground: Color, onDrag: (Float) -> Unit, onDone: () -> Unit) {
    Slider(
        value = fraction,
        onValueChange = onDrag,
        onValueChangeFinished = onDone,
        colors =
        SliderDefaults.colors(
            thumbColor = foreground,
            activeTrackColor = foreground,
            inactiveTrackColor = foreground.copy(alpha = TRACK_ALPHA),
        ),
    )
}

// A hairline on the bar's edge that faces the page.
private fun Modifier.barEdge(color: Color, isBottom: Boolean): Modifier {
    val edged =
        drawBehind {
            val y = if (isBottom) size.height else 0f
            drawLine(color = color.copy(alpha = DIVIDER_ALPHA), start = Offset(0f, y), end = Offset(size.width, y))
        }
    return edged
}
