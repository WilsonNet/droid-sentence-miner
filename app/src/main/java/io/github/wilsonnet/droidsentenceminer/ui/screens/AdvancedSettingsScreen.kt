package io.github.wilsonnet.droidsentenceminer.ui.screens

import android.net.Uri
import android.provider.DocumentsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Card
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.wilsonnet.droidsentenceminer.AppContainer
import io.github.wilsonnet.droidsentenceminer.localaudio.LocalAudio
import io.github.wilsonnet.droidsentenceminer.localaudio.LocalAudioStatus
import io.github.wilsonnet.droidsentenceminer.localaudio.SourceCount
import kotlinx.coroutines.launch
import java.text.NumberFormat

private val CARD_PADDING = 16.dp
private val ROW_GAP = 12.dp
private val ICON_SIZE = 20.dp

// Text buttons that line up with the text above them.
private val FLUSH_BUTTON = PaddingValues(vertical = 8.dp)
private const val LOCAL_AUDIO_REPO = "https://github.com/yomidevs/local-audio-yomichan"

// Where the picker opens the first time: the suggested shared folder (`Internal storage/local-audio`).
private val SUGGESTED_FOLDER: Uri =
    DocumentsContract.buildDocumentUri("com.android.externalstorage.documents", "primary:local-audio")

/** The *Advanced* row of the Settings list, with the local audio collection's state. */
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
fun AdvancedSettingsRow(onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val localAudio = remember { AppContainer.from(context).localAudio }
    val status by localAudio.library.status.collectAsState()
    LaunchedEffect(Unit) { localAudio.library.ensureLoaded() }
    val subtitle =
        when (val current = status) {
            is LocalAudioStatus.Ready -> "Local audio · ${count(current.sources.sumOf { it.entries })} recordings"
            is LocalAudioStatus.Failed -> "Local audio · folder needs attention"
            else -> "Local audio and other power-user features"
        }
    Card(onClick = onOpen, modifier = modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().padding(CARD_PADDING), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Tune, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(CARD_PADDING))
            Column(Modifier.weight(1f)) {
                Text("Advanced", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
        }
    }
}

/** Settings → Advanced: features most users never need, each off until set up. */
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
fun AdvancedSettingsScreen(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(CARD_PADDING),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text("Advanced", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        LocalAudioCard()
    }
}

// The local audio collection: folder, sources, the card switch, a test and the Yomitan server.
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
private fun LocalAudioCard() {
    val context = LocalContext.current
    val localAudio = remember { AppContainer.from(context).localAudio }
    val status by localAudio.library.status.collectAsState()
    val scope = rememberCoroutineScope()
    val picker =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { tree ->
            if (tree != null) scope.launch { localAudio.library.choose(tree) }
        }
    LaunchedEffect(Unit) { localAudio.library.ensureLoaded() }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(CARD_PADDING), verticalArrangement = Arrangement.spacedBy(ROW_GAP)) {
            Text("Local audio", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Hint(
                "Word pronunciations from a local-audio-yomichan collection on this device: every source it " +
                    "holds, offline and instant.",
            )
            FolderSection(status = status, onPick = { picker.launch(SUGGESTED_FOLDER) })
            if (status is LocalAudioStatus.Ready) ReadyControls(localAudio)
            SharingNote()
        }
    }
}

// Picked folder and its sources, or how to pick one.
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
private fun FolderSection(status: LocalAudioStatus, onPick: () -> Unit) {
    when (status) {
        LocalAudioStatus.NotSet -> {
            Hint(
                "Pick the collection's user_files folder: the one with entries.db next to its source folders. " +
                    "The audio stays where it is; only its index is copied.",
            )
            FilledTonalButton(onClick = onPick) { Text("Choose folder") }
        }

        LocalAudioStatus.Loading -> {
            LinearProgressIndicator(Modifier.fillMaxWidth())
            Hint("Reading the collection. The first time, its index is copied; that takes a few seconds.")
        }

        is LocalAudioStatus.Failed -> {
            Text(status.message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
            FilledTonalButton(onClick = onPick) { Text("Choose another folder") }
        }

        is LocalAudioStatus.Ready -> {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Folder,
                    contentDescription = null,
                    modifier = Modifier.size(ICON_SIZE),
                    tint = MaterialTheme.colorScheme.primary,
                )
                Spacer(Modifier.width(ROW_GAP))
                Text(status.folder, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                TextButton(onClick = onPick, contentPadding = FLUSH_BUTTON) { Text("Change") }
            }
            status.sources.forEach { SourceRow(it) }
        }
    }
}

// One source: name, recordings, or that its folder is missing.
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
private fun SourceRow(source: SourceCount) {
    Row(Modifier.fillMaxWidth().padding(start = ICON_SIZE + ROW_GAP)) {
        Text(source.name, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        val detail = if (source.hasFolder) count(source.entries) else "folder missing"
        val color = if (source.hasFolder) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error
        Text(detail, style = MaterialTheme.typography.bodyMedium, color = color)
    }
}

// Switches and the test once a collection is loaded.
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
private fun ReadyControls(localAudio: LocalAudio) {
    val scope = rememberCoroutineScope()
    val isEnabled by localAudio.prefs.enabled.collectAsState(initial = true)
    val isServerOn by localAudio.prefs.serverEnabled.collectAsState(initial = false)
    val isServing by localAudio.serving.collectAsState()
    Column(verticalArrangement = Arrangement.spacedBy(ROW_GAP)) {
        LabeledSwitch(
            title = "Use for word audio on cards",
            description = "Tried before the online sources. A word with no recording here still gets one from the web.",
            isChecked = isEnabled,
        ) { isOn -> scope.launch { localAudio.prefs.setEnabled(isOn) } }
        TryWord(localAudio)
        HorizontalDivider()
        LabeledSwitch(
            title = "Serve to Yomitan on this device",
            description =
            "Answers the Anki add-on's address, so Yomitan in a mobile browser plays the same files. " +
                "Runs while Droid Sentence Miner is open or its bubble is on.",
            isChecked = isServerOn,
        ) { isOn -> scope.launch { localAudio.prefs.setServerEnabled(isOn) } }
        if (isServerOn) ServerDetails(isServing)
        TextButton(onClick = {
            scope.launch { localAudio.library.forget() }
        }, contentPadding = FLUSH_BUTTON) { Text("Forget this folder") }
    }
}

// Where the audio comes from, and that other apps can share the folder.
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
private fun SharingNote() {
    val uriHandler = LocalUriHandler.current
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Hint(
            "The folder keeps the add-on's own layout, so one copy serves the Anki add-on, GoldenDict-ng " +
                "(add it as a sound dir) and other apps. The recordings are not part of Droid Sentence Miner: " +
                "get them from the local-audio-yomichan instructions.",
        )
        Text(
            "Format and index by local-audio-yomichan (MIT), by Aquafina-water-bottle and contributors.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        TextButton(onClick = { uriHandler.openUri(LOCAL_AUDIO_REPO) }, contentPadding = FLUSH_BUTTON) {
            Text("local-audio-yomichan on GitHub")
        }
    }
}

@Suppress("FunctionName") // Composables are PascalCase.
@Composable
private fun LabeledSwitch(title: String, description: String, isChecked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Hint(description)
        }
        Spacer(Modifier.width(CARD_PADDING))
        Switch(checked = isChecked, onCheckedChange = onChange)
    }
}

@Suppress("FunctionName") // Composables are PascalCase.
@Composable
internal fun Hint(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

private fun count(value: Int): String = NumberFormat.getIntegerInstance().format(value)
