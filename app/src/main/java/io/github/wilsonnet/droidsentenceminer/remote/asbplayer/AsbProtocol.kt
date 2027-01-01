package io.github.wilsonnet.droidsentenceminer.remote.asbplayer

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import java.util.Base64

/**
 * asbplayer's external API (JSON-RPC 2.0, `external-api/openrpc.json` in its repository): requests
 * out, results in. Anything missing or malformed reads as absent, never throws.
 */
@Suppress("TooManyFunctions") // One small reader per result, and the JSON getters they share.
object AsbProtocol {
    /** Tells the position, asbplayer 1.25 and newer. */
    const val PLAYBACK = "get-playback-state"

    /** Runs one of asbplayer's keyboard shortcuts by name; only in the fork's build (see `docs/usage.md`). */
    const val SHORTCUT = "shortcut"

    /** The shortcut that plays or pauses. */
    const val TOGGLE_PLAY = "togglePlay"

    /** The shortcut that shows or hides asbplayer's subtitles. */
    const val TOGGLE_SUBTITLES = "toggleSubtitles"

    private const val DRM_PROTECTED = 1

    /** A request frame. */
    fun request(id: String, method: String, params: Map<String, JsonElement> = emptyMap()): String {
        val frame =
            mapOf(
                "jsonrpc" to JsonPrimitive("2.0"),
                "id" to JsonPrimitive(id),
                "method" to JsonPrimitive(method),
                "params" to JsonObject(params),
            )
        return JsonObject(frame).toString()
    }

    /** A response frame, null when [text] isn't one. */
    fun response(text: String): Response? {
        val frame = runCatching { Json.parseToJsonElement(text) }.getOrNull() as? JsonObject
        val id = frame?.string("id")
        return if (frame == null || id == null) null else Response(id = id, result = frame["result"] as? JsonObject)
    }

    /** Method names of an `rpc.discover` result. */
    fun methods(result: JsonObject?): Set<String> = result.objects("methods").mapNotNull { it.string("name") }.toSet()

    /** The videos of a `get-bound-media` result. */
    fun media(result: JsonObject?): List<AsbMedia> {
        val media =
            result.objects("media").mapNotNull { item ->
                val id = item.string("id")
                val tracks = item.objects("loadedSubtitles").map(::track)
                val isActive = item.boolean("active") == true
                val title = item.string("title").orEmpty()
                id?.let { AsbMedia(id = it, title = title, tracks = tracks, isActive = isActive) }
            }
        return media
    }

    /** The lines of a `get-subtitles` result, in time order, blank ones dropped. */
    fun lines(result: JsonObject?): List<AsbLine> {
        val lines = result.objects("subtitles").mapNotNull { line(it) }
        return lines.filter { it.text.isNotBlank() }.sortedBy { it.startMs }
    }

    private fun track(item: JsonObject): AsbTrack =
        AsbTrack(number = item.long("trackNumber")?.toInt() ?: 0, name = item.string("fileName").orEmpty())

    private fun line(item: JsonObject): AsbLine? {
        val start = item.long("start")
        val end = item.long("end")
        if (start == null || end == null) return null
        return AsbLine(startMs = start, endMs = end, text = item.string("text").orEmpty().trim(), track = item.long("track")?.toInt() ?: 0)
    }

    /** The state of a `get-playback-state` result, null when the video is gone. */
    fun playback(result: JsonObject?): AsbPlayback? {
        val state = result?.get("playbackState") as? JsonObject
        val position = state?.long("currentTimeMs")
        if (state == null || position == null) return null
        return AsbPlayback(
            positionMs = position,
            isPaused = state.boolean("paused") == true,
            rate = state.double("playbackRate") ?: 1.0,
            revision = state.string("subtitlesRevision").orEmpty(),
        )
    }

    /** The first card of a `get-mining-history` result, null while it isn't saved yet. */
    fun capture(result: JsonObject?): AsbCapture? {
        val card = result.objects("cards").firstOrNull() ?: return null
        val audio = card["audio"] as? JsonObject
        val image = card["image"] as? JsonObject
        return AsbCapture(
            audio = bytes(audio),
            audioExtension = audio?.string("extension").orEmpty(),
            image = bytes(image),
            isDrmProtected = audio?.long("error")?.toInt() == DRM_PROTECTED,
        )
    }

    private fun bytes(media: JsonObject?): ByteArray? {
        val base64 = if (media == null || media["error"] != null) "" else media.string("base64").orEmpty()
        return runCatching { Base64.getMimeDecoder().decode(base64) }.getOrNull()?.takeIf { it.isNotEmpty() }
    }

    private fun JsonObject?.objects(name: String): List<JsonObject> {
        val items = this?.get(name) as? JsonArray
        return items?.filterIsInstance<JsonObject>().orEmpty()
    }

    private fun JsonObject.string(name: String): String? = (this[name] as? JsonPrimitive)?.contentOrNull

    private fun JsonObject.double(name: String): Double? = (this[name] as? JsonPrimitive)?.doubleOrNull

    private fun JsonObject.long(name: String): Long? = double(name)?.toLong()

    private fun JsonObject.boolean(name: String): Boolean? = (this[name] as? JsonPrimitive)?.booleanOrNull

    /**
     * A response.
     *
     * @property id the request's id.
     * @property result null when asbplayer answered with an error.
     */
    data class Response(val id: String, val result: JsonObject?)
}
