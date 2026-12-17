package io.github.wilsonnet.droidsentenceminer.ui.screens

import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import io.github.wilsonnet.droidsentenceminer.library.BookGenre
import io.github.wilsonnet.droidsentenceminer.library.CatalogBook
import io.github.wilsonnet.droidsentenceminer.library.DownloadState
import io.github.wilsonnet.droidsentenceminer.library.LibraryCatalog
import io.github.wilsonnet.droidsentenceminer.library.LibraryLevel
import io.github.wilsonnet.droidsentenceminer.library.LibraryProfile
import io.github.wilsonnet.droidsentenceminer.library.SourceRef
import java.time.LocalDate

private const val PERCENT = 100
private const val SHEET_JACKET = 112

/**
 * What the library screens know of the user's books and downloads.
 *
 * @property owned library book IDs by source key, for books already downloaded.
 * @property downloads running and failed downloads by source key.
 */
@Immutable
data class LibraryShelfState(val owned: Map<String, Long>, val downloads: Map<String, DownloadState>)

/**
 * Get, its progress, or Open: one button for a book wherever it is shown.
 */
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
internal fun GetButton(
    key: String,
    shelf: LibraryShelfState,
    onGet: () -> Unit,
    onOpen: (Long) -> Unit,
    modifier: Modifier = Modifier,
    isCompact: Boolean = false,
) {
    val owned = shelf.owned[key]
    val state = shelf.downloads[key]
    when {
        owned != null -> {
            FilledTonalButton(onClick = { onOpen(owned) }, modifier = modifier) {
                Icon(Icons.AutoMirrored.Filled.MenuBook, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Open")
            }
        }

        state is DownloadState.Running -> {
            OutlinedButton(onClick = {}, enabled = false, modifier = modifier) {
                DownloadProgress(state = state)
                if (!isCompact) {
                    Spacer(Modifier.width(8.dp))
                    Text(text = state.progress?.let { "${(it * PERCENT).toInt()} %" } ?: "Preparing")
                }
            }
        }

        state is DownloadState.Failed -> {
            Button(onClick = onGet, modifier = modifier) {
                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Retry")
            }
        }

        else -> {
            Button(onClick = onGet, modifier = modifier) {
                Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Get")
            }
        }
    }
}

@Suppress("FunctionName") // Composables are PascalCase.
@Composable
private fun DownloadProgress(state: DownloadState.Running) {
    val progress = state.progress
    if (progress == null) {
        CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
    } else {
        CircularProgressIndicator(progress = { progress }, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
    }
}

/**
 * A curated book: jacket, level and why, length, the summary in the language and in English,
 * Get or Open, and the book's page at its source.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
internal fun BookSheet(
    book: CatalogBook,
    catalog: LibraryCatalog,
    profile: LibraryProfile,
    shelf: LibraryShelfState,
    actions: LibraryActions,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier =
            Modifier
                .verticalScroll(rememberScrollState())
                .padding(start = 24.dp, end = 24.dp, bottom = 24.dp)
                .navigationBarsPadding(),
        ) {
            SheetHeader(book = book, catalog = catalog, profile = profile, onAuthor = actions.onAuthor)
            SheetActions(book = book, catalog = catalog, profile = profile, shelf = shelf, actions = actions)
            Text(text = book.summary, style = MaterialTheme.typography.bodyLarge)
            book.summaryEn?.takeIf { it != book.summary }?.let { english ->
                Text(text = english, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            HorizontalDivider()
            WhyThisLevel(book = book)
            CopyrightNote(book = book, catalog = catalog, profile = profile)
        }
    }
}

@Suppress("FunctionName") // Composables are PascalCase.
@Composable
private fun SheetHeader(book: CatalogBook, catalog: LibraryCatalog, profile: LibraryProfile, onAuthor: (String) -> Unit) {
    val author = catalog.author(book.author)
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Jacket(book = book, author = author?.name.orEmpty(), isVertical = profile.isVerticalTitle, width = SHEET_JACKET.dp)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = book.title,
                style = MaterialTheme.typography.headlineSmall,
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.SemiBold,
            )
            val aside = listOfNotNull(book.reading, book.latin).joinToString(separator = " · ")
            if (aside.isNotEmpty()) {
                Text(text = aside, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (author != null) {
                Text(
                    text = "${author.name}  ${yearsOf(author)}",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.clickable { onAuthor(author.id) }.padding(vertical = 4.dp),
                )
            }
            LevelLine(level = book.level, profile = profile)
            Text(
                text = "${BookGenre.labelOf(book.genre)} · ${lengthLabel(metrics = book.metrics, profile = profile)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Suppress("FunctionName") // Composables are PascalCase.
@Composable
private fun SheetActions(
    book: CatalogBook,
    catalog: LibraryCatalog,
    profile: LibraryProfile,
    shelf: LibraryShelfState,
    actions: LibraryActions,
) {
    val context = LocalContext.current
    val ref = SourceRef.from(book = book, author = catalog.author(book.author), language = catalog.language)
    val page = profile.source(book.source)?.pageOf(ref)
    val failure = shelf.downloads[book.key] as? DownloadState.Failed
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GetButton(key = book.key, shelf = shelf, onGet = { actions.onGet(book) }, onOpen = actions.onOpen)
            if (page != null) {
                TextButton(onClick = { context.startActivity(Intent(Intent.ACTION_VIEW, page.toUri())) }) {
                    Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(profile.source(book.source)?.name ?: book.source)
                }
            }
        }
        if (failure != null) {
            Text(text = failure.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }
    }
}

@Suppress("FunctionName") // Composables are PascalCase.
@Composable
private fun WhyThisLevel(book: CatalogBook) {
    val level = LibraryLevel.from(book.level)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
        Text(text = "Why ${level.title.lowercase()}", style = MaterialTheme.typography.titleSmall)
        Text(text = level.description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        levelReasons(book.metrics).forEach { reason ->
            Text(text = "·  $reason", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

// For an author who died less than 70 years ago: free where the source is, maybe not elsewhere.
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
private fun CopyrightNote(book: CatalogBook, catalog: LibraryCatalog, profile: LibraryProfile) {
    val author = catalog.author(book.author)
    val year = LocalDate.now().year
    if (author != null && profile.isFreeAtHomeOnly(died = author.died, year = year)) {
        val source = profile.source(book.source)?.name ?: book.source
        Text(
            text =
            "Free at $source. ${author.name} died in ${author.died}, so in countries that protect books for " +
                "70 years after the author's death it stays under copyright until ${author.died + LibraryProfile.LIFE_PLUS}.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
