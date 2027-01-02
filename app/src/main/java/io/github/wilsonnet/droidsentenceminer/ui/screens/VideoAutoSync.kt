package io.github.wilsonnet.droidsentenceminer.ui.screens

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import io.github.wilsonnet.droidsentenceminer.video.library.VideoEntity
import io.github.wilsonnet.droidsentenceminer.video.subs.SubtitleCue
import io.github.wilsonnet.droidsentenceminer.video.subs.SubtitleFiles
import io.github.wilsonnet.droidsentenceminer.video.subs.SubtitleParser
import io.github.wilsonnet.droidsentenceminer.video.sync.SubtitleSync
import io.github.wilsonnet.droidsentenceminer.video.sync.SubtitleUpload
import io.github.wilsonnet.droidsentenceminer.video.sync.SubtitleWorkbench
import io.github.wilsonnet.droidsentenceminer.video.sync.SyncResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

private const val MS_PER_SECOND_DOUBLE = 1000.0

/** Busy / result state of the automatic sync, and where its work runs. */
internal class AutoSyncState(
    /** Ends with the video, not with the Sync tab. */
    val scope: CoroutineScope,
    val io: CoroutineDispatcher = Dispatchers.IO,
    val compute: CoroutineDispatcher = Dispatchers.Default,
) {
    var progress by mutableStateOf<Float?>(null)
    var message by mutableStateOf<String?>(null)
    var undo by mutableStateOf<List<SubtitleCue>?>(null)
}

/** The sync of the video [name]: it goes on while other tabs are open, and ends when another video does open. */
@Composable
internal fun rememberAutoSync(name: String): AutoSyncState {
    val state =
        key(name) {
            val scope = rememberCoroutineScope()
            remember { AutoSyncState(scope) }
        }
    return state
}

