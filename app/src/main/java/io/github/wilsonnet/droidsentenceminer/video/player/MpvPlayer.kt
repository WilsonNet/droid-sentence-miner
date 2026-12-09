package io.github.wilsonnet.droidsentenceminer.video.player

import android.content.Context
import android.util.Log
import android.view.Surface
import dev.jdtech.mpv.MPVLib
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlin.math.roundToLong

/**
 * What the player shows right now, published from mpv's event thread.
 *
 * @property positionMs playback position (mpv `time-pos`), published at most every [MpvPlayer.UI_POSITION_STEP_MS]
 *   (per-frame updates would recompose the UI every frame); [MpvPlayer.onPosition] gets every frame.
 * @property durationMs file duration, 0 until known.
 * @property isPaused whether playback is paused (by the user or by sentence auto-pause).
 * @property isBuffering whether mpv waits for data (`paused-for-cache`) or is seeking.
 * @property isLoaded whether a file is open and playable.
 * @property isEnded whether playback reached the end (keep-open keeps the last frame).
 * @property speed playback speed factor.
 * @property videoWidth displayed video width in px (aspect-corrected) (0 until known).
 * @property videoHeight decoded video height in px.
 * @property hwdec active hardware decoder (`hwdec-current`), empty = software.
 * @property embeddedSubText text of the current line of mpv's own (embedded) subtitle track.
 * @property embeddedSubStartMs start of [embeddedSubText] in ms, or -1.
 * @property embeddedSubEndMs end of [embeddedSubText] in ms, or -1.
 * @property trackListJson mpv's `track-list` as JSON (audio/subtitle tracks of the file).
 * @property error last load error, null when fine.
 */
data class PlayerState(
    val positionMs: Long = 0,
    val durationMs: Long = 0,
    val isPaused: Boolean = true,
    val isBuffering: Boolean = false,
    val isLoaded: Boolean = false,
    val isEnded: Boolean = false,
    val speed: Double = 1.0,
    val videoWidth: Int = 0,
    val videoHeight: Int = 0,
    val hwdec: String = "",
    val embeddedSubText: String = "",
    val embeddedSubStartMs: Long = -1,
    val embeddedSubEndMs: Long = -1,
    val trackListJson: String = "",
    val error: String? = null,
)

/**
 * One libmpv instance (mpv-android's engine) rendering into a [Surface]: hardware decoding via
 * MediaCodec straight into mpv's GL output, libass for styled subtitles, FFmpeg demuxers for
 * every container. Options follow mpv-android's tuned defaults; see [MpvOptions].
 *
 * Thread-safety: libmpv's client API is thread-safe; property events arrive on mpv's event
 * thread and only update [state].
 */
@Suppress("TooManyFunctions") // A thin facade over mpv's command/property API.
class MpvPlayer(context: Context) : MPVLib.EventObserver {
    private val mpv: MPVLib = checkNotNull(MPVLib.create(context.applicationContext)) { "libmpv could not be created" }
    private val mutableState = MutableStateFlow(PlayerState())
    private var isReleased = false
    private var hasSurface = false
    private var pendingLoad: Array<String>? = null

    @Volatile private var lastPositionMs = 0L

    /** Live player state. */
    val state: StateFlow<PlayerState> = mutableState.asStateFlow()

    /** Called on mpv's event thread with every position update (each displayed frame). */
    @Volatile
    var onPosition: ((Long) -> Unit)? = null

    /** Fraction of the surface width kept free on the right (see [setVideoMarginRight]). */
    @Volatile
    var videoMarginRight: Float = 0f
        private set

    init {
        MpvOptions.apply(mpv, context)
        mpv.init()
        // Options that only exist as properties after init.
        mpv.setOptionString(name = "save-position-on-quit", value = "no")
        mpv.setOptionString(name = FORCE_WINDOW, value = "no")
        mpv.addObserver(this)
        OBSERVED.forEach { (name, format) -> mpv.observeProperty(name, format) }
    }

    /** Starts rendering into [surface] (from SurfaceHolder.Callback.surfaceCreated). */
    fun attachSurface(surface: Surface) {
        if (isReleased) return
        mpv.attachSurface(surface)
        hasSurface = true
        mpv.setOptionString(name = FORCE_WINDOW, value = "yes")
        mpv.setPropertyString(property = "vo", value = MpvOptions.VIDEO_OUTPUT)
        // A file opened before the surface existed would start without video: load it now.
        pendingLoad?.let { mpv.command(it) }
        pendingLoad = null
    }

