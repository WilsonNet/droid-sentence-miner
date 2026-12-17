package io.github.wilsonnet.droidsentenceminer.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.wilsonnet.droidsentenceminer.ebook.EbookLibrary
import io.github.wilsonnet.droidsentenceminer.lang.LanguageModule
import io.github.wilsonnet.droidsentenceminer.library.CatalogBook
import io.github.wilsonnet.droidsentenceminer.library.LibraryCatalog
import io.github.wilsonnet.droidsentenceminer.library.LibraryLevel
import io.github.wilsonnet.droidsentenceminer.library.LibraryProfile
import io.github.wilsonnet.droidsentenceminer.library.PublicLibrary
import io.github.wilsonnet.droidsentenceminer.library.SourceRef

private const val HERO_JACKET = 120
private const val SUMMARY_LINES = 2
private const val NUMERAL_SIZE = 44
private const val SHELF_PREVIEW = 12
private const val TITLE_LINES = 2

/**
 * What a library screen can ask for: get or open a book, show a book, an author, a level or search.
 *
 * @property onGet downloads a curated book.
 * @property onGetHit downloads a search result.
 * @property onOpen opens a library book in the reader.
 * @property onBook shows a curated book's sheet.
 * @property onAuthor opens an author's page.
 * @property onLevel opens a level's page.
 * @property onSearch opens search, with a query or empty.
 */
@Immutable
data class LibraryActions(
    val onGet: (CatalogBook) -> Unit,
    val onGetHit: (SourceRef) -> Unit,
    val onOpen: (Long) -> Unit,
    val onBook: (CatalogBook) -> Unit,
    val onAuthor: (String) -> Unit,
    val onLevel: (Int) -> Unit,
    val onSearch: (String) -> Unit,
)

/**
 * The Public Library: public-domain books in the study [language], set out as a ladder of five
 * levels under today's pick and the language's authors; level, author and search pages; a sheet
 * per book. Downloaded books open in the reader through [onOpenBook].
 */
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
fun PublicLibraryScreen(
    language: LanguageModule,
    onBack: () -> Unit,
    onOpenBook: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val library = remember { PublicLibrary.from(context) }
    val profile = language.library
    val catalog by produceState<LibraryCatalog?>(initialValue = null, language.code) {
        value = library.catalogs.catalog(language.code)
        library.catalogs.refresh(language.code)?.let { value = it }
    }
    val books by remember {
        EbookLibrary
            .from(context)
            .db
            .dao()
            .observeBooks()
    }.collectAsState(initial = emptyList())
    val downloads by library.downloads.state.collectAsState()
    val owned = books.mapNotNull { book -> book.sourceKey?.let { it to book.id } }.toMap()
    val shelf = LibraryShelfState(owned = owned, downloads = downloads)
    val shown = catalog
    if (profile == null || shown == null) {
        LibraryLoading(onBack = onBack, modifier = modifier)
    } else {
        LibraryNavigator(
            catalog = shown,
            profile = profile,
            shelf = shelf,
            language = language,
            onBack = onBack,
            onOpenBook = onOpenBook,
            modifier = modifier,
        )
    }
}

@Suppress("FunctionName") // Composables are PascalCase.
@Composable
private fun LibraryLoading(onBack: () -> Unit, modifier: Modifier = Modifier) {
    BackHandler(onBack = onBack)
    Column(modifier.fillMaxSize()) {
        LibraryTopBar(title = "Public library", subtitle = null, onBack = onBack, onSearch = null)
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) { CircularProgressIndicator() }
    }
}

