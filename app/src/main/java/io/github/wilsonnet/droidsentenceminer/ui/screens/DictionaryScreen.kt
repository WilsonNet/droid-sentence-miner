package io.github.wilsonnet.droidsentenceminer.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import io.github.wilsonnet.droidsentenceminer.AppContainer
import io.github.wilsonnet.droidsentenceminer.dict.DictImportQueue
import io.github.wilsonnet.droidsentenceminer.dict.DictionaryEntity
import io.github.wilsonnet.droidsentenceminer.dict.RecommendedDictionaries
import io.github.wilsonnet.droidsentenceminer.lang.Languages
import io.github.wilsonnet.droidsentenceminer.ui.components.READABLE_WIDTH
import kotlinx.coroutines.launch

// Two panes from here: what is installed beside what can be added.
private val TWO_PANE_WIDTH = 840.dp
private val PAGE_WIDTH = 1200.dp

// Tablets read from further away: descriptions one size up.
private val LARGE_TEXT_WIDTH = 600.dp
private val ZIP_TYPES = arrayOf("application/zip", "application/x-zip-compressed", "*/*")

// How the page's buttons reach the pickers and the confirmation, which live outside the lists.
@Immutable
private data class PageEvents(
    val onFiles: () -> Unit,
    val onDrive: () -> Unit,
    val onAdd: (() -> Unit)?,
    val onDelete: (DictionaryEntity) -> Unit,
)

/** Settings → Dictionaries: the installed ones in lookup order, then the ones to add. */
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
fun DictionaryScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val container = remember { AppContainer.from(context) }
    val actions = remember { DictionaryActions(container) }
    val page = dictionaryPage(container)
    var isDriveOpen by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<DictionaryEntity?>(null) }
    val picker =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { actions.importFiles(it) }

    if (page != null) {
        PageLayout(
            page = page,
            actions = actions,
            onFiles = { picker.launch(ZIP_TYPES) },
            onDrive = { isDriveOpen = true },
            onDelete = { deleting = it },
            modifier = modifier,
        )
        val hasDictionaries = page.installed.isNotEmpty()
        LaunchedEffect(hasDictionaries) { if (hasDictionaries) actions.checkUpdates(isQuiet = true) }
    }
    if (isDriveOpen) {
        DriveImportSheet(
            onDismiss = { isDriveOpen = false },
            onBrowseMyDrive = { picker.launch(ZIP_TYPES) },
            onInstall = { files ->
                actions.enqueue(files.map { DictImportQueue.Source.Drive(it.fileId, it.name?.removeSuffix(".zip")) })
            },
        )
    }
    deleting?.let { dictionary ->
        DeleteDialog(
            title = dictionary.title,
            onDismiss = { deleting = null },
            onConfirm = {
                deleting = null
                actions.delete(dictionary = dictionary, cacheDir = context.cacheDir)
            },
        )
    }
}

// The page's content, null until the installed dictionaries are read.
@Composable
private fun dictionaryPage(container: AppContainer): DictionaryPage? {
    val all by remember { container.db.dictionaryDao().observeAll() }.collectAsState(initial = null)
    val languageCode by container.languageChoice.collectAsState()
    val updates by container.dictUpdates.collectAsState()
    val imports by container.dictImports.state.collectAsState()
    val language = Languages.byCode(languageCode)
    return all?.let { stored ->
        // Only the study language's dictionaries are listed (and used by lookups); others stay installed.
        val installed = stored.filter { Languages.codeOfDictionary(it.sourceLanguage) == language.code }
        DictionaryPage(
            installed = installed,
            recommended = RecommendedDictionaries.forLanguage(language.code),
            updates = updates,
            imports = imports,
            hiddenCount = stored.size - installed.size,
        )
    }
}

