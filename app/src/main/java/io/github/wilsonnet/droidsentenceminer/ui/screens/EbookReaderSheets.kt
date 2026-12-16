package io.github.wilsonnet.droidsentenceminer.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.wilsonnet.droidsentenceminer.ebook.EbookEntity
import io.github.wilsonnet.droidsentenceminer.ebook.EbookFont
import io.github.wilsonnet.droidsentenceminer.ebook.EbookFurigana
import io.github.wilsonnet.droidsentenceminer.ebook.EbookLayout
import io.github.wilsonnet.droidsentenceminer.ebook.EbookSettings
import io.github.wilsonnet.droidsentenceminer.ebook.EbookWriting
import java.util.Locale
import kotlin.enums.EnumEntries
import kotlin.math.roundToInt

private const val PERCENT = 100f
private const val INDENT_PER_LEVEL = 16
private const val MS_PER_HOUR = 3_600_000.0
private const val MIN_SPEED_MS = 300_000L
private const val LINE_HEIGHT_STEPS = 12
private const val TENTHS = 10f

/** The open sheet: reader settings, or contents with the bookmark and reading statistics. */
@Suppress("FunctionName", "LongParameterList") // Composables are PascalCase; the sheets share the reader's state.
@Composable
internal fun EbookReaderSheets(
    sheet: ReaderSheet,
    settings: EbookSettings,
    book: EbookEntity,
    toc: TocList,
    progress: ReaderProgress,
    onDismiss: () -> Unit,
    onSettings: (EbookSettings) -> Unit,
    onGoTo: (Int) -> Unit,
) {
    when (sheet) {
        ReaderSheet.SETTINGS -> {
            ReaderSheetFrame(onDismiss = onDismiss) { SettingsContent(settings = settings, onChange = onSettings) }
        }

        ReaderSheet.CONTENTS -> {
            ReaderSheetFrame(onDismiss = onDismiss) {
                ContentsContent(book = book, toc = toc, progress = progress, onGoTo = onGoTo)
            }
        }

        ReaderSheet.NONE -> {
            // Nothing over the page.
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
private fun ReaderSheetFrame(onDismiss: () -> Unit, content: @Composable () -> Unit) {
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = state) {
        Box(Modifier.navigationBarsPadding()) { content() }
    }
}

@Suppress("FunctionName") // Composables are PascalCase.
@Composable
private fun SettingsContent(settings: EbookSettings, onChange: (EbookSettings) -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(text = "Reader settings", style = MaterialTheme.typography.titleLarge)
        ThemeSwatches(selected = settings.theme) { onChange(settings.copy(theme = it)) }
        ReaderSectionTitle("Layout")
        ReaderFieldLabel("Text direction")
        ChoiceSegments(
            entries = EbookWriting.entries,
            selected = settings.writing,
            label = { it.label },
        ) { onChange(settings.copy(writing = it)) }
        ReaderFieldLabel("Turning")
        ChoiceSegments(
            entries = EbookLayout.entries,
            selected = settings.layout,
            label = { it.label },
        ) { onChange(settings.copy(layout = it)) }
        ReaderSectionTitle("Text")
        ChoiceSegments(entries = EbookFont.entries, selected = settings.font, label = {
            it.label
        }) { onChange(settings.copy(font = it)) }
        TextSliders(settings = settings, onChange = onChange)
        ReaderFieldLabel("Furigana")
        ChoiceSegments(
            entries = EbookFurigana.entries,
            selected = settings.furigana,
            label = { it.label },
        ) { onChange(settings.copy(furigana = it)) }
        SettingToggleRow(
            title = "Volume keys turn pages",
            subtitle = "Volume down goes forward, volume up goes back",
            checked = settings.isVolumeKeyPaging,
            onCheckedChange = { onChange(settings.copy(isVolumeKeyPaging = it)) },
        )
    }
}

@Suppress("FunctionName") // Composables are PascalCase.
@Composable
private fun TextSliders(settings: EbookSettings, onChange: (EbookSettings) -> Unit) {
    Column {
        LabeledSlider(
            label = "Size",
            value = "${settings.fontSize}",
            position = settings.fontSize.toFloat(),
            range = EbookSettings.MIN_FONT_SIZE.toFloat()..EbookSettings.MAX_FONT_SIZE.toFloat(),
            steps = EbookSettings.MAX_FONT_SIZE - EbookSettings.MIN_FONT_SIZE - 1,
        ) { onChange(settings.copy(fontSize = it.roundToInt())) }
        LabeledSlider(
            label = "Line spacing",
            value = "%.1f".format(Locale.ROOT, settings.lineHeight),
            position = settings.lineHeight,
            range = EbookSettings.MIN_LINE_HEIGHT..EbookSettings.MAX_LINE_HEIGHT,
            steps = LINE_HEIGHT_STEPS,
        ) { onChange(settings.copy(lineHeight = (it * TENTHS).roundToInt() / TENTHS)) }
        LabeledSlider(
            label = "Margins",
            value = "${settings.margin}",
            position = settings.margin.toFloat(),
            range = EbookSettings.MIN_MARGIN.toFloat()..EbookSettings.MAX_MARGIN.toFloat(),
            steps = 0,
        ) { onChange(settings.copy(margin = it.roundToInt())) }
    }
}

@Suppress("FunctionName", "LongParameterList") // Composables are PascalCase; a slider's label, range and callback.
@Composable
private fun LabeledSlider(
    label: String,
    value: String,
    position: Float,
    range: ClosedFloatingPointRange<Float>,
    steps: Int,
    onChange: (Float) -> Unit,
) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ReaderFieldLabel(text = label, modifier = Modifier.weight(1f))
            Text(text = value, style = MaterialTheme.typography.labelLarge)
        }
        Slider(value = position, onValueChange = onChange, valueRange = range, steps = steps)
    }
}

