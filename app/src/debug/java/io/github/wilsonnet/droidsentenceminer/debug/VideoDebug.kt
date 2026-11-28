package io.github.wilsonnet.droidsentenceminer.debug

import android.app.Application
import android.net.Uri
import androidx.core.net.toUri
import io.github.wilsonnet.droidsentenceminer.video.media.MpvAudioDecoder
import io.github.wilsonnet.droidsentenceminer.video.media.SpeechDetector
import io.github.wilsonnet.droidsentenceminer.video.player.VideoPlayerActivity
import io.github.wilsonnet.droidsentenceminer.video.player.VideoSession
import io.github.wilsonnet.droidsentenceminer.video.subs.SubtitleCue
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import java.io.File

/**
 * Video player endpoints: `/video_open?file=&sub=&start=` (a file under the app's files dir or an
 * absolute path / content URI), `/video_state`, `/video_cmd?pause=&seek=&line=prev|next|replay&shift=`,
 * `/video_clip?index=` (cut a line's sentence audio, reports its length and timing).
 */
object VideoDebug {
    /** Paths answered by [handle]. */
    val PATHS = setOf("/video_open", "/video_state", "/video_cmd", "/video_clip", "/video_sync_bench")

    private const val NANOS_PER_MS = 1_000_000L
    private const val NO_PLAYER = "no player open"

    /** Answers one request. */
    fun handle(app: Application, path: String, params: Map<String, String>): JSONObject {
        val response =
            when (path) {
                "/video_open" -> open(app, params)
                "/video_cmd" -> command(params)
                "/video_clip" -> clip(params)
                "/video_sync_bench" -> syncBench(app, params)
                else -> state()
            }
        return response
    }

    private fun open(app: Application, params: Map<String, String>): JSONObject {
        val raw = params["file"].orEmpty()
        val uri = if (raw.startsWith("content:")) raw.toUri() else Uri.fromFile(resolve(app, raw))
        val sub = params["sub"]?.let { resolve(app, it).path }
        VideoPlayerActivity.start(
            context = app,
            uri = uri,
            title = uri.lastPathSegment.orEmpty(),
            subtitlePath = sub,
            startMs = params["start"]?.toLongOrNull() ?: 0,
        )
        return JSONObject().put("ok", true).put("uri", uri.toString()).put("sub", sub ?: JSONObject.NULL)
    }

    private fun failure(error: String): JSONObject = JSONObject().put("ok", false).put("error", error)

    private fun resolve(app: Application, path: String): File =
        if (path.startsWith("/")) File(path) else File(app.filesDir, path)

    private fun state(): JSONObject {
        val session = VideoPlayerActivity.current ?: return failure(NO_PLAYER)
        val state = session.player.state.value
        val timeline = session.timeline.value
        val active = timeline.activeIndex(state.positionMs)
        return JSONObject()
            .put("ok", true)
            .put("positionMs", state.positionMs)
            .put("exactPositionMs", session.player.currentPositionMs())
            .put("durationMs", state.durationMs)
            .put("paused", state.isPaused)
            .put("buffering", state.isBuffering)
            .put("loaded", state.isLoaded)
            .put("ended", state.isEnded)
            .put("video", "${state.videoWidth}x${state.videoHeight}")
            .put("hwdec", state.hwdec)
            .put("error", state.error ?: JSONObject.NULL)
            .put("cues", timeline.cues.size)
            .put("activeCue", active)
            .put("activeText", timeline.cues.getOrNull(active)?.text ?: JSONObject.NULL)
            .put("offsetMs", session.offsetMs.value)
            .put("autoPause", session.prefs.settings.value.isAutoPause)
            .put("embeddedSub", state.embeddedSubText)
    }

    private fun command(params: Map<String, String>): JSONObject {
        val session = VideoPlayerActivity.current ?: return failure(NO_PLAYER)
        params["pause"]?.let { session.player.setPaused(isPaused = it == "1") }
        params["seek"]?.toLongOrNull()?.let { session.player.seekTo(it, isExact = true) }
        params["shift"]?.toLongOrNull()?.let { session.shiftAll(it) }
        params["autopause"]?.let { v -> session.prefs.update { it.copy(isAutoPause = v == "1") } }
        when (params["line"]) {
            "prev" -> session.previousLine()
            "next" -> session.nextLine()
            "replay" -> session.replayLine()
            else -> params["cue"]?.toIntOrNull()?.let { session.seekToCue(it) }
        }
        return state()
    }

    private fun clip(params: Map<String, String>): JSONObject {
        val session = VideoPlayerActivity.current ?: return failure(NO_PLAYER)
        val index = params["index"]?.toIntOrNull() ?: session.timeline.value.activeIndex(session.player.currentPositionMs())
        val cues = session.timeline.value.cues
        val cue = cues.getOrNull(index)
        return if (cue == null) failure("no line $index") else clipOf(session = session, index = index, cue = cue)
    }

    private fun clipOf(session: VideoSession, index: Int, cue: SubtitleCue): JSONObject {
        val start = System.nanoTime()
        val segment = runBlocking { session.clipFor(cue) }
        return JSONObject()
            .put("ok", segment != null)
            .put("index", index)
            .put("text", cue.text)
            .put("cueMs", "${cue.startMs}-${cue.endMs}")
            .put("clipMs", segment?.durationMs ?: 0)
            .put("rate", segment?.sampleRate ?: 0)
            .put("channels", segment?.channels ?: 0)
            .put("tookMs", (System.nanoTime() - start) / NANOS_PER_MS)
    }

    // `/video_sync_bench?file=`: speech detection (mpv decode + VAD) time in ms.
    private fun syncBench(app: Application, params: Map<String, String>): JSONObject {
        val uri = Uri.fromFile(resolve(app, params["file"].orEmpty()))
        val t0 = System.nanoTime()
        if (params["vad"] == "0") {
            var n = 0L
            runBlocking {
                MpvAudioDecoder.decodeMono16k(context = app, uri = uri, durationMs = 0, onChunk = { n += it.size })
            }
            return JSONObject().put("decodeMs", (System.nanoTime() - t0) / NANOS_PER_MS).put("samples", n)
        }
        val signal = runBlocking { SpeechDetector().detect(app, uri) }
        return JSONObject().put("detectMs", (System.nanoTime() - t0) / NANOS_PER_MS).put("frames", signal.values.size)
    }
}