@Suppress("FunctionName") // Composables are PascalCase.
@Composable
private fun PageLayout(
    page: DictionaryPage,
    actions: DictionaryActions,
    onFiles: () -> Unit,
    onDrive: () -> Unit,
    onDelete: (DictionaryEntity) -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    val order = remember { DictionaryOrder(listState) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(page.installed) { order.sync(page.installed) }
    BoxWithConstraints(modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        val shown = page.copy(hasLargeText = maxWidth >= LARGE_TEXT_WIDTH)
        val isTwoPane = maxWidth >= TWO_PANE_WIDTH && page.installed.isNotEmpty()
        // In one column a dozen dictionaries come before the ones to add.
        val addIndex = order.items.size + 1
        val scrollToAdd: () -> Unit = { scope.launch { listState.animateScrollToItem(addIndex) } }
        val events =
            PageEvents(
                onFiles = onFiles,
                onDrive = onDrive,
                onAdd = scrollToAdd.takeUnless { isTwoPane || page.installed.isEmpty() },
                onDelete = onDelete,
            )
        if (isTwoPane) {
            Row(Modifier.widthIn(max = PAGE_WIDTH), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PageColumn(state = listState, modifier = Modifier.weight(1f)) {
                    installedItems(page = shown, order = order, actions = actions, events = events)
                }
                PageColumn(state = rememberLazyListState(), modifier = Modifier.weight(1f)) {
                    availableItems(page = shown, actions = actions, events = events)
                }
            }
        } else {
            PageColumn(state = listState, modifier = Modifier.widthIn(max = READABLE_WIDTH)) {
                installedItems(page = shown, order = order, actions = actions, events = events)
                availableItems(page = shown, actions = actions, events = events)
            }
        }
    }
}

@Suppress("FunctionName") // Composables are PascalCase.
@Composable
private fun PageColumn(state: LazyListState, modifier: Modifier = Modifier, content: LazyListScope.() -> Unit) {
    LazyColumn(
        state = state,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
        content = content,
    )
}

private fun LazyListScope.installedItems(
    page: DictionaryPage,
    order: DictionaryOrder,
    actions: DictionaryActions,
    events: PageEvents,
) {
    item(key = "header") { DictionaryPageHeader(page = page, actions = actions, onAdd = events.onAdd) }
    itemsIndexed(order.items, key = { _, dictionary -> dictionary.id }) { index, dictionary ->
        val isDragged = order.draggedId == dictionary.id
        val placement = if (isDragged) Modifier.zIndex(1f).graphicsLayer { translationY = order.dragOffset } else Modifier.animateItem()
        val rowActions =
            InstalledRowActions(
                onToggle = { actions.setEnabled(dictionary = dictionary, isEnabled = it) },
                onUpdate = { actions.update(listOfNotNull(page.updates[dictionary.id])) },
                onMoveToTop = {
                    order.moveToTop(dictionary.id)
                    actions.saveOrder(order.items)
                },
                onDelete = { events.onDelete(dictionary) },
            )
        InstalledRow(
            dictionary = page.row(dictionary),
            order = order,
            shape = groupShape(index = index, count = order.items.size),
            actions = rowActions,
            onDrop = {
                order.drop()
                actions.saveOrder(order.items)
            },
            modifier = placement,
        )
    }
}

private fun LazyListScope.availableItems(page: DictionaryPage, actions: DictionaryActions, events: PageEvents) {
    val available = page.available
    item(key = "add") { AddHeader(page = page, events = events) }
    items(available, key = { it.id }) { dictionary ->
        Column(Modifier.animateItem()) {
            if (dictionary != available.first()) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            AvailableRow(
                dictionary = dictionary,
                isInstalling = page.imports.activeKey == "rec:${dictionary.id}",
                isBusy = page.imports.running,
                onInstall = { actions.install(dictionary) },
                descriptionStyle = if (page.hasLargeText) MaterialTheme.typography.bodyLarge else MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

@Suppress("FunctionName") // Composables are PascalCase.
@Composable
private fun AddHeader(page: DictionaryPage, events: PageEvents) {
    // Below the installed ones it starts a new section; alone in its column it lines up with the page's title.
    val gap = if (events.onAdd == null) 8.dp else 24.dp
    AddDictionariesHeader(page = page, onFiles = events.onFiles, onDrive = events.onDrive, modifier = Modifier.padding(top = gap))
}

@Suppress("FunctionName") // Composables are PascalCase.
@Composable
private fun DeleteDialog(title: String, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Delete $title?") },
        text = { Text("Lookups stop using it. Cards already in Anki stay as they are. To get it back, install it again.") },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text(text = "Delete", color = MaterialTheme.colorScheme.error) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