    /** Tells mpv the surface's new size in px (surfaceChanged). */
    fun resizeSurface(width: Int, height: Int) {
        if (isReleased) return
        mpv.setPropertyString(property = "android-surface-size", value = "${width}x$height")
        // Hardware decoding renders straight into the surface, so a paused frame isn't redrawn at
        // the new size (rotation kept a stretched, offset picture until play): decode it again.
        if (state.value.isPaused && state.value.isLoaded) seekTo(currentPositionMs(), isExact = true)
    }

    /** Stops rendering (surfaceDestroyed); playback state is kept. */
    fun detachSurface() {
        if (isReleased) return
        hasSurface = false
        mpv.setPropertyString(property = "vo", value = "null")
        mpv.setOptionString(name = FORCE_WINDOW, value = "no")
        mpv.detachSurface()
    }

    /** Opens [source] (a path, `fdclose://N` or URL) paused or playing at [startMs]. */
    fun load(source: String, startMs: Long, isPaused: Boolean) {
        if (isReleased) return
        mutableState.update { PlayerState(isPaused = isPaused) }
        mpv.setPropertyBoolean(PAUSE, isPaused)
        val start = if (startMs > 0) "start=${startMs / MS_PER_SECOND_DOUBLE}" else "start=0"
        val command = arrayOf("loadfile", source, "replace", "-1", start)
        if (hasSurface) mpv.command(command) else pendingLoad = command
    }

    /** Pauses or resumes. */
    fun setPaused(isPaused: Boolean) {
        if (isReleased) return
        mpv.setPropertyBoolean(PAUSE, isPaused)
    }

    /** Toggles pause; at the end of the file, restarts from the beginning. */
    fun togglePause() {
        if (isReleased) return
        if (state.value.isEnded) {
            seekTo(0, isExact = false)
            setPaused(isPaused = false)
        } else {
            mpv.command(arrayOf("cycle", PAUSE))
        }
    }

    /** Seeks to [positionMs]; [isExact] decodes up to the exact frame (subtitle starts). */
    fun seekTo(positionMs: Long, isExact: Boolean = true) {
        if (isReleased) return
        val seconds = positionMs.coerceAtLeast(0) / MS_PER_SECOND_DOUBLE
        mpv.command(arrayOf(SEEK, seconds.toString(), if (isExact) "absolute+exact" else "absolute+keyframes"))
        lastPositionMs = positionMs.coerceAtLeast(0)
        onPosition?.invoke(lastPositionMs)
        mutableState.update { it.copy(positionMs = positionMs.coerceAtLeast(0), isEnded = false) }
    }

    /** Seeks [deltaMs] relative to now. */
    fun seekBy(deltaMs: Long) {
        if (isReleased) return
        mpv.command(arrayOf(SEEK, (deltaMs / MS_PER_SECOND_DOUBLE).toString(), "relative+exact"))
    }

    /** Sets the playback speed (audio pitch-corrected by mpv's scaletempo2). */
    fun setSpeed(speed: Double) {
        if (isReleased) return
        mpv.setPropertyDouble(SPEED, speed)
    }

    /** Picks an mpv track ([type] "aid" / "sid" / "secondary-sid"), "no" disables it. */
    fun selectTrack(type: String, id: String) {
        if (isReleased) return
        mpv.setPropertyString(property = type, value = id)
    }

    /** Whether mpv draws its own subtitles (embedded tracks) on the video. */
    fun setSubtitlesVisible(isVisible: Boolean) {
        if (isReleased) return
        mpv.setPropertyBoolean("sub-visibility", isVisible)
    }

    /**
     * Keeps [ratio] of the surface width free on the right (a side panel sliding over it): mpv
     * re-centres the picture in the rest without resizing the surface, so the decoder keeps running.
     */
    fun setVideoMarginRight(ratio: Float) {
        if (isReleased || ratio == videoMarginRight) return
        videoMarginRight = ratio
        mpv.setPropertyDouble("video-margin-ratio-right", ratio.toDouble())
    }

    /** The exact playback position, read synchronously (frame-accurate for the subtitle overlay). */
    fun currentPositionMs(): Long {
        val seconds = if (isReleased) null else mpv.getPropertyDouble(TIME_POS)
        return seconds?.let { (it * MS_PER_SECOND_DOUBLE).roundToLong() } ?: lastPositionMs
    }

    /** Frees the native player; the instance is unusable afterwards. */
    fun release() {
        if (isReleased) return
        isReleased = true
        mpv.removeObserver(this)
        mpv.destroy()
    }

    override fun eventProperty(property: String) {
        // Properties that became unavailable (e.g. `duration` while loading).
        if (property == SUB_TEXT) mutableState.update { it.copy(embeddedSubText = "") }
    }

