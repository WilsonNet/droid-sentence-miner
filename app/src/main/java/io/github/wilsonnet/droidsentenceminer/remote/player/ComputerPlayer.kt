package io.github.wilsonnet.droidsentenceminer.remote.player

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.SystemClock
import androidx.core.net.toUri
import io.github.wilsonnet.droidsentenceminer.audio.AudioSegment
import io.github.wilsonnet.droidsentenceminer.lang.Languages
import io.github.wilsonnet.droidsentenceminer.remote.PlaybackClock
import io.github.wilsonnet.droidsentenceminer.remote.RemoteAddress
import io.github.wilsonnet.droidsentenceminer.remote.RemotePrefs
import io.github.wilsonnet.droidsentenceminer.video.media.AudioDecoder
import io.github.wilsonnet.droidsentenceminer.video.media.SpeechDetector
import io.github.wilsonnet.droidsentenceminer.video.player.VideoPlayerPrefs
import io.github.wilsonnet.droidsentenceminer.video.subs.SubtitleCue
import io.github.wilsonnet.droidsentenceminer.video.sync.ActivitySignal
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale

/**
 * Plays the computer's own video files in its browser, controlled from here. This app serves the
 * player page; the files never leave the computer, only a card's audio and picture come over, and
 * an episode's audio to time its subtitles.
 */
@Suppress("TooManyFunctions") // One small function per button.
class ComputerPlayer(private val context: Context, private val scope: CoroutineScope, private val prefs: RemotePrefs) {
    /** The connection; internal because the listeners below are classes of their own. */
    internal val link by lazy {
        PlayerLink(
            token = prefs.token,
            scope = scope,
            files =
            PlayerLink.Files(
                page = { context.assets.open(PAGE).use { it.readBytes() } },
                folder = File(context.cacheDir, "player"),
            ),
            listener = Events(),
        )
    }
    private val mutableState = MutableStateFlow(PlayerState())
    private val clipPrefs by lazy { VideoPlayerPrefs(context) }
    private var job: Job? = null
    private var stopJob: Job? = null

    // The speech of the audio track it was found in, for the next sync.
    private var speech: Pair<String, ActivitySignal>? = null

    @Volatile internal var volumeSetAt = 0L

    @Volatile private var clock = PlaybackClock.UNKNOWN

    /** What the screen shows. */
    val state: StateFlow<PlayerState> = mutableState.asStateFlow()

    /** The video's lines. */
    val subtitles =
        PlayerSubtitles(
            shelf = SubtitleShelf(File(context.filesDir, "player-subtitles")),
            scope = scope,
            video = Lines(),
        )

    /** Where the video is now. */
    val positionMs: Long get() = clock.now()

    /** The screen opened: serve the page. */
    @Synchronized
    fun open() {
        stopJob?.cancel()
        if (job?.isActive != true) {
            val isListening = link.start()
            mutableState.update { it.copy(isPortTaken = !isListening) }
            job =
                scope.launch {
                    while (true) {
                        delay(TICK_MS)
                        subtitles.follow()
                    }
                }
        }
        val address = RemoteAddress.local()?.let { "http://$it:${PlayerLink.PORT}/${prefs.token}" }
        mutableState.update { it.copy(address = address) }
    }

    /** The screen closed: stop after a while, so a look at another screen doesn't drop the page. */
    @Synchronized
    fun close() {
        stopJob?.cancel()
        stopJob =
            scope.launch {
                delay(LINGER_MS)
                stop()
            }
    }

    @Synchronized
    private fun stop() {
        job?.cancel()
        link.stop()
        mutableState.value = PlayerState()
    }

    /** Plays or pauses. */
    fun setPaused(isPaused: Boolean) {
        clock = PlaybackClock.startingAt(positionMs = clock.now(), rate = if (isPaused) 0.0 else 1.0)
        mutableState.update { it.copy(isPaused = isPaused) }
        link.send(if (isPaused) PlayerCommand.Pause else PlayerCommand.Play)
    }

    /** Jumps to a position. */
    fun seek(positionMs: Long) {
        clock = PlaybackClock.startingAt(positionMs = positionMs, rate = clock.rate)
        subtitles.follow()
        link.send(PlayerCommand.Seek(positionMs))
    }

    /** Jumps to the start of a line. */
    fun playLine(index: Int) {
        val cues = subtitles.timeline.value.cues
        val line = cues.getOrNull(index)
        if (line != null) seek(line.startMs)
    }

    /** Plays another video of the playlist. */
    fun play(index: Int) {
        link.send(PlayerCommand.Open(index))
    }

    /** Switches the audio track. */
    fun setAudio(index: Int) {
        link.send(PlayerCommand.Audio(index))
    }

    /** Sets the volume, 0 to 1. */
    fun setVolume(value: Float) {
        volumeSetAt = SystemClock.elapsedRealtime()
        mutableState.update { it.copy(volume = value) }
        link.send(PlayerCommand.Volume(value))
    }

