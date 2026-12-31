package io.github.wilsonnet.droidsentenceminer.debug

import android.app.Application
import io.github.wilsonnet.droidsentenceminer.AppContainer
import kotlinx.coroutines.runBlocking
import org.json.JSONObject

/** Remote control checks without adding cards. */
internal object RemoteDebug {
    /** Paths answered by [handle]. */
    val PATHS = setOf("/remote_capture")

    private const val NANOS_PER_MS = 1_000_000L

    /** `/remote_capture?line=<index>`: records that line (default: the current one) on the computer and says what arrived. */
    fun handle(app: Application, params: Map<String, String>): JSONObject {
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