    override fun eventProperty(property: String, value: Long) {
        when (property) {
            "dwidth" -> mutableState.update { it.copy(videoWidth = value.toInt()) }
            "dheight" -> mutableState.update { it.copy(videoHeight = value.toInt()) }
            else -> logOther(property, value)
        }
    }

    override fun eventProperty(property: String, value: Boolean) {
        when (property) {
            PAUSE -> mutableState.update { it.copy(isPaused = value) }
            "paused-for-cache", "seeking" -> mutableState.update { it.copy(isBuffering = value) }
            "eof-reached" -> mutableState.update { it.copy(isEnded = value) }
            else -> logOther(property, value)
        }
    }

    override fun eventProperty(property: String, value: Double) {
        val ms = (value * MS_PER_SECOND_DOUBLE).roundToLong()
        when (property) {
            TIME_POS -> publishPosition(ms)
            DURATION -> mutableState.update { it.copy(durationMs = ms) }
            SPEED -> mutableState.update { it.copy(speed = value) }
            "sub-start" -> mutableState.update { it.copy(embeddedSubStartMs = ms) }
            "sub-end" -> mutableState.update { it.copy(embeddedSubEndMs = ms) }
            else -> logOther(property, value)
        }
    }

    override fun eventProperty(property: String, value: String) {
        when (property) {
            SUB_TEXT -> mutableState.update { it.copy(embeddedSubText = value) }
            "hwdec-current" -> mutableState.update { it.copy(hwdec = value) }
            "track-list" -> mutableState.update { it.copy(trackListJson = value) }
            else -> logOther(property, value)
        }
    }

    private fun logOther(property: String, value: Any) {
        if (Log.isLoggable(TAG, Log.VERBOSE)) {
            Log.v(TAG, "$property=$value")
        }
    }

    private fun publishPosition(ms: Long) {
        lastPositionMs = ms
        onPosition?.invoke(ms)
        val shown = state.value.positionMs
        if (ms < shown || ms - shown >= UI_POSITION_STEP_MS) mutableState.update { it.copy(positionMs = ms) }
    }

    override fun event(eventId: Int) {
        when (eventId) {
            MPVLib.MpvEvent.MPV_EVENT_FILE_LOADED -> {
                mutableState.update { it.copy(isLoaded = true, error = null) }
            }

            MPVLib.MpvEvent.MPV_EVENT_END_FILE -> {
                // An end before the file ever loaded is a failure to open it.
                if (!state.value.isLoaded) mutableState.update { it.copy(error = "mpv could not open the file") }
            }

            MPVLib.MpvEvent.MPV_EVENT_PLAYBACK_RESTART -> {
                mutableState.update { it.copy(isBuffering = false) }
            }

            else -> {
                // Other events carry nothing the UI shows.
            }
        }
    }

    /** Constants. */
    companion object {
        /** Granularity of [PlayerState.positionMs]. */
        const val UI_POSITION_STEP_MS = 250L
        private const val TAG = "DSM-Mpv"
        private const val MS_PER_SECOND_DOUBLE = 1000.0
        private const val FORCE_WINDOW = "force-window"
        private const val PAUSE = "pause"
        private const val SPEED = "speed"
        private const val TIME_POS = "time-pos"
        private const val SUB_TEXT = "sub-text"
        private const val SEEK = "seek"
        private const val DURATION = "duration"
        private val OBSERVED =
            listOf(
                TIME_POS to MPVLib.MpvFormat.MPV_FORMAT_DOUBLE,
                DURATION to MPVLib.MpvFormat.MPV_FORMAT_DOUBLE,
                PAUSE to MPVLib.MpvFormat.MPV_FORMAT_FLAG,
                "paused-for-cache" to MPVLib.MpvFormat.MPV_FORMAT_FLAG,
                "seeking" to MPVLib.MpvFormat.MPV_FORMAT_FLAG,
                "eof-reached" to MPVLib.MpvFormat.MPV_FORMAT_FLAG,
                SPEED to MPVLib.MpvFormat.MPV_FORMAT_DOUBLE,
                "dwidth" to MPVLib.MpvFormat.MPV_FORMAT_INT64,
                "dheight" to MPVLib.MpvFormat.MPV_FORMAT_INT64,
                "hwdec-current" to MPVLib.MpvFormat.MPV_FORMAT_STRING,
                SUB_TEXT to MPVLib.MpvFormat.MPV_FORMAT_STRING,
                "sub-start" to MPVLib.MpvFormat.MPV_FORMAT_DOUBLE,
                "sub-end" to MPVLib.MpvFormat.MPV_FORMAT_DOUBLE,
                "track-list" to MPVLib.MpvFormat.MPV_FORMAT_STRING,
            )
    }
}
