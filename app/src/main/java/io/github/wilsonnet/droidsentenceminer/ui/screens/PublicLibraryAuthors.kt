package io.github.wilsonnet.droidsentenceminer.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.wilsonnet.droidsentenceminer.library.LibraryCatalog

private const val NAME_LINES = 2

// Masters first, then the rest, each a monogram with a name and years.
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
internal fun AuthorsRow(catalog: LibraryCatalog, onAuthor: (String) -> Unit) {
    val authors = remember(catalog) { catalog.authors.sortedByDescending { it.isMaster } }
    Column(Modifier.padding(top = 12.dp)) {
        Text(text = "Authors", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(horizontal = 16.dp))
        LazyRow(contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)) {
            items(authors, key = { it.id }) { author ->
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.width(84.dp).clickable { onAuthor(author.id) }.padding(4.dp),
                ) {
                    Monogram(author = author, size = 56.dp)
                    Text(
                        text = author.name,
                        style = fittedLabel(text = author.name, base = MaterialTheme.typography.labelMedium),
                        textAlign = TextAlign.Center,
                        maxLines = NAME_LINES,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = yearsOf(author),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
