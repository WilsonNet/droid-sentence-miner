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
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import io.github.wilsonnet.droidsentenceminer.AppContainer
import io.github.wilsonnet.droidsentenceminer.video.library.VideoEntity
import io.github.wilsonnet.droidsentenceminer.video.media.SpeechDetector
import io.github.wilsonnet.droidsentenceminer.video.player.VideoSession
import io.github.wilsonnet.droidsentenceminer.video.subs.SubtitleCue
import io.github.wilsonnet.droidsentenceminer.video.subs.SubtitleFiles
import io.github.wilsonnet.droidsentenceminer.video.subs.SubtitleParser
import io.github.wilsonnet.droidsentenceminer.video.sync.ActivitySignal
import io.github.wilsonnet.droidsentenceminer.video.sync.SubtitleSync
import io.github.wilsonnet.droidsentenceminer.video.sync.SyncResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

private const val MS_PER_SECOND_DOUBLE = 1000.0

// Busy / result state of the automatic sync section, and the dispatchers its work runs on.
private class AutoSyncState(
    val io: CoroutineDispatcher = Dispatchers.IO,
    val compute: CoroutineDispatcher = Dispatchers.Default,
) {
    var progress by mutableStateOf<Float?>(null)
    var message by mutableStateOf<String?>(null)
    var undo by mutableStateOf<List<SubtitleCue>?>(null)
    var speech: ActivitySignal? = null
}

/**
 * Automatic sync and subtitle loading: sync to the episode's audio (speech detection + global
 * offset, framerate and alass-style splits at commercial breaks), sync to another, correctly
 * timed subtitle file, load a subtitle file, or find one on Jimaku. Every sync can be undone.
 */
@OptIn(ExperimentalLayoutApi::class)
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
fun VideoAutoSyncSection(session: VideoSession, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val state = remember { AutoSyncState() }
    var isJimakuOpen by remember { mutableStateOf(false) }
    val referencePicker =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) scope.launch { state.syncToReference(context = context, session = session, uri = uri) }
        }
    val filePicker =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) scope.launch { state.loadFile(context = context, session = session, uri = uri) }
        }
    val isBusy = state.progress != null
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = modifier) {
        Text("Automatic sync", style = MaterialTheme.typography.titleSmall)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = {
                scope.launch { state.syncToAudio(context = context, session = session) }
            }, enabled = !isBusy) { Text("Sync to audio") }
            OutlinedButton(onClick = {
                referencePicker.launch(arrayOf("*/*"))
            }, enabled = !isBusy) { Text("Sync to another subtitle") }
        }
        Text(
            "Audio: matches the lines to speech, finds commercial-break jumps and framerate. " +
                "Another subtitle: use a correctly timed file (e.g. English) as the reference.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        state.progress?.let { LinearProgressIndicator(progress = { it }, modifier = Modifier.fillMaxWidth()) }
        state.message?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
        state.undo?.let { previous ->
            TextButton(onClick = {
                session.applySynced(previous)
                state.undo = null
                state.message = "Undone."
            }) { Text("Undo sync") }
        }
        Text("Subtitles", style = MaterialTheme.typography.titleSmall)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { filePicker.launch(arrayOf("*/*")) }, enabled = !isBusy) { Text("Load file") }
            OutlinedButton(onClick = { isJimakuOpen = true }, enabled = !isBusy) { Text("Find on Jimaku") }
        }
    }
    if (isJimakuOpen) {
        JimakuSubtitleSheet(
            seriesTitle = session.source.title,
            fileName = session.source.title,
            onPicked = { name, bytes ->
                isJimakuOpen = false
                scope.launch {
                    state.useSubtitles(
                        context = context,
                        session = session,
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

private suspend fun AutoSyncState.syncToAudio(context: Context, session: VideoSession) {
    val cues = session.timeline.value.cues
    if (cues.isEmpty()) {
        message = "Load subtitles first."
        return
    }
    message = "Listening to the episode…"
    progress = 0f
    val started = System.nanoTime()
    try {
        val signal = speech ?: detectSpeech(context = context, session = session, state = this)
        val result = withContext(compute) { SubtitleSync.toAudio(cues, signal) }
        apply(session = session, state = this, before = cues, result = result, startedNs = started)
    } catch (e: CancellationException) {
        throw e
    } catch (e: IllegalStateException) {
        Log.w(TAG, "audio sync", e)
        message = "Couldn't read the audio: ${e.message.orEmpty()}"
    } finally {
        progress = null
    }
}

// Speech activity of the episode (mpv decode + VAD), kept on the state for the next sync.
private suspend fun detectSpeech(context: Context, session: VideoSession, state: AutoSyncState): ActivitySignal {
    val speech =
        SpeechDetector().detect(
            context = context,
            uri = session.source.uri,
            onProgress = { p -> state.progress = p },
            durationMs = session.player.state.value.durationMs,
        )
    state.speech = speech
    return speech
}

private suspend fun AutoSyncState.syncToReference(context: Context, session: VideoSession, uri: Uri) {
    val cues = session.timeline.value.cues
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
            apply(session = session, state = this, before = cues, result = result, startedNs = started)
        }
    } catch (e: IllegalArgumentException) {
        message = "Couldn't read that subtitle file: ${e.message.orEmpty()}"
    } finally {
        progress = null
    }
}

private fun apply(
    session: VideoSession,
    state: AutoSyncState,
    before: List<SubtitleCue>,
    result: SyncResult,
    startedNs: Long,
) {
    session.applySynced(result.cues)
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

private suspend fun AutoSyncState.loadFile(context: Context, session: VideoSession, uri: Uri) {
    val name = uri.lastPathSegment?.substringAfterLast('/') ?: "subtitles.srt"
    val bytes = withContext(io) { context.contentResolver.openInputStream(uri)?.use { it.readBytes() } }
    if (bytes == null) {
        message = "Couldn't open that file."
    } else {
        useSubtitles(context = context, session = session, name = name, bytes = bytes, source = VideoEntity.SUBTITLE_FILE)
    }
}

private suspend fun AutoSyncState.useSubtitles(
    context: Context,
    session: VideoSession,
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
    session.setSubtitles(cues)
    undo = null
    message = "Loaded ${cues.size} lines from $name."
    val videoId = session.source.videoId
    if (videoId >= 0) {
        val container = AppContainer.from(context)
        container.appScope.launch {
            container.videoRepo.setSubtitle(id = videoId, name = name, bytes = bytes, source = source)
        }
    }
}

private const val TAG = "DSM-VideoSync"
private const val NANOS_PER_MS = 1_000_000L
