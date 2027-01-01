package io.github.wilsonnet.droidsentenceminer.ui.screens

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect
import io.github.wilsonnet.droidsentenceminer.anki.AnkiResult
import io.github.wilsonnet.droidsentenceminer.anki.CardEdits
import io.github.wilsonnet.droidsentenceminer.dict.TermLookup
import io.github.wilsonnet.droidsentenceminer.remote.asbplayer.AsbLine
import io.github.wilsonnet.droidsentenceminer.remote.asbplayer.AsbplayerCardMiner
import io.github.wilsonnet.droidsentenceminer.remote.asbplayer.AsbplayerRemote

/** A word picked in the transcript: its line, the character range and its window bounds. */
@Suppress("UseDataClass") // Each tap is a new pick; value equality would skip recompositions.
internal class RemotePick(val line: AsbLine, val range: IntRange, val anchor: Rect)

/**
 * The open lookup of the remote. The video on the computer pauses when it opens and goes on when it
 * closes; a card still being recorded then finishes first.
 */
internal class RemoteLookup(
    private val remote: AsbplayerRemote,
    private val miner: AsbplayerCardMiner,
    private val isPauseOn: () -> Boolean,
) {
    /** The picked word, null when no definition is open. */
    var pick: RemotePick? by mutableStateOf(null)
        private set

    private var isResumeDue = false
    private var isMining = false
    private var positionMs = 0L

    /** The picked word's range in [line], null when it isn't in that line. */
    fun rangeIn(line: AsbLine): IntRange? = pick?.takeIf { it.line == line }?.range

    /** Opens the definition of a word, or moves the open one to it. */
    fun open(next: RemotePick) {
        if (pick == null && !isMining) {
            val state = remote.state.value
            positionMs = remote.positionMs
            isResumeDue = isPauseOn() && state.hasShortcuts && !state.isPaused
            if (isResumeDue) remote.setPaused(isPaused = true)
        }
        pick = next
    }

    /** Closes the definition. */
    fun close() {
        pick = null
        if (!isMining) resume()
    }

    /** Adds the picked word's card with the audio and picture asbplayer records. */
    suspend fun mine(
        from: RemotePick,
        sentence: String,
        details: TermLookup.LookupDetails?,
        edits: CardEdits?,
    ): AnkiResult<String> {
        isMining = true
        val result =
            try {
                miner.mine(
                    word = from.line.text.substring(startIndex = from.range.first, endIndex = from.range.last + 1),
                    sentence = sentence,
                    source = AsbplayerCardMiner.Source(line = from.line, returnToMs = positionMs),
                    details = details,
                    edits = edits,
                )
            } finally {
                isMining = false
                if (pick == null) resume()
            }
        return result
    }

    private fun resume() {
        if (isResumeDue) remote.setPaused(isPaused = false)
        isResumeDue = false
    }
}
