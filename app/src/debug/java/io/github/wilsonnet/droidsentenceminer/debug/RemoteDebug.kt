package io.github.wilsonnet.droidsentenceminer.debug

import android.app.Application
import io.github.wilsonnet.droidsentenceminer.AppContainer
import kotlinx.coroutines.runBlocking
import org.json.JSONObject

/** Remote control checks without adding cards. */
internal object RemoteDebug {
    /** Paths answered by [handle]. */
    val PATHS = setOf("/remote_capture", "/computer_player")

    private const val NANOS_PER_MS = 1_000_000L

    /**
     * `/remote_capture?line=<index>`: records that line (default: the current one) in asbplayer and says what arrived.
     * `/computer_player?line=<index>`: the computer's player.
     */
    fun handle(app: Application, path: String, params: Map<String, String>): JSONObject =
        if (path == "/computer_player") computerPlayer(app, params) else capture(app, params)

    // State of the computer's player; with `line=<index>`, the audio and picture a card would get.
    private fun computerPlayer(app: Application, params: Map<String, String>): JSONObject {
        val player = AppContainer.from(app).computerPlayer
        val state = player.state.value
        val cues = player.subtitles.timeline.value.cues
        val response =
            JSONObject()
                .put("ok", state.isConnected)
                .put("address", state.address)
                .put("video", state.video?.name)
                .put("playlist", state.playlist.size)
                .put("positionMs", player.positionMs)
                .put("paused", state.isPaused)
                .put("audioIndex", state.audioIndex)
                .put("cues", cues.size)
                .put("active", player.subtitles.lastStartedCue.value)
                .put("offsetMs", player.subtitles.offsetMs.value)
        val line = params["line"]?.toIntOrNull()?.let(cues::getOrNull)
        if (line != null) {
            val start = System.nanoTime()
            val clip = runBlocking { player.clip(line) }
            val clipped = System.nanoTime()
            val picture = runBlocking { player.picture(line) }
            response.put("text", line.text).put("startMs", line.startMs).put("endMs", line.endMs)
            response.put("clipMs", clip?.durationMs ?: 0).put("clipTookMs", (clipped - start) / NANOS_PER_MS)
            response.put("picture", picture?.let { "${it.width}x${it.height}" })
            response.put("pictureTookMs", (System.nanoTime() - clipped) / NANOS_PER_MS)
        }
        return response
    }

    private fun capture(app: Application, params: Map<String, String>): JSONObject {
        val remote = AppContainer.from(app).asbplayer
        val state = remote.state.value
        val line = state.lines.getOrNull(params["line"]?.toIntOrNull() ?: state.activeLine)
        val response = JSONObject().put("ok", line != null)
        if (line != null) {
            val start = System.nanoTime()
            val kinds = listOf("audio", "image")
            val capture = runBlocking { remote.capture(line = line, kinds = kinds, returnToMs = line.startMs) }
            response.put("text", line.text)
            response.put("ms", (System.nanoTime() - start) / NANOS_PER_MS)
            response.put("audioBytes", capture?.audio?.size ?: 0)
            response.put("imageBytes", capture?.image?.size ?: 0)
        }
        return response
    }
}
