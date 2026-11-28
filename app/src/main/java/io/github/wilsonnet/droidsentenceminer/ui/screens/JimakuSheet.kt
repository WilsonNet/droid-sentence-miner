package io.github.wilsonnet.droidsentenceminer.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.github.wilsonnet.droidsentenceminer.video.jimaku.JimakuClient
import io.github.wilsonnet.droidsentenceminer.video.jimaku.JimakuPrefs
import io.github.wilsonnet.droidsentenceminer.video.jimaku.JimakuQuery
import io.github.wilsonnet.droidsentenceminer.video.jimaku.JimakuSubtitle
import kotlinx.coroutines.flow.first

private val SIDE = 20.dp
private val GAP = 12.dp
private val SMALL_GAP = 8.dp
private val EPISODE_WIDTH = 96.dp
private const val MAX_EPISODE_DIGITS = 4

/**
 * Bottom sheet that finds Japanese subtitles on Jimaku (jimaku.cc) for a video: the search is
 * prefilled from [seriesTitle] (or the series read from [fileName]) and the files narrowed to the
 * episode in [fileName]. Needs the user's own Jimaku API key, asked for inline when missing.
 * With no anime match on the first search it looks for live-action shows (tokusatsu, dramas).
 *
 * @param seriesTitle The library's series title; may be blank.
 * @param fileName The video's file name, for the episode number (and the series when the title is blank).
 * @param onPicked Gets the chosen subtitle file's name and raw bytes (decode them with the subtitle parser's sniffing).
 * @param onDismiss Called when the sheet is closed.
 * @param modifier Layout modifier for the sheet.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Suppress(
    "FunctionName", // Composables are PascalCase.
    "ParameterNaming", // `onPicked` is the player's agreed contract.
)
@Composable
fun JimakuSubtitleSheet(
    seriesTitle: String,
    fileName: String,
    onPicked: (name: String, bytes: ByteArray) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val prefs = remember { JimakuPrefs(context) }
    val client = remember { JimakuClient() }
    val scope = rememberCoroutineScope()
    val picked by rememberUpdatedState(onPicked)
    val state =
        remember(key1 = seriesTitle, key2 = fileName) {
            JimakuSheetState(
                query = JimakuQuery.from(seriesTitle = seriesTitle, fileName = fileName),
                isAnime = true,
                prefs = prefs,
                client = client,
                scope = scope,
                onPicked = { subtitle: JimakuSubtitle -> picked(subtitle.name, subtitle.bytes) },
            )
        }
    val key by prefs.apiKey.collectAsState(initial = null)
    LaunchedEffect(key) {
        val saved = key
        if (saved != null) state.onKey(key = saved, savedIsAnime = prefs.searchesAnime.first())
    }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState, modifier = modifier) {
        LazyColumn(
            modifier = Modifier.fillMaxWidth().navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(GAP),
        ) {
            item { SheetHeader(state) }
            sheetBody(state)
        }
    }
}

// What the sheet lists below its header, by step: key prompt, search + results, files, archive choice.
private fun LazyListScope.sheetBody(state: JimakuSheetState) {
    val entry = state.entry
    val choices = state.choices
    when {
        state.apiKey == null -> {
            item { JimakuLoadingRow(label = "Loading…") }
        }

        state.apiKey.orEmpty().isEmpty() -> {
            item { KeyPrompt() }
        }

        choices != null -> {
            jimakuChoiceItems(state = state, choices = choices)
        }

        entry != null -> {
            jimakuFileItems(state = state, entry = entry)
        }

        else -> {
            item { SearchControls(state) }
            jimakuEntryItems(state)
        }
    }
}

// Title row; a back arrow while files or an archive's subtitles are shown.
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
private fun SheetHeader(state: JimakuSheetState) {
    val hasBack = state.entry != null || state.choices != null
    Row(Modifier.padding(horizontal = if (hasBack) SMALL_GAP else SIDE), verticalAlignment = Alignment.CenterVertically) {
        if (hasBack) {
            IconButton(onClick = { state.back() }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
        } else {
            Icon(Icons.Default.Subtitles, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(SMALL_GAP))
        }
        Text("Jimaku subtitles", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
    }
}

@Suppress("FunctionName") // Composables are PascalCase.
@Composable
private fun KeyPrompt() {
    Column(Modifier.padding(horizontal = SIDE), verticalArrangement = Arrangement.spacedBy(SMALL_GAP)) {
        Text("Add your Jimaku API key", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Text(
            "Jimaku hosts Japanese subtitles for anime, dramas and tokusatsu. Make a free account at jimaku.cc, " +
                "copy the API key from your account page and paste it here. The search starts once it is saved.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        JimakuKeySettings(hasIntro = false)
    }
}

@Suppress("FunctionName") // Composables are PascalCase.
@Composable
private fun SearchControls(state: JimakuSheetState) {
    Column(Modifier.padding(horizontal = SIDE), verticalArrangement = Arrangement.spacedBy(SMALL_GAP)) {
        OutlinedTextField(
            value = state.text,
            onValueChange = { state.text = it },
            label = { Text("Show or movie") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { state.search() }),
            trailingIcon = {
                IconButton(enabled = state.text.isNotBlank(), onClick = { state.search() }) {
                    Icon(Icons.Default.Search, contentDescription = "Search")
                }
            },
            modifier = Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(GAP), verticalAlignment = Alignment.CenterVertically) {
            KindPicker(isAnime = state.isAnime, onPick = { state.chooseAnime(it) }, modifier = Modifier.weight(1f))
            EpisodeField(state)
        }
    }
}

@Suppress("FunctionName") // Composables are PascalCase.
@Composable
private fun KindPicker(isAnime: Boolean, onPick: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    val kinds = listOf(true to "Anime", false to "Live action")
    SingleChoiceSegmentedButtonRow(modifier) {
        kinds.forEachIndexed { i, (kind, label) ->
            SegmentedButton(
                selected = kind == isAnime,
                onClick = { if (kind != isAnime) onPick(kind) },
                shape = SegmentedButtonDefaults.itemShape(index = i, count = kinds.size),
                icon = {},
                label = { Text(label, maxLines = 1) },
            )
        }
    }
}

@Suppress("FunctionName") // Composables are PascalCase.
@Composable
private fun EpisodeField(state: JimakuSheetState) {
    OutlinedTextField(
        value = state.episodeText,
        onValueChange = { typed -> state.episodeText = typed.filter { it.isDigit() }.take(MAX_EPISODE_DIGITS) },
        label = { Text("Ep.") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = Modifier.width(EPISODE_WIDTH),
    )
}
