package io.github.wilsonnet.droidsentenceminer.video.sync

import io.github.wilsonnet.droidsentenceminer.video.player.SubtitleTimeline
import io.github.wilsonnet.droidsentenceminer.video.subs.SubtitleCue
import kotlinx.coroutines.flow.StateFlow

/** A playing video whose subtitles can be replaced and timed: what the Sync panel works on. */
@Suppress("ComplexInterface") // One member per thing the Sync panel shows or does.
interface SubtitleWorkbench {
    /** The video's name, to search its subtitles by. */
    val title: String

    /** The series it belongs to, blank to read it from [title]. */
    val series: String get() = title

    /** The lines. */
    val timeline: StateFlow<SubtitleTimeline>

    /** Index of the last line that started, -1 before the first. */
    val lastStartedCue: StateFlow<Int>

    /** How far all lines were shifted by hand. */
    val offsetMs: StateFlow<Long>

    /** The small shift step. */
    val stepMs: Long

    /** Shifts every line. */
    fun shiftAll(deltaMs: Long)

    /** Moves line [index] to now: with [fromIndexOnly] the lines after it too, else all. */
    fun alignCueToNow(index: Int, fromIndexOnly: Boolean)

    /** Takes the same lines with other times. */
    fun applySynced(cues: List<SubtitleCue>)

    /** Takes other lines. */
    fun use(file: SubtitleUpload)

    /** When someone speaks in the video; null when its audio can't be read. */
    suspend fun detectSpeech(onProgress: (Float) -> Unit): ActivitySignal?
}

/**
 * A subtitle file picked for a video.
 *
 * @property name its file name.
 * @property bytes the file.
 * @property cues its lines.
 * @property source where it came from (`VideoEntity.SUBTITLE_*`).
 */
@Suppress("UseDataClass") // Holds a byte array: value equality would compare references.
class SubtitleUpload(val name: String, val bytes: ByteArray, val cues: List<SubtitleCue>, val source: String)
