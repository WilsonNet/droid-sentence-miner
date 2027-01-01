package io.github.wilsonnet.droidsentenceminer.remote.asbplayer

import android.os.SystemClock
import androidx.compose.runtime.Immutable
import io.github.wilsonnet.droidsentenceminer.remote.RemoteAddress
import io.github.wilsonnet.droidsentenceminer.remote.RemotePrefs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.util.UUID

/**
 * What the remote shows.
 *
 * @property address what to enter as asbplayer's WebSocket server URL; null without a network.
 * @property isPortTaken another app holds the port, so asbplayer can't connect.
 * @property isConnected asbplayer is connected.
 * @property methods what the connected asbplayer can do; empty until it told.
 * @property media the videos open in the browser.
 * @property current the one being followed.
 * @property lines its subtitle lines ([track] only).
 * @property track the track shown.
 * @property activeLine index of the last line that started, -1 before the first.
 * @property isPaused the video is paused.
 */
@Immutable
data class AsbRemoteState(
    val address: String? = null,
    val isPortTaken: Boolean = false,
    val isConnected: Boolean = false,
    val methods: Set<String> = emptySet(),
    val media: List<AsbMedia> = emptyList(),
    val current: AsbMedia? = null,
    val lines: List<AsbLine> = emptyList(),
    val track: Int = 0,
    val activeLine: Int = -1,
    val isPaused: Boolean = true,
) {
    /** This asbplayer tells where the video is (1.25 and newer), so its lines can be followed. */
    val isFollowable: Boolean get() = AsbProtocol.PLAYBACK in methods

    /** This asbplayer runs its shortcuts for us: play/pause, and show/hide its subtitles. */
    val hasShortcuts: Boolean get() = AsbProtocol.SHORTCUT in methods
}

/**
 * Follows and controls the video asbplayer plays in the computer's browser. It lives in the app,
 * not in the screen: leaving the screen keeps the connection for [LINGER_MS], because asbplayer
 * takes up to ten seconds to come back.
 */
@Suppress("TooManyFunctions") // One small function per button and per thing polled.
class AsbplayerRemote(private val scope: CoroutineScope, private val prefs: RemotePrefs) {
    private val link by lazy { AsbplayerLink(token = prefs.token, scope = scope) }
    private val mutableState = MutableStateFlow(AsbRemoteState())

    // A command was sent: read the state again now instead of at the next poll.
    private val nudge = Channel<Unit>(Channel.CONFLATED)
    private val toggling = Mutex()
    private var job: Job? = null
    private var stopJob: Job? = null
    private var allLines: List<AsbLine> = emptyList()
    private var preferredId: String? = null
    private var linesKey: String = ""

    // The last known position and when it was read, to place the current line between polls.
    @Volatile private var clock = UNKNOWN

    /** What the screen shows. */
    val state: StateFlow<AsbRemoteState> = mutableState.asStateFlow()

    /** Where the video is now, by the last reading. */
    val positionMs: Long get() = clock.now()

    /** The screen opened: listen for asbplayer and follow the video. */
    @Synchronized
    fun open() {
        stopJob?.cancel()
        if (job?.isActive != true) {
            val isListening = link.start()
            mutableState.update { it.copy(isPortTaken = !isListening) }
            job =
                scope.launch {
                    launch { followConnection() }
                    launch { followClock() }
                }
        }
        refreshAddress()
    }

