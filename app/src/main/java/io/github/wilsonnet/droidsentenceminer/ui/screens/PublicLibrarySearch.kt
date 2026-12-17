package io.github.wilsonnet.droidsentenceminer.ui.screens

import android.util.Log
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.wilsonnet.droidsentenceminer.lang.LanguageModule
import io.github.wilsonnet.droidsentenceminer.library.LibraryCatalog
import io.github.wilsonnet.droidsentenceminer.library.LibraryProfile
import io.github.wilsonnet.droidsentenceminer.library.LibrarySource
import io.github.wilsonnet.droidsentenceminer.library.PublicLibrary
import io.github.wilsonnet.droidsentenceminer.library.SourceHit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import java.io.IOException

private const val TAG = "DSM-Library"

/**
 * What one source answered for a query: still searching, its books, or why it failed.
 *
 * @property source the source.
 * @property hits its books, empty while searching or after a failure.
 * @property isSearching whether the answer is still on its way.
 * @property error why the search failed, null otherwise.
 */
@Immutable
data class SourceResults(
    val source: LibrarySource,
    val hits: List<SourceHit>,
    val isSearching: Boolean,
    val error: String?,
)

/**
 * The answers of every source, in the profile's order.
 *
 * @property items one answer per source.
 */
@Immutable
data class SearchAnswers(val items: List<SourceResults>)

/**
 * Search: the curated books that match first, then what each source holds, every result with Get.
 */
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
internal fun LibrarySearchPage(
    initialQuery: String,
    language: LanguageModule,
    catalog: LibraryCatalog,
    profile: LibraryProfile,
    shelf: LibraryShelfState,
    actions: LibraryActions,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val library = remember { PublicLibrary.from(context) }
    var query by rememberSaveable { mutableStateOf(initialQuery) }
    var submitted by rememberSaveable { mutableStateOf(initialQuery) }
    var answers by remember { mutableStateOf(SearchAnswers(emptyList())) }
    val keyboard = LocalSoftwareKeyboardController.current
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (initialQuery.isEmpty()) focus.requestFocus() }
    LaunchedEffect(submitted) {
        if (submitted.isNotBlank()) {
            searchAll(library = library, profile = profile, query = submitted, language = language.code) {
                answers = it
            }
        }
    }
    val curated = remember(catalog, submitted) { PublicLibrary.searchCatalog(catalog = catalog, query = submitted) }
    LazyColumn(modifier = modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 32.dp)) {
        item {
            LibraryTopBar(
                title = "Search",
                subtitle = profile.sources.joinToString(separator = " · ") { it.name },
                onBack = onBack,
                onSearch = null,
            )
        }
        item {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                placeholder = { Text("Title or author") },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions =
                KeyboardActions(onSearch = {
                    submitted = query.trim()
                    keyboard?.hide()
                }),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).focusRequester(focus),
            )
        }
        if (curated.isNotEmpty()) {
            item { SectionTitle(text = "In the curated library") }
            items(curated, key = { "c-${it.id}" }) { book ->
                WorkRow(book = book, catalog = catalog, profile = profile, shelf = shelf, actions = actions)
            }
        }
        if (submitted.isNotBlank()) {
            answers.items.forEach { results ->
                item(key = "s-${results.source.id}") { SourceTitle(results = results) }
                items(freshHits(results = results, catalog = catalog), key = { "h-${it.ref.key}" }) { hit ->
                    HitRow(hit = hit, shelf = shelf, actions = actions)
                }
            }
        }
    }
}

@Suppress("FunctionName") // Composables are PascalCase.
@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp),
    )
}

@Suppress("FunctionName") // Composables are PascalCase.
@Composable
private fun SourceTitle(results: SourceResults) {
    Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(text = results.source.name, style = MaterialTheme.typography.titleMedium)
            if (results.isSearching) CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(14.dp))
        }
        val note =
            when {
                results.error != null -> "Couldn't reach ${results.source.name}: ${results.error}"
                !results.isSearching && results.hits.isEmpty() -> "Nothing found"
                else -> null
            }
        if (note != null) {
            Text(
                text = note,
                style = MaterialTheme.typography.bodySmall,
                color = if (results.error != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

// A source's book: title, author and its note (a translation, old kana), with Get.
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
private fun HitRow(hit: SourceHit, shelf: LibraryShelfState, actions: LibraryActions) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(text = hit.ref.title, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
            val author = hit.ref.author.takeIf { it.isNotEmpty() }
            val line = listOfNotNull(author, hit.note).joinToString(separator = " · ")
            if (line.isNotEmpty()) {
                Text(
                    text = line,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
        GetButton(key = hit.ref.key, shelf = shelf, onGet = {
            actions.onGetHit(hit.ref)
        }, onOpen = actions.onOpen, isCompact = true)
    }
}

// Searches every source at once, publishing each answer as it lands.
private suspend fun searchAll(
    library: PublicLibrary,
    profile: LibraryProfile,
    query: String,
    language: String,
    onAnswers: (SearchAnswers) -> Unit,
) {
    val pending =
        profile.sources.map { source ->
            SourceResults(source = source, hits = emptyList(), isSearching = true, error = null)
        }
    val results = pending.toMutableList()
    onAnswers(SearchAnswers(results.toList()))
    coroutineScope {
        val jobs =
            profile.sources.mapIndexed { index, source ->
                async {
                    results[index] = searchOne(library = library, source = source, query = query, language = language)
                    onAnswers(SearchAnswers(results.toList()))
                }
            }
        jobs.awaitAll()
    }
}

private suspend fun searchOne(
    library: PublicLibrary,
    source: LibrarySource,
    query: String,
    language: String,
): SourceResults {
    val answer =
        try {
            val hits = library.search(source = source, query = query, language = language)
            SourceResults(source = source, hits = hits, isSearching = false, error = null)
        } catch (e: CancellationException) {
            throw e
        } catch (e: IOException) {
            Log.w(TAG, "Search at ${source.name} failed", e)
            SourceResults(source = source, hits = emptyList(), isSearching = false, error = e.message ?: "no connection")
        } catch (e: IllegalArgumentException) {
            Log.w(TAG, "Search at ${source.name} answered something unreadable", e)
            SourceResults(source = source, hits = emptyList(), isSearching = false, error = "unexpected answer")
        }
    return answer
}

// A source's hits minus the curated books (shown above with their level) and repeats of one title by one author.
private fun freshHits(results: SourceResults, catalog: LibraryCatalog): List<SourceHit> {
    val curated = catalog.books.map { it.key }.toSet()
    val hits = results.hits.filter { it.ref.key !in curated }
    return hits.distinctBy { PublicLibrary.fold(it.ref.title) to PublicLibrary.fold(it.ref.author) }
}
