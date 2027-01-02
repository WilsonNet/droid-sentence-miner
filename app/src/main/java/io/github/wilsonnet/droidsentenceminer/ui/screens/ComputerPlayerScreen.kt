package io.github.wilsonnet.droidsentenceminer.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import io.github.wilsonnet.droidsentenceminer.AppContainer
import io.github.wilsonnet.droidsentenceminer.remote.player.ComputerPlayer
import io.github.wilsonnet.droidsentenceminer.ui.components.LineStageLayout
import io.github.wilsonnet.droidsentenceminer.ui.components.ReadableWidth
import io.github.wilsonnet.droidsentenceminer.ui.components.StageLine
import io.github.wilsonnet.droidsentenceminer.ui.components.StageParts
import io.github.wilsonnet.droidsentenceminer.ui.components.WordLookupPopup
import io.github.wilsonnet.droidsentenceminer.video.player.VideoCardMiner
import io.github.wilsonnet.droidsentenceminer.video.subs.SubtitleText

/**
 * Remote control → Videos on your computer: plays the computer's own files in its browser. The line
 * being said, then the lines, subtitle tools or episodes, then the controls.
 */
@Composable
fun ComputerPlayerScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val container = remember { AppContainer.from(context) }
    val player = container.computerPlayer
    val state by player.state.collectAsState()
    val lookup = remember { ComputerLookup(player = player, isPauseOn = { container.remotePrefs.pauseOnLookup.value }) }
    KeepPlayerOpen(player)
    BackHandler(onBack = onBack)
    Surface(color = MaterialTheme.colorScheme.surface, modifier = modifier.fillMaxSize()) {
        // A page that drops out for a moment (the computer slept) keeps its remote on screen.
        if (state.video != null) {
            PlayerRemote(player = player, lookup = lookup, container = container, onBack = onBack)
        } else {
            Column(Modifier.windowInsetsPadding(WindowInsets.safeDrawing)) {
                ComputerPlayerBar(state = state, container = container, onBack = onBack)
                ReadableWidth { inner ->
                    ComputerPlayerConnect(state = state, onRetry = player::open, modifier = inner)
                }
            }
        }
    }
    ComputerDefinition(player = player, lookup = lookup)
}

@Composable
private fun PlayerRemote(player: ComputerPlayer, lookup: ComputerLookup, container: AppContainer, onBack: () -> Unit) {
    val state by player.state.collectAsState()
    var followKey by remember { mutableIntStateOf(0) }
    var panel by rememberSaveable { mutableStateOf(ComputerPanel.LINES) }
    val parts =
        object : StageParts {
            @Composable
            override fun Line(modifier: Modifier) {
                Column(modifier) {
                    ComputerPlayerBar(state = state, container = container, onBack = onBack)
                    ComputerLine(player = player, lookup = lookup, modifier = Modifier.weight(1f).fillMaxWidth())
                }
            }

            @Composable
            override fun Lines(modifier: Modifier) {
                ComputerPanels(
                    player = player,
                    lookup = lookup,
                    panel = panel,
                    onPanel = { panel = it },
                    followKey = followKey,
                    modifier = modifier,
                )
            }

            @Composable
            override fun Controls(modifier: Modifier) {
                ComputerPlayerControls(player = player, onMove = { followKey += 1 }, modifier = modifier)
            }
        }
    LineStageLayout(parts)
}

/** The line being said, large. An open lookup keeps its line here. */
@Composable
internal fun ComputerLine(player: ComputerPlayer, lookup: ComputerLookup, modifier: Modifier = Modifier) {
    val timeline by player.subtitles.timeline.collectAsState()
    val active by player.subtitles.lastStartedCue.collectAsState()
    val line = lookup.pick?.line ?: timeline.cues.getOrNull(active)
    StageLine(
        text = line?.text,
        highlight = line?.let(lookup::rangeIn),
        hint = if (timeline.isEmpty) "The lines show here once there are subtitles." else "The first line shows here.",
        onPick = { range, anchor ->
            if (line != null) lookup.open(ComputerPick(line = line, range = range, anchor = anchor))
        },
        onMiss = lookup::close,
        modifier = modifier,
    )
}

// Serves the page while the screen is shown, and keeps the display on: the eyes are on the other one.
@Composable
private fun KeepPlayerOpen(player: ComputerPlayer) {
    val view = LocalView.current
    DisposableEffect(player, view) {
        player.open()
        view.keepScreenOn = true
        onDispose {
            view.keepScreenOn = false
            player.close()
        }
    }
}

@Composable
private fun ComputerDefinition(player: ComputerPlayer, lookup: ComputerLookup) {
    val pick = lookup.pick ?: return
    val context = LocalContext.current
    val miner = remember { VideoCardMiner(context, AppContainer.from(context).miner) }
    val sentence = remember(pick.line) { SubtitleText.forCard(pick.line.text).ifBlank { pick.line.text } }
    var picture by remember(pick.line) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(pick.line) { picture = player.picture(pick.line) }
    WordLookupPopup(
        word = pick.word,
        sentence = sentence,
        image = picture,
        anchor = pick.anchor,
        onDismiss = lookup::close,
        onMine = { details, edits ->
            val request =
                VideoCardMiner.Request(
                    word = pick.word,
                    sentence = sentence,
                    frame = picture ?: player.picture(pick.line),
                    clip = { player.clip(pick.line) },
                )
            miner.mine(request, details, edits)
        },
        loadAudio = { player.clip(pick.line) },
    )
}
