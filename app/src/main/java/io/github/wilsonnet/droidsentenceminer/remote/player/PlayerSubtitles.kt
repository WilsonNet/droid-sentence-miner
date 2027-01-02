package io.github.wilsonnet.droidsentenceminer.remote.player

import android.util.Log
import io.github.wilsonnet.droidsentenceminer.video.player.SubtitleTimeline
import io.github.wilsonnet.droidsentenceminer.video.player.displayed
import io.github.wilsonnet.droidsentenceminer.video.subs.SubtitleCue
import io.github.wilsonnet.droidsentenceminer.video.subs.SubtitleFiles
import io.github.wilsonnet.droidsentenceminer.video.subs.SubtitleParser
import io.github.wilsonnet.droidsentenceminer.video.sync.ActivitySignal
import io.github.wilsonnet.droidsentenceminer.video.sync.SubtitleTiming
import io.github.wilsonnet.droidsentenceminer.video.sync.SubtitleUpload
import io.github.wilsonnet.droidsentenceminer.video.sync.SubtitleWorkbench
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * The lines of the video playing on the computer. They live here, where they are read, looked up and
 * timed; the page only draws them.
 */
class PlayerSubtitles(
    private val shelf: SubtitleShelf,
    private val scope: CoroutineScope,
    private val video: VideoOnComputer,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) : SubtitleWorkbench {
    /** What the lines belong to. */
    interface VideoOnComputer {
        /** Where it is now. */
        val positionMs: Long

        /** Draws [cues] over the video called [name]. */
        fun show(name: String, cues: List<SubtitleCue>)

        /** When someone speaks in it. */
        suspend fun speech(onProgress: (Float) -> Unit): ActivitySignal?
    }

    private val mutableTimeline = MutableStateFlow(SubtitleTimeline(emptyList()))
    private val mutableActive = MutableStateFlow(-1)
    private val mutableOffset = MutableStateFlow(0L)

    // The video the lines are for, by file name; empty for none.
    @Volatile private var name: String = ""

    override val title: String get() = name
    override val series: String = ""
    override val timeline: StateFlow<SubtitleTimeline> = mutableTimeline.asStateFlow()
    override val lastStartedCue: StateFlow<Int> = mutableActive.asStateFlow()
    override val offsetMs: StateFlow<Long> = mutableOffset.asStateFlow()
    override val stepMs: Long = STEP_MS

    /** Another video opened: takes the lines it had last time. Reads the disk. */
    @Synchronized
    fun open(next: String) {
        if (next == name) {
            // The page was reloaded: it has no lines yet.
            video.show(name, timeline.value.cues)
        } else {
            name = next
            put(shelf.read(next))
        }
    }

    /**
     * A subtitle file came from the computer, maybe before the news that its video opened. One found
     * next to the video doesn't replace lines already timed.
     */
    @Synchronized
    fun receive(file: PlayerSubtitleFile) {
        if (file.isPicked || shelf.read(file.video).isEmpty()) {
            val cues = SubtitleParser.parse(content = SubtitleFiles.decode(file.bytes), fileName = file.name).cues
            when {
                cues.isEmpty() -> Log.w(TAG, "no lines in ${file.name}")
                file.video == name -> change(cues)
                else -> shelf.write(video = file.video, cues = cues)
            }
        }
    }

    /** Finds the line being said. */
    fun follow() {
        mutableActive.value = timeline.value.lastStartingAtOrBefore(video.positionMs)
    }

    override fun shiftAll(deltaMs: Long) {
        mutableOffset.value += deltaMs
        change(SubtitleTiming.shift(timeline.value.cues, deltaMs), isShift = true)
    }

    override fun alignCueToNow(index: Int, fromIndexOnly: Boolean) {
        val cues = timeline.value.cues
        val cue = cues.getOrNull(index) ?: return
        val now = video.positionMs
        mutableOffset.value += now - cue.startMs
        val moved =
            if (fromIndexOnly) {
                SubtitleTiming.alignFrom(cues = cues, index = index, timeMs = now)
            } else {
                SubtitleTiming.alignCueTo(cues = cues, index = index, timeMs = now)
            }
        change(moved, isShift = true)
    }

    override fun applySynced(cues: List<SubtitleCue>) {
        change(cues, isShift = true)
    }

    override fun use(file: SubtitleUpload) {
        change(file.cues)
    }

    override suspend fun detectSpeech(onProgress: (Float) -> Unit): ActivitySignal? = video.speech(onProgress)

    private fun change(cues: List<SubtitleCue>, isShift: Boolean = false) {
        if (!isShift) mutableOffset.value = 0
        put(cues, isNew = !isShift)
        val to = name
        if (to.isNotEmpty()) scope.launch(io) { shelf.write(video = to, cues = cues) }
    }

    private fun put(cues: List<SubtitleCue>, isNew: Boolean = true) {
        if (isNew) mutableOffset.value = 0
        mutableTimeline.value = SubtitleTimeline(displayed(cues.filter { it.text.isNotBlank() }))
        follow()
        video.show(name, timeline.value.cues)
    }

    private companion object {
        const val TAG = "DSM-Player"
        const val STEP_MS = 100L
    }
}
