package io.github.wilsonnet.droidsentenceminer.ui.screens

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect
import io.github.wilsonnet.droidsentenceminer.remote.player.ComputerPlayer
import io.github.wilsonnet.droidsentenceminer.ui.components.LinePicker
import io.github.wilsonnet.droidsentenceminer.video.subs.SubtitleCue

/** A word picked in a line: the line, the character range and its window bounds. */
@Suppress("UseDataClass") // Each tap is a new pick; value equality would skip recompositions.
internal class ComputerPick(val line: SubtitleCue, val range: IntRange, val anchor: Rect) {
    /** The word as written in the line. */
    val word: String get() = line.text.substring(startIndex = range.first, endIndex = range.last + 1)
}

/** The open lookup of the computer's player: the video pauses when it opens and goes on when it closes. */
internal class ComputerLookup(private val player: ComputerPlayer, private val isPauseOn: () -> Boolean) : LinePicker {
    /** The picked word, null when no definition is open. */
    var pick: ComputerPick? by mutableStateOf(null)
        private set

    private var isResumeDue = false

    override val isOpen: Boolean get() = pick != null

    override fun rangeIn(index: Int): IntRange? = lineAt(index)?.let(::rangeIn)

    /** The looked-up word's range in [line], null when it isn't there. */
    fun rangeIn(line: SubtitleCue): IntRange? = pick?.takeIf { it.line == line }?.range

    override fun pick(index: Int, range: IntRange, anchor: Rect) {
        val line = lineAt(index)
        if (line != null) open(ComputerPick(line = line, range = range, anchor = anchor))
    }

    /** Opens the definition of a word, or moves the open one to it. */
    fun open(next: ComputerPick) {
        if (pick == null) {
            isResumeDue = isPauseOn() && !player.state.value.isPaused
            if (isResumeDue) player.setPaused(isPaused = true)
        }
        pick = next
    }

    private fun lineAt(index: Int): SubtitleCue? {
        val cues = player.subtitles.timeline.value.cues
        return cues.getOrNull(index)
    }

    override fun close() {
        pick = null
        if (isResumeDue) player.setPaused(isPaused = false)
        isResumeDue = false
    }
}
