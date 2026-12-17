package io.github.wilsonnet.droidsentenceminer.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.wilsonnet.droidsentenceminer.AppContainer
import io.github.wilsonnet.droidsentenceminer.ebook.EbookEntity
import io.github.wilsonnet.droidsentenceminer.ebook.EbookLibrary
import io.github.wilsonnet.droidsentenceminer.ebook.ReadingDayTotal
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.Locale

private const val COVER_RATIO = 2f / 3f
private const val PERCENT = 100f
private const val CONTINUE_COVER_WIDTH = 72
private const val FINISHED = 0.995f

/** Books for a composable parameter (a plain List isn't stable). */
@Immutable
data class EbookList(
    /** The books, most recently read first. */
    val items: List<EbookEntity>,
)

/**
 * The ebook library: today's reading, the book to continue, the way into the Public Library
 * ([publicLibraryLanguage] names the study language; null when it has none), and every book as a cover.
 */
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
fun EbookLibraryScreen(
    books: EbookList,
    isLoading: Boolean,
    onOpen: (EbookEntity) -> Unit,
    modifier: Modifier = Modifier,
    publicLibraryLanguage: String? = null,
    onOpenPublicLibrary: () -> Unit = {},
) {
    val context = LocalContext.current
    val library = remember { EbookLibrary.from(context) }
    val container = remember { AppContainer.from(context) }
    val scope = rememberCoroutineScope()
    val importState by library.importState.collectAsState()
    val today by remember {
        library.db.days().observeDay(
            LocalDate.now().toString(),
        )
    }.collectAsState(initial = ReadingDayTotal(ms = 0, chars = 0))
    var deleteTarget by remember { mutableStateOf<EbookEntity?>(null) }
    val picker =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
            if (uris.isNotEmpty()) library.enqueue(uris = uris, scope = container.appScope)
        }
    // Providers label EPUBs inconsistently (Drive: octet-stream, HTMLZ: none): accept any file, the import checks it.
    val addBooks = { picker.launch(arrayOf("*/*")) }
    val continueBook = books.items.firstOrNull { it.positionChars > 0 && !isFinished(it) }

    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 100.dp),
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            LibraryHeader(
                today = today,
                importState = importState,
                isAddEnabled = !importState.isRunning,
                onAdd = addBooks,
            )
        }
        if (continueBook != null) {
            item(span = {
                GridItemSpan(maxLineSpan)
            }) { ContinueReading(book = continueBook, onOpen = { onOpen(continueBook) }) }
        }
        if (publicLibraryLanguage != null) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                PublicLibraryCard(languageName = publicLibraryLanguage, onOpen = onOpenPublicLibrary)
            }
        }
        if (books.items.isEmpty() && !isLoading && !importState.isRunning) {
            item(span = { GridItemSpan(maxLineSpan) }) { EmptyLibrary(onAdd = addBooks) }
        } else if (books.items.isNotEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Text(text = "Library", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 6.dp))
            }
        }
        items(books.items, key = { it.id }) { book ->
            BookCell(
                book = book,
                onOpen = { onOpen(book) },
                onStartOver = {
                    scope.launch {
                        library.db.dao().updatePosition(id = book.id, position = 0, readAt = book.lastReadAt)
                    }
                },
                onRemove = { deleteTarget = book },
            )
        }
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Remove “${target.title}”?") },
            text = { Text("The book, its position, bookmark and reading time are deleted from this device.") },
            confirmButton = {
                TextButton(onClick = {
                    deleteTarget = null
                    scope.launch { library.delete(target) }
                }) { Text("Remove") }
            },
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text("Cancel") } },
        )
    }
}

// Title, the add action, today's reading and the import line.
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
private fun LibraryHeader(
    today: ReadingDayTotal,
    importState: EbookLibrary.ImportState,
    isAddEnabled: Boolean,
    onAdd: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "Books",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onAdd, enabled = isAddEnabled) {
                Icon(Icons.Default.Add, contentDescription = "Add books")
            }
        }
        if (today.ms > 0) {
            Text(
                text = "Today · ${duration(today.ms)} · ${number(today.chars)} characters",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        ImportLine(importState)
    }
}

