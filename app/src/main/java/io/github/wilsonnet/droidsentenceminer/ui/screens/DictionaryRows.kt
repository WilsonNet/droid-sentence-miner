package io.github.wilsonnet.droidsentenceminer.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.wilsonnet.droidsentenceminer.dict.DictionaryEntity
import io.github.wilsonnet.droidsentenceminer.dict.DictionaryUpdate
import io.github.wilsonnet.droidsentenceminer.dict.RecommendedDictionary
import io.github.wilsonnet.droidsentenceminer.dict.YomitanImporter
import io.github.wilsonnet.droidsentenceminer.dict.contentSummary
import io.github.wilsonnet.droidsentenceminer.dict.isKanjiDictionary
import io.github.wilsonnet.droidsentenceminer.dict.shortRevision
import io.github.wilsonnet.droidsentenceminer.dict.sizeLabel

private val HANDLE_SIZE = 48.dp
private val GROUP_CORNER = 16.dp
private val INNER_CORNER = 4.dp

// Longer lines of a description are hard to follow on a tablet.
private val TEXT_WIDTH = 600.dp

/**
 * One installed dictionary.
 *
 * @property entity the stored dictionary.
 * @property about what it is for: our own description of a recommended one, else the dictionary's.
 * @property update a newer version, or null.
 * @property isUpdating whether that version is being installed.
 * @property isBusy whether an import is running, which updates and deletions wait for.
 */
@Immutable
internal data class InstalledDictionary(
    val entity: DictionaryEntity,
    val about: String?,
    val update: DictionaryUpdate?,
    val isUpdating: Boolean,
    val isBusy: Boolean,
) {
    /** Its title without the release date some carry (`JMnedict [2026-10-29]`). */
    val name: String get() = YomitanImporter.baseDictionaryTitle(entity.title)
}

/** What an installed dictionary's row can do. */
@Immutable
internal data class InstalledRowActions(
    val onToggle: (Boolean) -> Unit,
    val onUpdate: () -> Unit,
    val onMoveToTop: () -> Unit,
    val onDelete: () -> Unit,
)

/** The corners of row [index] of [count]: the rows read as one group, round only at its ends. */
internal fun groupShape(index: Int, count: Int): RoundedCornerShape {
    val top = if (index == 0) GROUP_CORNER else INNER_CORNER
    val bottom = if (index == count - 1) GROUP_CORNER else INNER_CORNER
    return RoundedCornerShape(topStart = top, topEnd = top, bottomStart = bottom, bottomEnd = bottom)
}

/** An installed dictionary: drag handle, name and switch; a tap on the name shows the rest. */
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
internal fun InstalledRow(
    dictionary: InstalledDictionary,
    order: DictionaryOrder,
    shape: RoundedCornerShape,
    actions: InstalledRowActions,
    onDrop: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var isOpen by rememberSaveable { mutableStateOf(false) }
    val isDragged = order.draggedId == dictionary.entity.id
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = if (isDragged) RoundedCornerShape(GROUP_CORNER) else shape,
        color = if (isDragged) colors.secondaryContainer else colors.surfaceContainerHigh,
        shadowElevation = if (isDragged) 8.dp else 0.dp,
    ) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(end = 16.dp)) {
                Handle(id = dictionary.entity.id, order = order, onDrop = onDrop)
                RowTitle(
                    dictionary = dictionary,
                    isOpen = isOpen,
                    onClick = { isOpen = !isOpen },
                    modifier = Modifier.weight(1f),
                )
                Switch(
                    checked = dictionary.entity.enabled,
                    onCheckedChange = actions.onToggle,
                    modifier =
                    Modifier.padding(start = 12.dp).semantics {
                        contentDescription = "Use ${dictionary.name} in lookups"
                    },
                )
            }
            if (dictionary.update != null) {
                UpdateLine(
                    dictionary = dictionary,
                    version = dictionary.update.latestRevision,
                    actions = actions,
                )
            }
            AnimatedVisibility(isOpen) { RowDetails(dictionary = dictionary, actions = actions) }
        }
    }
}