// Home, a level, an author or search, with a back stack, and the open book's sheet on top.
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
private fun LibraryNavigator(
    catalog: LibraryCatalog,
    profile: LibraryProfile,
    shelf: LibraryShelfState,
    language: LanguageModule,
    onBack: () -> Unit,
    onOpenBook: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val library = remember { PublicLibrary.from(context) }
    var route by rememberSaveable { mutableStateOf("") }
    var sheetBookId by rememberSaveable { mutableStateOf<String?>(null) }
    val stack = remember { mutableListOf<String>() }
    val go = { next: String ->
        stack += route
        route = next
        sheetBookId = null
    }
    val back = {
        if (stack.isEmpty() && route.isNotEmpty()) {
            route = ""
        } else if (stack.isNotEmpty()) {
            route = stack.removeAt(stack.lastIndex)
        }
    }
    BackHandler(enabled = route.isNotEmpty(), onBack = back)
    BackHandler(enabled = route.isEmpty(), onBack = onBack)
    val actions =
        LibraryActions(
            onGet = { book -> library.get(language = language, catalog = catalog, book = book) },
            onGetHit = { ref -> library.get(language = language, ref = ref) },
            onOpen = onOpenBook,
            onBook = { sheetBookId = it.id },
            onAuthor = { go("author:$it") },
            onLevel = { go("level:$it") },
            onSearch = { go("search:$it") },
        )
    val routeParts = route.split(':', limit = 2)
    val argument = routeParts.getOrElse(1) { "" }
    when (routeParts[0]) {
        "level" -> {
            LevelPage(
                level = argument.toIntOrNull() ?: 1,
                catalog = catalog,
                profile = profile,
                actions = actions,
                onBack = back,
                modifier = modifier,
            )
        }

        "author" -> {
            AuthorPage(
                authorId = argument,
                catalog = catalog,
                profile = profile,
                shelf = shelf,
                actions = actions,
                onBack = back,
                modifier = modifier,
            )
        }

        "search" -> {
            LibrarySearchPage(
                initialQuery = argument,
                language = language,
                catalog = catalog,
                profile = profile,
                shelf = shelf,
                actions = actions,
                onBack = back,
                modifier = modifier,
            )
        }

        else -> {
            LibraryHome(
                catalog = catalog,
                profile = profile,
                language = language,
                shelf = shelf,
                actions = actions,
                onBack = onBack,
                modifier = modifier,
            )
        }
    }
    val sheetBook = sheetBookId?.let { id -> catalog.books.firstOrNull { it.id == id } }
    if (sheetBook != null) {
        BookSheet(
            book = sheetBook,
            catalog = catalog,
            profile = profile,
            shelf = shelf,
            actions = actions,
            onDismiss = { sheetBookId = null },
        )
    }
}

/** A library page's top bar: back, title (and a line under it), and search. */
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
internal fun LibraryTopBar(title: String, subtitle: String?, onBack: () -> Unit, onSearch: (() -> Unit)?, modifier: Modifier = Modifier) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 4.dp)) {
        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (onSearch != null) {
            IconButton(onClick = onSearch) { Icon(Icons.Default.Search, contentDescription = "Search all books") }
        }
    }
}

// The ladder: today's pick, the authors, then levels 1 to 5, each a shelf of its shortest books.
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
private fun LibraryHome(
    catalog: LibraryCatalog,
    profile: LibraryProfile,
    language: LanguageModule,
    shelf: LibraryShelfState,
    actions: LibraryActions,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val pick = remember(catalog) { PublicLibrary.pickOfTheDay(catalog) }
    LazyColumn(modifier = modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 32.dp)) {
        item {
            LibraryTopBar(
                title = "Public library",
                subtitle = "${catalog.books.size} ${language.displayName} classics in five levels",
                onBack = onBack,
                onSearch = { actions.onSearch("") },
            )
        }
        if (pick != null) {
            item {
                Text(
                    text = "Today's pick",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp),
                )
            }
            item { PickCard(book = pick, catalog = catalog, profile = profile, shelf = shelf, actions = actions) }
        }
        LibraryLevel.entries.forEach { level ->
            val books = catalog.level(level.number)
            if (books.isNotEmpty()) {
                item(key = "level-${level.number}") {
                    LevelShelf(level = level, books = CatalogBooks(books), catalog = catalog, profile = profile, actions = actions)
                }
            }
        }
        item { AuthorsRow(catalog = catalog, onAuthor = actions.onAuthor) }
        item { SourceNote(profile = profile) }
    }
}

