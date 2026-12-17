package io.github.wilsonnet.droidsentenceminer.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.wilsonnet.droidsentenceminer.library.BookGenre
import io.github.wilsonnet.droidsentenceminer.library.CatalogBook
import io.github.wilsonnet.droidsentenceminer.library.LibraryCatalog
import io.github.wilsonnet.droidsentenceminer.library.LibraryLevel
import io.github.wilsonnet.droidsentenceminer.library.LibraryProfile

private const val GRID_CELL = 100
private const val ROW_JACKET = 56
private const val MONOGRAM = 72

/** One level: what to expect, a genre filter, and every book in it, shortest first. */
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
internal fun LevelPage(
    level: Int,
    catalog: LibraryCatalog,
    profile: LibraryProfile,
    actions: LibraryActions,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val rung = LibraryLevel.from(level)
    val books = remember(catalog, level) { catalog.level(level) }
    val genres = remember(books) { books.map { it.genre }.distinct() }
    var genre by rememberSaveable { mutableStateOf<String?>(null) }
    val shown = books.filter { genre == null || it.genre == genre }
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = GRID_CELL.dp),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 32.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = modifier.fillMaxSize(),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                LibraryTopBar(
                    title = rung.title,
                    subtitle = "Level $level of ${LibraryLevel.entries.size} · ${profile.band(level)} · ${books.size} books",
                    onBack = onBack,
                    onSearch = { actions.onSearch("") },
                )
                Text(
                    text = rung.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (genres.size > 1) {
                    GenreChips(books = CatalogBooks(books), selected = genre, onSelect = {
                        genre = it
                    })
                }
            }
        }
        items(shown, key = { it.id }) { book ->
            ShelfBook(book = book, catalog = catalog, profile = profile, onClick = { actions.onBook(book) })
        }
    }
}

@Suppress("FunctionName") // Composables are PascalCase.
@Composable
private fun GenreChips(books: CatalogBooks, selected: String?, onSelect: (String?) -> Unit) {
    val genres = remember(books) { books.items.map { it.genre }.distinct() }
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        item { FilterChip(selected = selected == null, onClick = { onSelect(null) }, label = { Text("All") }) }
        items(genres) { id ->
            FilterChip(
                selected = selected == id,
                onClick = { onSelect(if (selected == id) null else id) },
                label = { Text(BookGenre.labelOf(id)) },
            )
        }
    }
}

/**
 * An author: monogram, names and years, the biography in the language and in English, their
 * curated works from the easiest to the hardest, and a search for the rest at the source.
 */
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
internal fun AuthorPage(
    authorId: String,
    catalog: LibraryCatalog,
    profile: LibraryProfile,
    shelf: LibraryShelfState,
    actions: LibraryActions,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val author = catalog.author(authorId)
    val works = remember(catalog, authorId) { catalog.worksOf(authorId) }
    LazyColumn(modifier = modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 32.dp)) {
        item {
            LibraryTopBar(title = "", subtitle = null, onBack = onBack, onSearch = {
                actions.onSearch("")
            })
        }
        if (author != null) {
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    Monogram(author = author, size = MONOGRAM.dp)
                    Column {
                        Text(
                            text = author.name,
                            style = MaterialTheme.typography.headlineSmall,
                            fontFamily = FontFamily.Serif,
                            fontWeight = FontWeight.SemiBold,
                        )
                        val aside = listOfNotNull(author.reading, author.latin).joinToString(separator = " · ")
                        if (aside.isNotEmpty()) {
                            Text(
                                text = aside,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(
                            text = yearsOf(author),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    Text(text = author.bio, style = MaterialTheme.typography.bodyLarge)
                    author.bioEn?.takeIf { it != author.bio }?.let { english ->
                        Text(
                            text = english,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            item {
                Text(
                    text = "Works",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp),
                )
            }
            items(works, key = { it.id }) { book ->
                WorkRow(book = book, catalog = catalog, profile = profile, shelf = shelf, actions = actions)
            }
            item {
                val sources = profile.sources.joinToString(separator = " and ") { it.name }
                OutlinedButton(
                    onClick = { actions.onSearch(author.name) },
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp),
                ) {
                    Icon(Icons.Default.Search, contentDescription = null)
                    Text(text = "More by ${author.name} in $sources", modifier = Modifier.padding(start = 8.dp))
                }
            }
        }
    }
}

/** A curated book as a row: small jacket, title, level, length and Get. */
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
internal fun WorkRow(
    book: CatalogBook,
    catalog: LibraryCatalog,
    profile: LibraryProfile,
    shelf: LibraryShelfState,
    actions: LibraryActions,
    modifier: Modifier = Modifier,
) {
    val author = catalog.author(book.author)?.name.orEmpty()
    val open = { actions.onBook(book) }
    val rowModifier = modifier.fillMaxWidth().clickable(onClick = open).padding(horizontal = 16.dp, vertical = 8.dp)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        modifier = rowModifier,
    ) {
        Jacket(book = book, author = author, isVertical = profile.isVerticalTitle, width = ROW_JACKET.dp)
        Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.weight(1f)) {
            Text(text = book.title, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
            LevelLine(level = book.level, profile = profile)
            Text(
                text = lengthLabel(metrics = book.metrics, profile = profile),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        GetButton(key = book.key, shelf = shelf, onGet = {
            actions.onGet(book)
        }, onOpen = actions.onOpen, isCompact = true)
    }
}