@Suppress("FunctionName") // Composables are PascalCase.
@Composable
private fun ImportLine(state: EbookLibrary.ImportState) {
    if (state.isRunning) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
            CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
            Spacer(Modifier.width(10.dp))
            val counter = if (state.total > 1) " (${state.current} of ${state.total})" else ""
            Text(
                text = "Adding ${state.name}$counter",
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
    state.failures.forEach { failure ->
        Text(text = "Could not add $failure", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
    }
}

// The last book in progress, wide, with its position.
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
private fun ContinueReading(book: EbookEntity, onOpen: () -> Unit) {
    Surface(
        onClick = onOpen,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Cover(book = book, modifier = Modifier.width(CONTINUE_COVER_WIDTH.dp))
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Continue reading",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = book.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (book.author.isNotEmpty()) {
                    Text(
                        text = book.author,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                ProgressLine(book = book, isDetailed = true)
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
private fun BookCell(book: EbookEntity, onOpen: () -> Unit, onStartOver: () -> Unit, onRemove: () -> Unit) {
    var isMenuOpen by remember { mutableStateOf(false) }
    Box {
        Column(
            modifier = Modifier.combinedClickable(onClick = onOpen, onLongClick = { isMenuOpen = true }),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Cover(book = book, modifier = Modifier.fillMaxWidth())
            Text(
                text = book.title,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            ProgressLine(book = book, isDetailed = false)
        }
        DropdownMenu(expanded = isMenuOpen, onDismissRequest = { isMenuOpen = false }) {
            DropdownMenuItem(
                text = { Text("Start over") },
                enabled = book.positionChars > 0,
                onClick = {
                    isMenuOpen = false
                    onStartOver()
                },
            )
            DropdownMenuItem(
                text = { Text("Remove from library") },
                onClick = {
                    isMenuOpen = false
                    onRemove()
                },
            )
        }
    }
}

// A thin bar and the percentage (or "New"); the detailed form adds characters and time read.
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
private fun ProgressLine(book: EbookEntity, isDetailed: Boolean) {
    val fraction = progressOf(book)
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (fraction > 0f) {
            LinearProgressIndicator(
                progress = { fraction },
                modifier = Modifier.fillMaxWidth().height(3.dp),
                drawStopIndicator = {},
                gapSize = 0.dp,
            )
        }
        val percent = if (fraction > 0f) "%.1f%%".format(Locale.ROOT, fraction * PERCENT) else "New"
        val details =
            if (isDetailed && book.totalChars > 0) {
                " · ${number(
                    book.positionChars,
                )} / ${number(book.totalChars)}" +
                    if (book.readMs > 0) " · ${duration(book.readMs)} read" else ""
            } else {
                ""
            }
        Text(
            text = percent + details,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

// The cover thumbnail, or the title set on a plain board when the book has none.
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
private fun Cover(book: EbookEntity, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val path = book.coverPath
    val image by produceState<ImageBitmap?>(initialValue = null, path) {
        value = path?.let { EbookLibrary.from(context).loadCover(it)?.asImageBitmap() }
    }
    val shape = RoundedCornerShape(6.dp)
    val shown = image
    if (shown != null) {
        Image(
            bitmap = shown,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = modifier.aspectRatio(COVER_RATIO).clip(shape),
        )
    } else {
        Surface(shape = shape, color = MaterialTheme.colorScheme.secondaryContainer, modifier = modifier.aspectRatio(COVER_RATIO)) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(10.dp)) {
                Text(
                    text = book.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontFamily = FontFamily.Serif,
                    textAlign = TextAlign.Center,
                    maxLines = 5,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Suppress("FunctionName") // Composables are PascalCase.
@Composable
private fun EmptyLibrary(onAdd: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(top = 32.dp, bottom = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Filled.MenuBook,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(40.dp),
        )
        Text(text = "No books yet", style = MaterialTheme.typography.titleLarge)
        Text(
            text =
            "Add DRM-free EPUB or HTMLZ books from your files or Google Drive, and tap any word to look it up " +
                "and mine it with its sentence. Reading a paper book? Tap Snap to photograph a page.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Button(onClick = onAdd) {
            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Add books")
        }
    }
}

private fun progressOf(book: EbookEntity): Float {
    val total = book.totalChars.coerceAtLeast(1)
    return (book.positionChars.toFloat() / total).coerceIn(minimumValue = 0f, maximumValue = 1f)
}

// The position is the first character on screen, so the last page never reaches the total.
private fun isFinished(book: EbookEntity): Boolean =
    book.totalChars > 0 && book.positionChars >= book.totalChars * FINISHED