/**
 * Automatic sync and subtitle loading: sync to the episode's audio (speech detection + global
 * offset, framerate and alass-style splits at commercial breaks), sync to another, correctly
 * timed subtitle file, load a subtitle file, or find one on Jimaku. Every sync can be undone.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun VideoAutoSyncSection(workbench: SubtitleWorkbench, state: AutoSyncState, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = state.scope
    var isJimakuOpen by remember { mutableStateOf(false) }
    val referencePicker =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) scope.launch { state.syncToReference(context = context, workbench = workbench, uri = uri) }
        }
    val filePicker =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) scope.launch { state.loadFile(context = context, workbench = workbench, uri = uri) }
        }
    val isBusy = state.progress != null
    val timeline by workbench.timeline.collectAsState()
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = modifier) {
        Text("Subtitles", style = MaterialTheme.typography.titleSmall)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { filePicker.launch(arrayOf("*/*")) }, enabled = !isBusy) { Text("Load file") }
            OutlinedButton(onClick = { isJimakuOpen = true }, enabled = !isBusy) { Text("Find on Jimaku") }
        }
        state.progress?.let { LinearProgressIndicator(progress = { it }, modifier = Modifier.fillMaxWidth()) }
        state.message?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
        state.undo?.let { previous ->
            TextButton(onClick = {
                workbench.applySynced(previous)
                state.undo = null
                state.message = "Undone."
            }) { Text("Undo sync") }
        }
        if (!timeline.isEmpty) {
            AutoSyncButtons(
                isBusy = isBusy,
                onAudio = { scope.launch { state.syncToAudio(workbench) } },
                onReference = { referencePicker.launch(arrayOf("*/*")) },
            )
        }
    }
    if (isJimakuOpen) {
        JimakuSubtitleSheet(
            seriesTitle = workbench.series,
            fileName = workbench.title,
            onPicked = { name, bytes ->
                isJimakuOpen = false
                scope.launch {
                    state.useSubtitles(
                        workbench = workbench,
                        name = name,
                        bytes = bytes,
                        source = VideoEntity.SUBTITLE_JIMAKU,
                    )
                }
            },
            onDismiss = { isJimakuOpen = false },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AutoSyncButtons(isBusy: Boolean, onAudio: () -> Unit, onReference: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 12.dp)) {
        Text("Automatic sync", style = MaterialTheme.typography.titleSmall)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = onAudio, enabled = !isBusy) { Text("Sync to audio") }
            OutlinedButton(onClick = onReference, enabled = !isBusy) { Text("Sync to another subtitle") }
        }
        Text(
            "Audio: matches the lines to speech, finds commercial-break jumps and framerate. " +
                "Another subtitle: use a correctly timed file (e.g. English) as the reference.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private suspend fun AutoSyncState.syncToAudio(workbench: SubtitleWorkbench) {
    val cues = workbench.timeline.value.cues
    if (cues.isEmpty()) {
        message = "Load subtitles first."
        return
    }
    message = "Listening to the episode…"
    progress = 0f
    val started = System.nanoTime()
    try {
        val signal = workbench.detectSpeech { progress = it }
        if (signal == null) {
            message = "Couldn't read the audio."
        } else {
            val result = withContext(compute) { SubtitleSync.toAudio(cues, signal) }
            apply(workbench = workbench, state = this, before = cues, result = result, startedNs = started)
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: IllegalStateException) {
        Log.w(TAG, "audio sync", e)
        message = "Couldn't read the audio: ${e.message.orEmpty()}"
    } finally {
        progress = null
    }
}

private suspend fun AutoSyncState.syncToReference(context: Context, workbench: SubtitleWorkbench, uri: Uri) {
    val cues = workbench.timeline.value.cues
    if (cues.isEmpty()) {
        message = "Load subtitles first."
        return
    }
    progress = 0f
    val started = System.nanoTime()
    try {
        val reference =
            withContext(io) {
                val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: ByteArray(0)
                SubtitleParser.parse(content = SubtitleFiles.decode(bytes), fileName = uri.lastPathSegment.orEmpty()).cues
            }
        if (reference.isEmpty()) {
            message = "That file has no subtitle lines."
        } else {
            val result = withContext(compute) { SubtitleSync.toReference(cues, reference) }
            apply(workbench = workbench, state = this, before = cues, result = result, startedNs = started)
        }
    } catch (e: IllegalArgumentException) {
        message = "Couldn't read that subtitle file: ${e.message.orEmpty()}"
    } finally {
        progress = null
    }
}

private fun apply(
    workbench: SubtitleWorkbench,
    state: AutoSyncState,
    before: List<SubtitleCue>,
    result: SyncResult,
    startedNs: Long,
) {
    workbench.applySynced(result.cues)
    state.undo = before
    val tookMs = (System.nanoTime() - startedNs) / NANOS_PER_MS
    val offsets = result.segments.joinToString(", ") { signedSeconds(it.offsetMs) + " s" }
    val speed = if (result.fpsRatio == 1.0) "" else " · speed ×${String.format(Locale.ROOT, "%.4f", result.fpsRatio)}"
    val parts = if (result.segments.size > 1) "${result.segments.size} parts: $offsets" else "offset $offsets"
    state.message = "Synced ($parts$speed) in ${String.format(Locale.ROOT, "%.1f", tookMs / MS_PER_SECOND_DOUBLE)} s."
    if (Log.isLoggable(TAG, Log.INFO)) {
        Log.i(TAG, "sync ${result.method} conf=${result.confidence} ${state.message.orEmpty()}")
    }
}

private suspend fun AutoSyncState.loadFile(context: Context, workbench: SubtitleWorkbench, uri: Uri) {
    val name = uri.lastPathSegment?.substringAfterLast('/') ?: "subtitles.srt"
    val bytes = withContext(io) { context.contentResolver.openInputStream(uri)?.use { it.readBytes() } }
    if (bytes == null) {
        message = "Couldn't open that file."
    } else {
        useSubtitles(workbench = workbench, name = name, bytes = bytes, source = VideoEntity.SUBTITLE_FILE)
    }
}

private suspend fun AutoSyncState.useSubtitles(
    workbench: SubtitleWorkbench,
    name: String,
    bytes: ByteArray,
    source: String,
) {
    val text = withContext(compute) { SubtitleFiles.decode(bytes) }
    val cues = withContext(compute) { SubtitleParser.parse(content = text, fileName = name).cues }
    if (cues.isEmpty()) {
        message = "No subtitle lines in $name."
        return
    }
    workbench.use(SubtitleUpload(name = name, bytes = bytes, cues = cues, source = source))
    undo = null
    message = "Loaded ${cues.size} lines from $name."
}

private const val TAG = "DSM-VideoSync"
private const val NANOS_PER_MS = 1_000_000L
