package io.github.wilsonnet.droidsentenceminer.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.wilsonnet.droidsentenceminer.dict.DictImportQueue

/** The page's title, what the order means, updates and the running import. */
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
internal fun DictionaryPageHeader(page: DictionaryPage, actions: DictionaryActions, onAdd: (() -> Unit)?, modifier: Modifier = Modifier) {
    Column(modifier.padding(bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "Dictionaries",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
            )
            if (onAdd != null) IconTextButton(icon = Icons.Default.Add, text = "Add", onClick = onAdd)
        }
        if (page.installed.isNotEmpty()) {
            Muted("Lookups show them in this order. Drag one by its handle to move it, or tap its name for details.")
            UpdatesLine(page = page, actions = actions)
        }
        ImportStatus(imports = page.imports, notice = actions.notice)
        if (page.hiddenCount > 0) {
            val noun = if (page.hiddenCount == 1) "dictionary" else "dictionaries"
            Muted("${page.hiddenCount} $noun for other study languages not shown.")
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
private fun UpdatesLine(page: DictionaryPage, actions: DictionaryActions) {
    val updates = page.listedUpdates
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (updates.size > 1) {
            FilledTonalButton(onClick = {
                actions.update(updates)
            }, enabled = !page.imports.running) { Text("Update all ${updates.size}") }
        }
        OutlinedButton(onClick = {
            actions.checkUpdates(isQuiet = false)
        }, enabled = !actions.isChecking && !page.imports.running) {
            Text(if (actions.isChecking) "Checking for updates…" else "Check for updates")
        }
    }
}

// The running import, or how the last one (or the update check) went.
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
private fun ImportStatus(imports: DictImportQueue.State, notice: String?) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        val text = if (imports.running) imports.progress ?: "Starting import…" else notice ?: imports.summary
        if (text != null) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (imports.running) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                Text(text = text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
            }
        }
        if (imports.running && imports.total > 1) {
            LinearProgressIndicator(
                progress = { (imports.current - 1).coerceAtLeast(0) / imports.total.toFloat() },
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (!imports.running && imports.failures.isNotEmpty()) {
            val failures = imports.failures.joinToString("\n")
            Text(text = failures, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
        }
    }
}

/** Above the dictionaries to add: the imports from files and Google Drive. */
@OptIn(ExperimentalLayoutApi::class)
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
internal fun AddDictionariesHeader(page: DictionaryPage, onFiles: () -> Unit, onDrive: () -> Unit, modifier: Modifier = Modifier) {
    val isFirst = page.installed.isEmpty()
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = if (isFirst) "Recommended dictionaries" else "Add dictionaries",
            style = MaterialTheme.typography.titleLarge,
        )
        Muted("Install one below, or import Yomitan dictionaries (.zip), several at once.")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            IconTextButton(icon = Icons.Default.FolderOpen, text = "From files", onClick = onFiles)
            IconTextButton(icon = Icons.Default.Cloud, text = "Google Drive", onClick = onDrive)
        }
        if (page.available.isEmpty()) Muted("Every recommended dictionary is installed.")
    }
}

@Suppress("FunctionName") // Composables are PascalCase.
@Composable
private fun IconTextButton(icon: ImageVector, text: String, onClick: () -> Unit) {
    FilledTonalButton(onClick = onClick) {
        Icon(imageVector = icon, contentDescription = null, modifier = Modifier.padding(end = 8.dp).size(18.dp))
        Text(text)
    }
}

@Suppress("FunctionName") // Composables are PascalCase.
@Composable
private fun Muted(text: String) {
    Text(text = text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
