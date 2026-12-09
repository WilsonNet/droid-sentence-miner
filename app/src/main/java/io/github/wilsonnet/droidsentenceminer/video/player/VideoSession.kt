package io.github.wilsonnet.droidsentenceminer.video.player

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Rect
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.PixelCopy
import android.view.SurfaceView
import androidx.core.graphics.createBitmap
import io.github.wilsonnet.droidsentenceminer.audio.AudioSegment
import io.github.wilsonnet.droidsentenceminer.video.media.AudioDecoder
import io.github.wilsonnet.droidsentenceminer.video.subs.SubtitleCue
import io.github.wilsonnet.droidsentenceminer.video.subs.SubtitleText
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.math.roundToInt

/**
 * What is being played.
 *
 * @property uri the playable source (content:// or file://), also read for sentence audio.
 * @property title shown in the top bar.
 * @property videoId library row, or -1 for files opened from another app.
 * @property subtitleName file name of the study subtitle, null without one.
 */
data class VideoSource(val uri: Uri, val title: String, val videoId: Long = -1, val subtitleName: String? = null)

/**
 * One open video: the mpv player, the study subtitle timeline and the subs2srs actions on it
 * (line navigation, auto-pause, manual sync, sentence clip and frame for cards).
 */
@Suppress("TooManyFunctions") // The player screen's whole action set.
class VideoSession(
    private val context: Context,
    /** The open file. */
    val source: VideoSource,
    /** Player settings. */
    val prefs: VideoPlayerPrefs,
    private val scope: CoroutineScope,
) {
    private val mutableTimeline = MutableStateFlow(SubtitleTimeline(emptyList()))
    private val mutableOffsetMs = MutableStateFlow(0L)
    private val mutableActiveCue = MutableStateFlow(-1)
    private val mutableLastStartedCue = MutableStateFlow(-1)
    private var armedCue = -1

    /** The engine. */
    val player: MpvPlayer = MpvPlayer(context)

    /** Study subtitle lines in media time. */
    val timeline: StateFlow<SubtitleTimeline> = mutableTimeline.asStateFlow()

    /** The line on screen now (-1 between lines); updated from every frame, emits only on changes. */
    val activeCue: StateFlow<Int> = mutableActiveCue.asStateFlow()

    /** The last line that started (stays on the previous line between lines): the list's highlight. */
    val lastStartedCue: StateFlow<Int> = mutableLastStartedCue.asStateFlow()

    /** Total manual shift applied since the subtitles were loaded (shown in the sync sheet). */
    val offsetMs: StateFlow<Long> = mutableOffsetMs.asStateFlow()

    /** Set by the screen: the video surface, for frame grabs. */
    @Volatile
    var surfaceView: SurfaceView? = null

    /** Called whenever the timeline is edited (sync), to persist it. */
    var onTimelineEdited: ((List<SubtitleCue>) -> Unit)? = null

    init {
        player.onPosition = { ms -> updateActive(ms) }
        scope.launch {
            combine(prefs.settings, player.state) { settings, state ->
                settings.isAutoPause && !state.isPaused && state.isLoaded
            }.distinctUntilChanged().collectLatest { isActive -> runAutoPause(isActive) }
        }
    }

    /** Opens the file at [startMs]. */
    fun open(startMs: Long) {
        val target = PlayerSources.mpvSource(context, source.uri)
        if (target == null) {
            Log.w(TAG, "cannot open ${source.uri}")
            return
        }
        player.setSubtitlesVisible(prefs.settings.value.areSubtitlesShown)
        player.load(target, startMs, isPaused = false)
    }

    /** Replaces the study subtitles (a freshly loaded or synced file). */
    fun setSubtitles(cues: List<SubtitleCue>) {
        mutableTimeline.value = SubtitleTimeline(displayed(cues))
        mutableOffsetMs.value = 0
        armedCue = -1
        updateActive(player.currentPositionMs())
    }

    /** Seeks to line [index]'s start (exact). */
    fun seekToCue(index: Int) {
        val cue = timeline.value.cues.getOrNull(index) ?: return
        armedCue = -1
        player.seekTo(cue.startMs, isExact = true)
    }

    /** Previous line (or restart the current one when already into it). */
    fun previousLine() {
        val index = timeline.value.previousIndex(player.currentPositionMs())
        if (index >= 0) seekToCue(index)
    }

    /** Next line. */
    fun nextLine() {
        val index = timeline.value.nextIndex(player.currentPositionMs())
        if (index >= 0) seekToCue(index)
    }

    /** Replays the current (or last) line and plays it. */
    fun replayLine() {
        val at = player.currentPositionMs()
        val active = timeline.value.activeIndex(at)
        val index = if (active >= 0) active else timeline.value.lastStartingAtOrBefore(at)
        if (index >= 0) {
            seekToCue(index)
            player.setPaused(isPaused = false)
        }
    }

    /**
     * Shows or hides the subtitles (study line and mpv's own track). Line navigation never
     * changes this: a listener can step back a line and hear it again without reading it.
     */
    fun toggleSubtitles() {
        prefs.update { it.copy(areSubtitlesShown = !it.areSubtitlesShown) }
        player.setSubtitlesVisible(prefs.settings.value.areSubtitlesShown)
    }

    /** Seeks back by the seek step (double tap left, ←). */
    fun seekBackStep() {
        player.seekBy(-prefs.settings.value.seekStepMs)
    }

    /** Seeks forward by the seek step (double tap right, →). */
    fun seekForwardStep() {
        player.seekBy(prefs.settings.value.seekStepMs)
    }

    /** Shifts every line by [deltaMs] (positive = later). */
    fun shiftAll(deltaMs: Long) {
        editTimeline(deltaMs) { cues -> cues.map { it.shifted(deltaMs) } }
    }

    /**
     * Moves line [index] to start at the current position, shifting [fromIndexOnly] that line and
     * the following ones (re-sync after a commercial break) or every line.
     */
    fun alignCueToNow(index: Int, fromIndexOnly: Boolean) {
        val cues = timeline.value.cues
        val cue = cues.getOrNull(index) ?: return
        val delta = player.currentPositionMs() - cue.startMs
        editTimeline(delta) { all ->
            all.mapIndexed { i, c -> if (!fromIndexOnly || i >= index) c.shifted(delta) else c }
        }
    }

    /** Replaces the timeline with a synced one (auto sync result). */
    fun applySynced(cues: List<SubtitleCue>) {
        mutableTimeline.value = SubtitleTimeline(displayed(cues))
        armedCue = -1
        updateActive(player.currentPositionMs())
        onTimelineEdited?.invoke(timeline.value.cues)
    }

    /** The line's sentence audio cut from the file, padded per settings. */
    suspend fun clipFor(cue: SubtitleCue): AudioSegment? {
        val settings = prefs.settings.value
        val start = (cue.startMs - settings.clipPadBeforeMs).coerceAtLeast(0)
        val end = cue.endMs + settings.clipPadAfterMs
        return AudioDecoder.extractClip(context = context, uri = source.uri, startMs = start, endMs = end)
    }

    /** The video frame on screen right now, cropped to the picture (no subtitles, no controls). */
    suspend fun grabFrame(): Bitmap? {
        val view = surfaceView
        val isReady = view != null && view.width > 0 && view.height > 0 && view.holder.surface.isValid
        return if (view != null && isReady) copyFrame(view) else null
    }

    // PixelCopy of the picture area of [view]; null when the copy fails.
    private suspend fun copyFrame(view: SurfaceView): Bitmap? {
        val width = view.width
        val height = view.height
        val state = player.state.value
        val crop =
            PlayerSources.pictureRect(
                surfaceW = width,
                surfaceH = height,
                videoW = state.videoWidth,
                videoH = state.videoHeight,
                marginRight = player.videoMarginRight,
            )
        val bitmap = createBitmap(width = crop.width(), height = crop.height())
        val result =
            suspendCancellableCoroutine { cont ->
                PixelCopy.request(view, crop, bitmap, { code -> cont.resume(code) }, Handler(Looper.getMainLooper()))
            }
        return if (result == PixelCopy.SUCCESS) bitmap else null
    }

    /** Stops the player and frees it. */
    fun release() {
        player.release()
    }

    private fun updateActive(ms: Long) {
        val timeline = mutableTimeline.value
        mutableActiveCue.value = timeline.activeIndex(ms)
        mutableLastStartedCue.value = timeline.lastStartingAtOrBefore(ms)
    }

    private fun editTimeline(deltaMs: Long, edit: (List<SubtitleCue>) -> List<SubtitleCue>) {
        val edited = edit(timeline.value.cues)
        mutableTimeline.value = SubtitleTimeline(edited.sortedBy { it.startMs })
        mutableOffsetMs.value += deltaMs
        armedCue = -1
        updateActive(player.currentPositionMs())
        onTimelineEdited?.invoke(edited)
    }

    // Polls the exact position while playing and pauses at the end of each line it saw start.
    private suspend fun runAutoPause(isActive: Boolean) {
        armedCue = -1
        if (!isActive) return
        while (scope.isActive) {
            val at = player.currentPositionMs()
            val cues = timeline.value.cues
            val active = timeline.value.activeIndex(at)
            if (active >= 0 && at < cues[active].endMs - AUTO_PAUSE_LEAD_MS) armedCue = active
            val armed = cues.getOrNull(armedCue)
            if (armed != null && at >= armed.endMs - AUTO_PAUSE_LEAD_MS) {
                armedCue = -1
                player.setPaused(isPaused = true)
            }
            delay(AUTO_PAUSE_POLL_MS)
        }
    }

    private companion object {
        const val TAG = "DSM-Video"
        const val AUTO_PAUSE_POLL_MS = 16L
        const val AUTO_PAUSE_LEAD_MS = 40L
    }
}

