package io.github.wilsonnet.droidsentenceminer.ui.screens

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import io.github.wilsonnet.droidsentenceminer.AppContainer
import io.github.wilsonnet.droidsentenceminer.remote.asbplayer.AsbRemoteState
import io.github.wilsonnet.droidsentenceminer.remote.asbplayer.AsbplayerRemote
import io.github.wilsonnet.droidsentenceminer.ui.components.ReadableWidth
import io.github.wilsonnet.droidsentenceminer.ui.components.WordLookupPopup
import io.github.wilsonnet.droidsentenceminer.video.subs.SubtitleText

private const val STAGE_FRACTION = 0.27f
private const val STAGE_MIN_DP = 210
private const val STAGE_MAX_DP = 320
private const val LINES_FRACTION = 0.45f

/**
 * Remote control → asbplayer. Laid out like the video player, for a video playing on the computer:
 * the current line where the picture would be, with every line under it (upright) or beside it
 * (sideways), and the controls at the bottom.
 */
@Composable
fun AsbplayerRemoteScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val container = remember { AppContainer.from(context) }
    val remote = container.asbplayer
    val state by remote.state.collectAsState()
    val lookup =
        remember {
            RemoteLookup(
                remote = remote,
                miner = container.asbplayerMiner,
                isPauseOn = { container.remotePrefs.pauseOnLookup.value },
            )
        }
    KeepRemoteOpen(remote)
    MiningNotices(container)
    BackHandler(onBack = onBack)
    Surface(color = MaterialTheme.colorScheme.surface, modifier = modifier.fillMaxSize()) {
        if (state.isConnected && state.lines.isNotEmpty()) {
            RemotePlayer(state = state, lookup = lookup, container = container, onBack = onBack)
        } else {
            Column(Modifier.windowInsetsPadding(WindowInsets.safeDrawing)) {
                RemoteTopBar(state = state, container = container, onBack = onBack)
                ReadableWidth { inner ->
                    if (state.isConnected) NoLines(state, inner) else RemoteConnect(state = state, onRetry = remote::open, modifier = inner)
                }
            }
        }
    }
    RemoteDefinition(lookup)
}

// Upright: the current line, the lines, the controls under the thumb. Sideways: the lines at the side.
@Composable
private fun RemotePlayer(state: AsbRemoteState, lookup: RemoteLookup, container: AppContainer, onBack: () -> Unit) {
    val remote = container.asbplayer
    var followKey by remember { mutableIntStateOf(0) }
    val stageColor = MaterialTheme.colorScheme.surfaceContainer
    val line = @Composable { lineModifier: Modifier ->
        Column(lineModifier) {
            RemoteTopBar(state = state, container = container, onBack = onBack)
            RemoteLine(state = state, lookup = lookup, modifier = Modifier.weight(1f).fillMaxWidth())
        }
    }
    val lines = @Composable { linesModifier: Modifier ->
        RemoteTranscript(state = state, lookup = lookup, followKey = followKey, onPlayLine = remote::playLine, modifier = linesModifier)
    }
    val controls = @Composable { controlsModifier: Modifier ->
        RemoteControls(state = state, remote = remote, onMove = { followKey += 1 }, modifier = controlsModifier)
    }
    val insets = WindowInsets.safeDrawing
    val stage = Modifier.background(stageColor)
    BoxWithConstraints(Modifier.fillMaxSize()) {
        if (maxWidth > maxHeight) {
            Row {
                val start = insets.only(WindowInsetsSides.Vertical + WindowInsetsSides.Start)
                val end = insets.only(WindowInsetsSides.Vertical + WindowInsetsSides.End)
                Column(stage.weight(1f - LINES_FRACTION).fillMaxHeight().windowInsetsPadding(start)) {
                    line(Modifier.weight(1f))
                    controls(Modifier.fillMaxWidth())
                }
                lines(Modifier.weight(LINES_FRACTION).fillMaxHeight().windowInsetsPadding(end))
            }
        } else {
            val height = (maxHeight * STAGE_FRACTION).coerceIn(minimumValue = STAGE_MIN_DP.dp, maximumValue = STAGE_MAX_DP.dp)
            val sides = insets.only(WindowInsetsSides.Horizontal)
            Column {
                val top = insets.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top)
                val bottom = insets.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)
                line(stage.fillMaxWidth().height(height).windowInsetsPadding(top))
                lines(Modifier.fillMaxWidth().weight(1f).windowInsetsPadding(sides))
                controls(stage.fillMaxWidth().windowInsetsPadding(bottom))
            }
        }
    }
}

// Listens while the screen is shown, and keeps the display on: hands are on the couch, not on it.
@Composable
private fun KeepRemoteOpen(remote: AsbplayerRemote) {
    val view = LocalView.current
    DisposableEffect(remote, view) {
        remote.open()
        view.keepScreenOn = true
        onDispose {
            view.keepScreenOn = false
            remote.close()
        }
    }
}

@Composable
private fun MiningNotices(container: AppContainer) {
    val context = LocalContext.current
    val notice by container.asbplayerMiner.notice.collectAsState()
    LaunchedEffect(notice) {
        val text = notice
        if (text != null) {
            Toast.makeText(context, text, Toast.LENGTH_LONG).show()
            container.asbplayerMiner.clearNotice()
        }
    }
}

@Composable
private fun NoLines(state: AsbRemoteState, modifier: Modifier = Modifier) {
    val (title, advice) =
        if (state.current == null) {
            "No video open" to "asbplayer is connected. Open a video in the computer's browser."
        } else {
            "No subtitles loaded" to "On the computer, load the subtitles into asbplayer (Ctrl+Shift+F) and pick the track."
        }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = modifier.fillMaxWidth().padding(24.dp)) {
        Text(text = title, style = MaterialTheme.typography.headlineSmall)
        Text(text = advice, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun RemoteDefinition(lookup: RemoteLookup) {
    val pick = lookup.pick ?: return
    val sentence = remember(pick.line) { SubtitleText.forCard(pick.line.text).ifBlank { pick.line.text } }
    WordLookupPopup(
        word = pick.line.text.substring(startIndex = pick.range.first, endIndex = pick.range.last + 1),
        sentence = sentence,
        image = null,
        anchor = pick.anchor,
        onDismiss = lookup::close,
        onMine = { details, edits -> lookup.mine(from = pick, sentence = sentence, details = details, edits = edits) },
    )
}