    /** The screen closed: stop after a while. */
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
        mutableState.value = AsbRemoteState()
        linesKey = ""
    }

    /** Reads this device's address again (the network may have changed). */
    fun refreshAddress() {
        val host = RemoteAddress.local()
        val address = host?.let { "ws://$it:${AsbplayerLink.PORT}${AsbplayerLink.PATH}/${prefs.token}" }
        mutableState.update { it.copy(address = address) }
    }

    /** Follows another of the open videos. */
    fun select(media: AsbMedia) {
        preferredId = media.id
        nudge.trySend(Unit)
    }

    /** Shows another subtitle track. */
    fun showTrack(number: Int) {
        mutableState.update { it.copy(track = number) }
        publishLines()
    }

    /** Plays or pauses the video. */
    fun setPaused(isPaused: Boolean) {
        clock = Clock(positionMs = clock.now(), atMs = SystemClock.elapsedRealtime(), rate = if (isPaused) 0.0 else 1.0)
        mutableState.update { it.copy(isPaused = isPaused) }
        scope.launch {
            // The shortcut only toggles: one at a time, and only when the video isn't there already.
            toggling.withLock {
                val playback = AsbProtocol.playback(link.call(AsbProtocol.PLAYBACK, target()))
                if (playback != null && playback.isPaused != isPaused) link.call(AsbProtocol.SHORTCUT, shortcut(AsbProtocol.TOGGLE_PLAY))
            }
            nudge.trySend(Unit)
        }
    }

    /** Shows or hides asbplayer's subtitles on the computer's screen. */
    fun toggleSubtitles() {
        command(AsbProtocol.SHORTCUT, shortcut(AsbProtocol.TOGGLE_SUBTITLES))
    }

    /** Jumps to the start of a line. */
    fun playLine(index: Int) {
        val line = state.value.lines.getOrNull(index)
        if (line != null) seek(line.startMs)
    }

    /** Jumps to a position. */
    fun seek(positionMs: Long) {
        moveClock(positionMs)
        command(SEEK, seekParams(positionMs))
    }

    /**
     * Has asbplayer record [line]: it plays the line once on the computer, then the video goes back
     * to [returnToMs]. Null when nothing came back in time.
     */
    suspend fun capture(line: AsbLine, kinds: List<String>, returnToMs: Long): AsbCapture? {
        // asbplayer records the line under the playhead.
        link.call(SEEK, seekParams(line.startMs + INSIDE_LINE_MS))
        awaitInside(line)
        val cardId = UUID.randomUUID().toString()
        val params =
            target() +
                mapOf(
                    "fields" to JsonObject(emptyMap()),
                    "postMineAction" to JsonPrimitive(0),
                    "asbplayerCardId" to JsonPrimitive(cardId),
                    "forceCapture" to JsonArray(kinds.map(::JsonPrimitive)),
                )
        val published = (link.call(method = "mine-subtitle", params = params)?.get("published") as? JsonPrimitive)?.content
        val capture = if (published == "true") awaitCard(cardId, line) else null
        // Negative: where the video was isn't known, so it stays after the line.
        if (returnToMs >= 0) seek(returnToMs)
        return capture
    }

    private suspend fun awaitInside(line: AsbLine) {
        // Without a position to wait for, a short pause has to do: a long one would miss the line.
        withTimeoutOrNull(if (state.value.isFollowable) SEEK_TIMEOUT_MS else BLIND_SEEK_MS) {
            var position = -1L
            while (position !in line.startMs until line.endMs) {
                delay(SEEK_POLL_MS)
                val answer = link.call(AsbProtocol.PLAYBACK, target())
                position = AsbProtocol.playback(answer)?.positionMs ?: -1L
            }
        }
    }

    private suspend fun awaitCard(cardId: String, line: AsbLine): AsbCapture? {
        val filter = JsonObject(mapOf("cardIds" to JsonArray(listOf(JsonPrimitive(cardId)))))
        val params = mapOf("filter" to filter, "limit" to JsonPrimitive(1))
        val capture =
            withTimeoutOrNull(line.endMs - line.startMs + CARD_TIMEOUT_MS) {
                var card: AsbCapture? = null
                while (card == null) {
                    delay(CARD_POLL_MS)
                    card = AsbProtocol.capture(link.call(method = "get-mining-history", params = params, timeoutMs = CARD_TIMEOUT_MS))
                }
                card
            }
        return capture
    }

    private fun command(method: String, params: Map<String, JsonElement>) {
        scope.launch {
            link.call(method, params)
            nudge.trySend(Unit)
        }
    }

    private fun target(): Map<String, JsonElement> {
        val id = state.value.current?.id
        return if (id == null) emptyMap() else mapOf("mediaId" to JsonPrimitive(id))
    }

    private fun shortcut(name: String): Map<String, JsonElement> = target() + ("name" to JsonPrimitive(name))

    private fun seekParams(positionMs: Long): Map<String, JsonElement> {
        val seconds = JsonPrimitive(positionMs / MS_PER_SECOND)
        return target() + ("timestamp" to seconds)
    }

    private suspend fun followConnection() {
        while (true) {
            // Another browser can have another asbplayer version: ask each what it can do.
            val browser = link.client.first { it != null }
            val methods = AsbProtocol.methods(link.call("rpc.discover"))
            mutableState.update { it.copy(isConnected = true, methods = methods) }
            var polls = 0
            while (link.client.value === browser) {
                if (polls % MEDIA_EVERY == 0 || state.value.current == null) refreshMedia()
                refreshPlayback()
                polls++
                withTimeoutOrNull(POLL_MS) { nudge.receive() }
            }
            linesKey = ""
            clock = UNKNOWN
            mutableState.update {
                it.copy(isConnected = false, media = emptyList(), current = null, lines = emptyList(), activeLine = -1)
            }
        }
    }

    private suspend fun refreshMedia() {
        val result = link.call("get-bound-media") ?: return
        val media = AsbProtocol.media(result)
        val current = AsbLines.choose(media = media, preferredId = preferredId)
        val tracks = current?.tracks.orEmpty()
        val hasTrack = tracks.any { it.number == state.value.track }
        val track = if (hasTrack) state.value.track else tracks.firstOrNull()?.number ?: 0
        // Another video: the old position says nothing about it.
        if (current?.id != state.value.current?.id) clock = UNKNOWN
        mutableState.update { it.copy(media = media, current = current, track = track) }
    }

    private suspend fun refreshPlayback() {
        val current = state.value.current
        val asked = SystemClock.elapsedRealtime()
        val answer = if (current != null && state.value.isFollowable) link.call(AsbProtocol.PLAYBACK, target()) else null
        val playback = AsbProtocol.playback(answer)
        if (playback != null) {
            // Read about halfway through the round trip.
            val readAt = (asked + SystemClock.elapsedRealtime()) / 2
            clock = Clock(positionMs = playback.positionMs, atMs = readAt, rate = if (playback.isPaused) 0.0 else playback.rate)
            mutableState.update { it.copy(isPaused = playback.isPaused) }
        }
        refreshLines(current, playback?.revision.orEmpty())
    }

    private suspend fun refreshLines(current: AsbMedia?, revision: String) {
        val key = listOf(current?.id, revision, current?.tracks).joinToString("|")
        if (key == linesKey) return
        val result = if (current == null || current.tracks.isEmpty()) null else link.call("get-subtitles", target())
        allLines = AsbProtocol.lines(result)
        // Loaded subtitles that came back empty are asked for again.
        linesKey = if (allLines.isEmpty() && !current?.tracks.isNullOrEmpty()) "" else key
        publishLines()
    }

    private fun publishLines() {
        mutableState.update { now ->
            val lines = allLines.filter { it.track == now.track }
            now.copy(lines = lines, activeLine = AsbLines.lastStarted(lines, clock.now()))
        }
    }

    private suspend fun followClock() {
        while (true) {
            delay(TICK_MS)
            showActiveLine()
        }
    }

    private fun moveClock(positionMs: Long) {
        clock = Clock(positionMs = positionMs, atMs = SystemClock.elapsedRealtime(), rate = clock.rate)
        showActiveLine()
    }

    // Emits only when the line changes (an equal state isn't sent).
    private fun showActiveLine() {
        mutableState.update { it.copy(activeLine = AsbLines.lastStarted(it.lines, clock.now())) }
    }

    private class Clock(val positionMs: Long, val atMs: Long, val rate: Double) {
        fun now(): Long = positionMs + ((SystemClock.elapsedRealtime() - atMs) * rate).toLong()
    }

    private companion object {
        // Before every line, and standing still.
        val UNKNOWN = Clock(positionMs = -1, atMs = 0, rate = 0.0)
        const val SEEK = "seek-timestamp"
        const val BLIND_SEEK_MS = 600L
        const val LINGER_MS = 10 * 60_000L
        const val POLL_MS = 700L
        const val MEDIA_EVERY = 4
        const val TICK_MS = 100L
        const val MS_PER_SECOND = 1000.0
        const val INSIDE_LINE_MS = 60L
        const val SEEK_TIMEOUT_MS = 5_000L
        const val SEEK_POLL_MS = 100L
        const val CARD_POLL_MS = 400L
        const val CARD_TIMEOUT_MS = 15_000L
    }
}