// Sorted by start, half-width katakana (TV captions) shown as normal kana.
internal fun displayed(cues: List<SubtitleCue>): List<SubtitleCue> {
    val shown = cues.map { it.copy(text = SubtitleText.forDisplay(it.text)) }
    return shown.sortedBy { it.startMs }
}

internal fun SubtitleCue.shifted(deltaMs: Long): SubtitleCue =
    copy(startMs = startMs + deltaMs, endMs = endMs + deltaMs)

/** Opening sources for mpv and mapping the picture inside the surface. */
internal object PlayerSources {
    /** An mpv source for [uri]: a path for files, `fdclose://N` (mpv owns the fd) for content URIs. */
    fun mpvSource(context: Context, uri: Uri): String? {
        val source =
            when (uri.scheme) {
                "file" -> {
                    uri.path
                }

                "content" -> {
                    runCatching { context.contentResolver.openFileDescriptor(uri, "r")?.detachFd() }
                        .onFailure { Log.w("DSM-Video", "open $uri", it) }
                        .getOrNull()
                        ?.let { "fdclose://$it" }
                }

                else -> {
                    uri.toString()
                }
            }
        return source
    }

    /**
     * The video picture's rect inside a [surfaceW]x[surfaceH] surface (mpv letterboxes to fit),
     * with [marginRight] of the width kept free on the right (`video-margin-ratio-right`).
     */
    fun pictureRect(surfaceW: Int, surfaceH: Int, videoW: Int, videoH: Int, marginRight: Float = 0f): Rect {
        val areaW = (surfaceW * (1f - marginRight.coerceIn(minimumValue = 0f, maximumValue = 1f))).roundToInt().coerceAtLeast(1)
        val rect =
            if (videoW <= 0 || videoH <= 0) {
                Rect(0, 0, areaW, surfaceH)
            } else {
                val scale = minOf(a = areaW / videoW.toFloat(), b = surfaceH / videoH.toFloat())
                val w = (videoW * scale).roundToInt().coerceIn(minimumValue = 1, maximumValue = areaW)
                val h = (videoH * scale).roundToInt().coerceIn(minimumValue = 1, maximumValue = surfaceH)
                val left = (areaW - w) / 2
                val top = (surfaceH - h) / 2
                Rect(left, top, left + w, top + h)
            }
        return rect
    }
}