@Suppress("FunctionName") // Composables are PascalCase.
@Composable
private fun Handle(id: Long, order: DictionaryOrder, onDrop: () -> Unit) {
    val dragging =
        Modifier.pointerInput(id, order) {
            detectDragGestures(
                onDragStart = { order.start(id) },
                onDragEnd = onDrop,
                onDragCancel = onDrop,
                onDrag = { change, amount ->
                    change.consume()
                    order.drag(amount.y)
                },
            )
        }
    Box(modifier = Modifier.size(HANDLE_SIZE).then(dragging), contentAlignment = Alignment.Center) {
        Icon(
            imageVector = Icons.Default.DragHandle,
            contentDescription = "Drag to reorder",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Suppress("FunctionName") // Composables are PascalCase.
@Composable
private fun RowTitle(dictionary: InstalledDictionary, isOpen: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Column(modifier.clickable(onClick = onClick).padding(vertical = 12.dp)) {
        Text(
            text = dictionary.name,
            style = MaterialTheme.typography.titleMedium,
            color = if (dictionary.entity.enabled) colors.onSurface else colors.onSurfaceVariant,
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = dictionary.entity.contentSummary(),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
            )
            Icon(
                imageVector = if (isOpen) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                contentDescription = if (isOpen) "Hide details" else "Show details",
                tint = colors.onSurfaceVariant,
                modifier = Modifier.padding(start = 4.dp).size(20.dp),
            )
        }
    }
}

@Suppress("FunctionName") // Composables are PascalCase.
@Composable
private fun UpdateLine(dictionary: InstalledDictionary, version: String, actions: InstalledRowActions) {
    val label = shortRevision(name = dictionary.name, revision = version)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.padding(start = HANDLE_SIZE, end = 16.dp, bottom = 12.dp),
    ) {
        if (dictionary.isUpdating) CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
        FilledTonalButton(onClick = actions.onUpdate, enabled = !dictionary.isBusy) {
            Text(if (dictionary.isUpdating) "Updating to $label" else "Update to $label")
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
private fun RowDetails(dictionary: InstalledDictionary, actions: InstalledRowActions) {
    val entity = dictionary.entity
    val origin = listOfNotNull("Version ${entity.revision}", entity.author?.let { "by $it" }).joinToString(" ")
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.padding(start = HANDLE_SIZE, end = 16.dp, bottom = 8.dp),
    ) {
        dictionary.about?.let { Description(text = it, style = MaterialTheme.typography.bodyMedium) }
        if (entity.isKanjiDictionary) {
            Description(text = "Kanji dictionary: tap a kanji in a looked-up word to open it.", style = MaterialTheme.typography.bodyMedium)
        }
        Description(text = origin, style = MaterialTheme.typography.bodySmall)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = actions.onMoveToTop) { Text("Move to top") }
            TextButton(
                onClick = actions.onDelete,
                enabled = !dictionary.isBusy,
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
            ) { Text("Delete") }
        }
    }
}

/** A dictionary to install with one tap: what it is, in full, under its name and button. */
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
internal fun AvailableRow(
    dictionary: RecommendedDictionary,
    isInstalling: Boolean,
    isBusy: Boolean,
    onInstall: () -> Unit,
    modifier: Modifier = Modifier,
    descriptionStyle: TextStyle = MaterialTheme.typography.bodyMedium,
) {
    Column(modifier.fillMaxWidth().padding(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f)) {
                Text(text = dictionary.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Description(text = dictionary.sizeLabel(), style = MaterialTheme.typography.bodySmall)
            }
            if (isInstalling) {
                CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
            } else {
                FilledTonalButton(onClick = onInstall, enabled = !isBusy) { Text("Install") }
            }
        }
        Description(text = dictionary.description, style = descriptionStyle)
    }
}

@Suppress("FunctionName") // Composables are PascalCase.
@Composable
private fun Description(text: String, style: TextStyle) {
    Text(text = text, style = style, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.widthIn(max = TEXT_WIDTH))
}
