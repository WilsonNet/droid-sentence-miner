package io.github.wilsonnet.droidsentenceminer.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.wilsonnet.droidsentenceminer.video.jimaku.JimakuEntry
import io.github.wilsonnet.droidsentenceminer.video.jimaku.JimakuFiles

private val SIDE = 20.dp

/** The Jimaku sheet's search status and results (after its search controls). */
internal fun LazyListScope.jimakuEntryItems(state: JimakuSheetState) {
    statusItems(state)
    val entries = state.entries
    if (entries != null && entries.items.isEmpty() && state.isIdle) {
        item { NoMatches(state) }
    }
    if (entries != null) {
        items(entries.items, key = { "e-" + it.id }) { entry ->
            JimakuEntryRow(entry = entry, onClick = { state.open(entry) })
        }
    }
}

/** The Jimaku sheet's file list for [entry], narrowed to the episode unless all files are shown. */
internal fun LazyListScope.jimakuFileItems(state: JimakuSheetState, entry: JimakuEntry) {
    item { FilesHeader(state = state, entry = entry) }
    statusItems(state)
    val shown = state.shownFiles.items
    if (shown.isEmpty() && state.isIdle) {
        item { NoFiles(state) }
    }
    items(shown, key = { "f-" + it.url }) { file ->
        JimakuPickRow(
            isArchive = JimakuFiles.isArchive(file.name),
            name = file.name,
            detail = jimakuSize(file.size),
            onClick = { state.download(file) },
        )
    }
}

/** The subtitles that came out of one archive, to pick one. */
internal fun LazyListScope.jimakuChoiceItems(state: JimakuSheetState, choices: JimakuSubtitles) {
    item {
        Text(
            text = "This archive holds ${choices.items.size} subtitle files: pick one.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = SIDE),
        )
    }
    statusItems(state)
    items(choices.items, key = { "s-" + it.name }) { subtitle ->
        JimakuPickRow(
            isArchive = false,
            name = subtitle.name,
            detail = jimakuSize(subtitle.bytes.size.toLong()),
            onClick = { state.pick(subtitle) },
        )
    }
}

private fun LazyListScope.statusItems(state: JimakuSheetState) {
    val loading = state.loading
    val failure = state.failure
    if (loading != null) item { JimakuLoadingRow(label = loading) }
    if (failure != null) item { JimakuFailureBlock(failure = failure, onRetry = { state.retry() }) }
}

@Suppress("FunctionName") // Composables are PascalCase.
@Composable
private fun FilesHeader(state: JimakuSheetState, entry: JimakuEntry) {
    val episode = state.episode
    val all = state.files.items.size
    val shown = state.shownFiles.items.size
    val files = "$all file${if (all == 1) "" else "s"}"
    val summary = if (episode == null || state.isShowingAllFiles) files else "Episode $episode: $shown of $files"
    Column(Modifier.padding(horizontal = SIDE)) {
        Text(entry.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = summary,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            if (episode != null && all > 0) {
                TextButton(onClick = { state.isShowingAllFiles = !state.isShowingAllFiles }) {
                    Text(if (state.isShowingAllFiles) "Only episode $episode" else "Show all files")
                }
            }
        }
        HorizontalDivider()
    }
}

@Suppress("FunctionName") // Composables are PascalCase.
@Composable
private fun NoMatches(state: JimakuSheetState) {
    val other = if (state.isAnime) "Live action" else "Anime"
    Column(Modifier.padding(horizontal = SIDE)) {
        Text("No matches for “${state.searchedText}”", style = MaterialTheme.typography.titleSmall)
        Text(
            "Try the Japanese or romaji title, a shorter name, or switch to $other.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Suppress("FunctionName") // Composables are PascalCase.
@Composable
private fun NoFiles(state: JimakuSheetState) {
    val hasFiles = state.files.items.isNotEmpty()
    Column(Modifier.padding(horizontal = SIDE)) {
        Text(
            if (hasFiles) "No file is named for episode ${state.episodeText}" else "This entry has no files yet",
            style = MaterialTheme.typography.titleSmall,
        )
        if (hasFiles) {
            TextButton(onClick = { state.isShowingAllFiles = true }) { Text("Show all files") }
        }
    }
}