@Suppress("FunctionName") // Composables are PascalCase.
@Composable
private fun <T : Enum<T>> ChoiceSegments(entries: EnumEntries<T>, selected: T, label: (T) -> String, onSelect: (T) -> Unit) {
    ReaderSegments(
        count = entries.size,
        selectedIndex = entries.indexOf(selected),
        label = { label(entries[it]) },
        onSelect = { onSelect(entries[it]) },
    )
}

@Suppress("FunctionName") // Composables are PascalCase.
@Composable
private fun ContentsContent(book: EbookEntity, toc: TocList, progress: ReaderProgress, onGoTo: (Int) -> Unit) {
    val current = progress.chapterIndex()
    LazyColumn(contentPadding = PaddingValues(bottom = 16.dp)) {
        item {
            Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(text = book.title, style = MaterialTheme.typography.titleLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                ReadingStats(book = book)
            }
        }
        if (book.bookmarkChars >= 0) {
            item {
                ContentsRow(
                    title = "Bookmark",
                    percent = percentOf(chars = book.bookmarkChars, total = progress.total),
                    depth = 0,
                    isCurrent = false,
                    isBookmark = true,
                ) { onGoTo(book.bookmarkChars) }
                HorizontalDivider(Modifier.padding(horizontal = 20.dp))
            }
        }
        itemsIndexed(toc.items) { index, entry ->
            val chars = progress.tocChars.getOrElse(index) { -1 }
            ContentsRow(
                title = entry.title,
                percent = percentOf(chars = chars, total = progress.total),
                depth = entry.depth,
                isCurrent = index == current,
                isBookmark = false,
            ) { if (chars >= 0) onGoTo(chars) }
        }
    }
}

@Suppress("FunctionName") // Composables are PascalCase.
@Composable
private fun ReadingStats(book: EbookEntity) {
    val parts = mutableListOf<String>()
    if (book.totalChars > 0) parts += "${number(book.totalChars)} characters"
    if (book.readMs > 0) parts += "${duration(book.readMs)} read"
    if (book.readMs >= MIN_SPEED_MS && book.charsRead > 0) {
        parts += "${number((book.charsRead / (book.readMs / MS_PER_HOUR)).toInt())} characters/hour"
    }
    if (parts.isNotEmpty()) {
        Text(
            text = parts.joinToString(" · "),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 8.dp),
        )
    }
}

@Suppress("FunctionName", "LongParameterList") // Composables are PascalCase; a row's text, state and action.
@Composable
private fun ContentsRow(title: String, percent: String, depth: Int, isCurrent: Boolean, isBookmark: Boolean, onClick: () -> Unit) {
    val color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
    Row(
        modifier =
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(start = (20 + depth * INDENT_PER_LEVEL).dp, end = 20.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (isBookmark) {
            Icon(
                imageVector = Icons.Default.Bookmark,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal,
            color = color,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Text(text = percent, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private fun percentOf(chars: Int, total: Int): String =
    if (chars < 0 || total <= 0) "" else "%.0f%%".format(Locale.ROOT, chars * PERCENT / total)
