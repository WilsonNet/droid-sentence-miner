package io.github.wilsonnet.droidsentenceminer.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import io.github.wilsonnet.droidsentenceminer.remote.asbplayer.AsbRemoteState
import io.github.wilsonnet.droidsentenceminer.ui.components.LinePicker
import io.github.wilsonnet.droidsentenceminer.ui.components.LineTranscript
import io.github.wilsonnet.droidsentenceminer.ui.components.TranscriptLines

/** Every line of the video asbplayer plays; see [LineTranscript]. */
@Composable
internal fun RemoteTranscript(
    state: AsbRemoteState,
    lookup: RemoteLookup,
    followKey: Int,
    onPlayLine: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val lines = state.lines
    val transcript =
        TranscriptLines(
            size = lines.size,
            active = state.activeLine,
            startMs = { lines[it].startMs },
            text = { lines[it].text },
        )
    val picker =
        object : LinePicker {
            override val isOpen: Boolean get() = lookup.pick != null

            override fun rangeIn(index: Int): IntRange? = lookup.rangeIn(lines[index])

            override fun pick(index: Int, range: IntRange, anchor: Rect) {
                lookup.open(RemotePick(line = lines[index], range = range, anchor = anchor))
            }

            override fun close() {
                lookup.close()
            }
        }
    LineTranscript(lines = transcript, picker = picker, followKey = followKey, onPlayLine = onPlayLine, modifier = modifier)
}