    /** Shows or hides the lines on the computer's screen. */
    fun toggleSubtitles() {
        mutableState.update { it.copy(areSubtitlesShown = !it.areSubtitlesShown) }
        link.send(PlayerCommand.ShowSubtitles(state.value.areSubtitlesShown))
    }

    /** The audio of [line], cut from the file with the video player's margins; null when it can't be had. */
    suspend fun clip(line: SubtitleCue): AudioSegment? {
        val margins = clipPrefs.settings.value
        val from = (line.startMs - margins.clipPadBeforeMs).coerceAtLeast(0)
        val to = line.endMs + margins.clipPadAfterMs
        val file = link.request(CLIP_TIMEOUT_MS) { id -> PlayerCommand.Clip(id = id, fromMs = from, toMs = to) }
        return file?.let { clip ->
            try {
                AudioDecoder.extractClip(context = context, uri = clip.toUri(), startMs = 0, endMs = to - from)
            } finally {
                clip.delete()
            }
        }
    }

    /** The picture of [line]: the one on screen while the video is at that line, else its middle. */
    suspend fun picture(line: SubtitleCue): Bitmap? {
        val now = positionMs
        val at = if (now in line.startMs..line.endMs) now else (line.startMs + line.endMs) / 2
        val file = link.request(CLIP_TIMEOUT_MS) { id -> PlayerCommand.Frame(id = id, atMs = at) }
        val bitmap = file?.let { BitmapFactory.decodeFile(it.path) }
        file?.delete()
        return bitmap
    }

    /** When someone speaks in the playing video, kept for the next sync. */
    internal suspend fun detectSpeech(onProgress: (Float) -> Unit): ActivitySignal? {
        val now = state.value
        val key = "${now.video?.name.orEmpty()}|${now.audioIndex}"
        val known = speech?.takeIf { it.first == key }?.second
        val file = if (known == null) link.request(EPISODE_TIMEOUT_MS) { PlayerCommand.EpisodeAudio(it) } else null
        val found =
            file?.let { audio ->
                try {
                    SpeechDetector().detect(context = context, uri = audio.toUri(), onProgress = onProgress, durationMs = now.durationMs)
                } finally {
                    audio.delete()
                }
            }
        if (found != null) speech = key to found
        return known ?: found
    }

    private inner class Lines : PlayerSubtitles.VideoOnComputer {
        override val positionMs: Long get() = clock.now()

        override fun show(name: String, cues: List<SubtitleCue>) {
            val lines = cues.map { PlayerCommand.Line(start = it.startMs, end = it.endMs, text = it.text) }
            link.send(PlayerCommand.Subtitles(video = name, cues = lines))
        }

        override suspend fun speech(onProgress: (Float) -> Unit): ActivitySignal? = detectSpeech(onProgress)
    }

    private inner class Events : PlayerLink.Listener {
        override fun onConnected() {
            val code = Languages.current.code
            link.send(PlayerCommand.Hello(listOf(code, Locale.forLanguageTag(code).isO3Language)))
            link.send(PlayerCommand.ShowSubtitles(state.value.areSubtitlesShown))
            mutableState.update { it.copy(isConnected = true) }
        }

        override fun onDisconnected() {
            clock = PlaybackClock.startingAt(positionMs = clock.now(), rate = 0.0)
            mutableState.update { it.copy(isConnected = false, isPaused = true) }
        }

        override fun onReport(report: PlayerReport) {
            when (report) {
                is PlayerReport.Playlist -> {
                    mutableState.update { it.copy(playlist = report.items, index = report.index) }
                }

                is PlayerReport.Video -> {
                    mutableState.update { it.copy(audio = report.audio, audioIndex = report.audioIndex) }
                    subtitles.open(report.name)
                }

                is PlayerReport.State -> {
                    // While the slider moves, the page still tells where it was.
                    val isVolumeSettled = SystemClock.elapsedRealtime() - volumeSetAt > VOLUME_SETTLE_MS
                    clock = PlaybackClock.startingAt(positionMs = report.positionMs, rate = if (report.isPaused) 0.0 else 1.0)
                    mutableState.update { known ->
                        known.copy(
                            durationMs = report.durationMs,
                            isPaused = report.isPaused,
                            volume = if (isVolumeSettled) report.volume else known.volume,
                        )
                    }
                }

                is PlayerReport.Failed -> {
                    // The request it answers already knows.
                }
            }
        }

        override fun onSubtitle(file: PlayerSubtitleFile) {
            subtitles.receive(file)
        }
    }

    private companion object {
        const val PAGE = "player/index.html"
        const val TICK_MS = 100L
        const val VOLUME_SETTLE_MS = 700L
        const val LINGER_MS = 10 * 60_000L
        const val CLIP_TIMEOUT_MS = 15_000L
        const val EPISODE_TIMEOUT_MS = 180_000L
    }
}
