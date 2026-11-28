package io.github.wilsonnet.droidsentenceminer.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.wilsonnet.droidsentenceminer.video.jimaku.JimakuEntry
import io.github.wilsonnet.droidsentenceminer.video.jimaku.JimakuException
import io.github.wilsonnet.droidsentenceminer.video.jimaku.JimakuProblem
import java.util.Locale

private val SIDE = 20.dp
private val GAP = 12.dp
private val SMALL_GAP = 8.dp
private val ROW_PADDING = 12.dp
private val SPINNER = 20.dp
private const val KIB = 1024.0

/** A search result: Japanese title first, then romaji/English and flags. */
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
internal fun JimakuEntryRow(entry: JimakuEntry, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val details =
        listOfNotNull(
            entry.name.takeIf { it != entry.title },
            entry.englishName?.takeIf { it.isNotBlank() && it != entry.name },
            "Movie".takeIf { entry.flags.isMovie },
            "Unverified".takeIf { entry.flags.isUnverified },
        ).joinToString(" · ")
    Row(
        modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = SIDE, vertical = ROW_PADDING),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(text = entry.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (details.isNotEmpty()) {
                Text(details, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
    }
}

/** One downloadable file (or one subtitle out of an archive). */
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
internal fun JimakuPickRow(isArchive: Boolean, name: String, detail: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = SIDE, vertical = ROW_PADDING),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            if (isArchive) Icons.Default.FolderZip else Icons.Default.Subtitles,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
        )
        Spacer(Modifier.width(GAP))
        Column(Modifier.weight(1f)) {
            Text(text = name, style = MaterialTheme.typography.bodyLarge, maxLines = 3, overflow = TextOverflow.Ellipsis)
            Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** A spinner with what is loading. */
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
internal fun JimakuLoadingRow(label: String, modifier: Modifier = Modifier) {
    Row(modifier.padding(horizontal = SIDE), verticalAlignment = Alignment.CenterVertically) {
        CircularProgressIndicator(Modifier.size(SPINNER), strokeWidth = 2.dp)
        Spacer(Modifier.width(GAP))
        Text(text = label, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

/** A failure's headline and advice; a refused key gets the key field right there, a transient one a retry. */
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
internal fun JimakuFailureBlock(failure: JimakuException, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    val isKeyProblem = failure.problem == JimakuProblem.BAD_KEY || failure.problem == JimakuProblem.NO_KEY
    Column(modifier.padding(horizontal = SIDE), verticalArrangement = Arrangement.spacedBy(SMALL_GAP)) {
        Text(failure.title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.error)
        Text(failure.advice, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (isKeyProblem) {
            JimakuKeySettings(hasIntro = false)
        } else if (failure.isRetryable) {
            FilledTonalButton(onClick = onRetry) { Text("Try again") }
        }
    }
}

/** [bytes] as "12 KB" / "1.5 MB". */
internal fun jimakuSize(bytes: Long): String {
    val kib = bytes / KIB
    return if (kib < KIB) String.format(Locale.ROOT, "%.0f KB", kib) else String.format(Locale.ROOT, "%.1f MB", kib / KIB)
}