// Today's pick, the one filled card on the page: jacket, title, author, level and Get, then the summary.
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
private fun PickCard(
    book: CatalogBook,
    catalog: LibraryCatalog,
    profile: LibraryProfile,
    shelf: LibraryShelfState,
    actions: LibraryActions,
) {
    val author = catalog.author(book.author)?.name.orEmpty()
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = scheme.primaryContainer,
        contentColor = scheme.onPrimaryContainer,
        onClick = { actions.onBook(book) },
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(16.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Jacket(
                    book = book,
                    author = author,
                    isVertical = profile.isVerticalTitle,
                    width = HERO_JACKET.dp,
                    colors = JacketColors(container = scheme.surface, content = scheme.onSurface),
                )
                PickHeading(book = book, author = author, profile = profile, shelf = shelf, actions = actions)
            }
            Text(
                text = book.summaryEn ?: book.summary,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = SUMMARY_LINES,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Suppress("FunctionName") // Composables are PascalCase.
@Composable
private fun RowScope.PickHeading(
    book: CatalogBook,
    author: String,
    profile: LibraryProfile,
    shelf: LibraryShelfState,
    actions: LibraryActions,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
        Text(
            text = book.title,
            style = MaterialTheme.typography.titleLarge,
            fontFamily = FontFamily.Serif,
            fontWeight = FontWeight.SemiBold,
        )
        Text(text = author, style = MaterialTheme.typography.bodyMedium)
        LevelLine(level = book.level, profile = profile, color = MaterialTheme.colorScheme.onPrimaryContainer)
        GetButton(
            key = book.key,
            shelf = shelf,
            onGet = { actions.onGet(book) },
            onOpen = actions.onOpen,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}

// One rung: its numeral, name, band and what to expect, then a row of its books.
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
private fun LevelShelf(
    level: LibraryLevel,
    books: CatalogBooks,
    catalog: LibraryCatalog,
    profile: LibraryProfile,
    actions: LibraryActions,
) {
    Column(Modifier.padding(top = 20.dp)) {
        LevelHeader(level = level, profile = profile, count = books.items.size, onAll = {
            actions.onLevel(level.number)
        })
        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items(books.items.take(SHELF_PREVIEW), key = { it.id }) { book ->
                ShelfBook(book = book, catalog = catalog, profile = profile, onClick = { actions.onBook(book) })
            }
        }
    }
}

/** A level's numeral, name and band, its description, and "All n" when [onAll] is given. */
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
internal fun LevelHeader(level: LibraryLevel, profile: LibraryProfile, count: Int, onAll: (() -> Unit)?, modifier: Modifier = Modifier) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp)) {
        Text(
            text = "${level.number}",
            fontSize = NUMERAL_SIZE.sp,
            lineHeight = NUMERAL_SIZE.sp,
            fontWeight = FontWeight.Light,
            fontFamily = FontFamily.Serif,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(end = 14.dp),
        )
        Column(Modifier.weight(1f)) {
            Text(text = "${level.title}\u00A0·\u00A0${profile.band(level.number)}", style = MaterialTheme.typography.titleMedium)
            Text(text = level.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (onAll != null) {
            TextButton(onClick = onAll) { Text("All $count") }
        }
    }
}

/** A jacket with its author under it, and its title too when the jacket can't show it whole. */
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
internal fun ShelfBook(
    book: CatalogBook,
    catalog: LibraryCatalog,
    profile: LibraryProfile,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val author = catalog.author(book.author)?.name.orEmpty()
    Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = modifier.width(96.dp).clickable(onClick = onClick)) {
        Jacket(book = book, author = author, isVertical = profile.isVerticalTitle)
        if (isTitleCut(title = book.title, isVertical = profile.isVerticalTitle)) {
            Text(text = book.title, style = MaterialTheme.typography.labelLarge, maxLines = TITLE_LINES, overflow = TextOverflow.Ellipsis)
        }
        Text(
            text = author,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

// Where the books come from and the copyright caveat.
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
private fun SourceNote(profile: LibraryProfile) {
    val names = profile.sources.joinToString(separator = ", ") { it.name }
    Text(
        text =
        "Books come from $names, free and in the public domain where they are published. " +
            "Copyright terms differ by country: check yours before sharing a book.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 28.dp),
    )
}
