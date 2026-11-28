package io.github.wilsonnet.droidsentenceminer.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import io.github.wilsonnet.droidsentenceminer.video.player.VideoPlayerSettings
import io.github.wilsonnet.droidsentenceminer.video.player.VideoSession
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private const val BIG_STEP_MS = 1_000L
private const val MS_PER_SECOND_DOUBLE = 1000.0

/**
 * Subtitle sync tools: automatic (to the audio or to a reference subtitle), manual offset steps,
 * and "bring the previous / current / next line to now" (optionally only from that line on, for
 * a commercial break).
 */
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
fun VideoSyncPanel(session: VideoSession, modifier: Modifier = Modifier) {
    Column(verticalArrangement = Arrangement.spacedBy(20.dp), modifier = modifier.padding(16.dp)) {
        VideoAutoSyncSection(session)
        ManualOffsetSection(session)
        LineToNowSection(session)
    }
}

// Offset readout and ±step buttons.
@OptIn(ExperimentalLayoutApi::class)
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
private fun ManualOffsetSection(session: VideoSession) {
    val offset by session.offsetMs.collectAsState()
    val settings by session.prefs.settings.collectAsState()
    val step = settings.syncStepMs
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Offset", style = MaterialTheme.typography.titleSmall)
        Text(
            "${signedSeconds(offset)} s (later = subtitles appear later)",
            style = MaterialTheme.typography.bodyMedium,
            fontFamily = FontFamily.Monospace,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { session.shiftAll(-BIG_STEP_MS) }) { Text("−1 s") }
            OutlinedButton(onClick = { session.shiftAll(-step) }) { Text("−$step ms") }
            OutlinedButton(onClick = { session.shiftAll(step) }) { Text("+$step ms") }
            OutlinedButton(onClick = { session.shiftAll(BIG_STEP_MS) }) { Text("+1 s") }
        }
    }
}

// Previous / current / next line to the current playback position.
@OptIn(ExperimentalLayoutApi::class)
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
private fun LineToNowSection(session: VideoSession) {
    val timeline by session.timeline.collectAsState()
    var isFromLineOn by rememberSaveable { mutableStateOf(false) }
    val current by session.lastStartedCue.collectAsState()
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Line to now", style = MaterialTheme.typography.titleSmall)
        Text(
            "Pause where a line is spoken, then move that line here; every other line keeps its distance.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            FilledTonalButton(onClick = { session.alignCueToNow(current - 1, isFromLineOn) }, enabled = current >= 1) {
                Text("Previous")
            }
            FilledTonalButton(onClick = { session.alignCueToNow(current, isFromLineOn) }, enabled = current >= 0) {
                Text("Current")
            }
            FilledTonalButton(onClick = {
                session.alignCueToNow(current + 1, isFromLineOn)
            }, enabled = current + 1 < timeline.cues.size) {
                Text("Next")
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.weight(1f)) {
                Text("Only from that line on", style = MaterialTheme.typography.bodyMedium)
                Text(
                    "Fix the part after a commercial break without moving what's already right.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(checked = isFromLineOn, onCheckedChange = { isFromLineOn = it })
        }
        timeline.cues.getOrNull(current)?.let { cue ->
            Text(
                text = "Current: ${formatTime(cue.startMs)}  ${cue.text.replace(oldChar = '\n', newChar = ' ')}",
                style = MaterialTheme.typography.bodySmall,
                maxLines = 2,
            )
        }
    }
}

/** Player settings: auto-pause, lookup pause, clip padding, subtitle size. */
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
fun VideoSettingsPanel(session: VideoSession, modifier: Modifier = Modifier) {
    val settings by session.prefs.settings.collectAsState()
    val update = session.prefs::update
    Column(verticalArrangement = Arrangement.spacedBy(16.dp), modifier = modifier.padding(16.dp)) {
        SettingSwitch("Auto-pause at the end of each line", settings.isAutoPause) { v ->
            update { it.copy(isAutoPause = v) }
        }
        SettingSwitch("Pause while looking up a word", settings.isPauseOnLookup) { v ->
            update { it.copy(isPauseOnLookup = v) }
        }
        SettingSlider(
            label = "Subtitle size: ${settings.subtitleSizeSp} sp",
            value = settings.subtitleSizeSp.toFloat(),
            range = SUB_MIN_SP..SUB_MAX_SP,
        ) { v -> update { it.copy(subtitleSizeSp = v.roundToInt()) } }
        SettingSlider(
            label = "Card audio starts ${settings.clipPadBeforeMs} ms before the line",
            value = settings.clipPadBeforeMs.toFloat(),
            range = 0f..PAD_MAX_MS,
        ) { v -> update { it.copy(clipPadBeforeMs = roundTo(v)) } }
        SettingSlider(
            label = "Card audio ends ${settings.clipPadAfterMs} ms after the line",
            value = settings.clipPadAfterMs.toFloat(),
            range = 0f..PAD_MAX_MS,
        ) { v -> update { it.copy(clipPadAfterMs = roundTo(v)) } }
        OutlinedButton(onClick = { update { VideoPlayerSettings() } }) { Text("Reset to defaults") }
    }
}

private const val SUB_MIN_SP = 14f
private const val SUB_MAX_SP = 48f
private const val PAD_MAX_MS = 1500f
private const val PAD_ROUND_MS = 50

// A labelled switch row.
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
private fun SettingSwitch(label: String, isChecked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Switch(checked = isChecked, onCheckedChange = onChange)
    }
}

// A labelled slider.
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
private fun SettingSlider(label: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    Column {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Slider(value = value, onValueChange = onChange, valueRange = range)
    }
}

private fun roundTo(value: Float): Long = (value / PAD_ROUND_MS).roundToInt() * PAD_ROUND_MS.toLong()

/** `+1.250` / `−0.300`. */
internal fun signedSeconds(ms: Long): String {
    val sign = if (ms < 0) "−" else "+"
    return sign + String.format(Locale.ROOT, "%.3f", abs(ms) / MS_PER_SECOND_DOUBLE)
}
