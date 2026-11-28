package io.github.wilsonnet.droidsentenceminer.debug

import android.app.Application
import io.github.wilsonnet.droidsentenceminer.video.jimaku.JimakuClient
import io.github.wilsonnet.droidsentenceminer.video.jimaku.JimakuEntry
import io.github.wilsonnet.droidsentenceminer.video.jimaku.JimakuException
import io.github.wilsonnet.droidsentenceminer.video.jimaku.JimakuFile
import io.github.wilsonnet.droidsentenceminer.video.jimaku.JimakuFiles
import io.github.wilsonnet.droidsentenceminer.video.jimaku.JimakuPrefs
import io.github.wilsonnet.droidsentenceminer.video.jimaku.JimakuQuery
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject

/**
 * `/jimaku_key?set=` (save the Jimaku API key; `set=` empty clears it) and
 * `/jimaku_search?q=&anime=1|0&episode=&file=&entry=&download=` (search; `entry=` lists that
 * entry's files, narrowed to `episode`; `download=<file name>` downloads one and lists the
 * subtitles inside; `file=` derives `q`/`episode` from a video file name like the sheet does).
 */
object JimakuDebug {
    /** Paths answered by [handle]. */
    val PATHS = setOf("/jimaku_key", "/jimaku_search")

    private const val KEY_TAIL = 4
    private const val OK = "ok"
    private const val NAME = "name"
    private const val ANIME = "anime"

    /** Answers one request for a path in [PATHS]; null for any other path. */
    fun handle(app: Application, path: String, params: Map<String, String>): JSONObject? {
        val prefs = JimakuPrefs(app)
        val response =
            when (path) {
                "/jimaku_key" -> key(prefs = prefs, params = params)
                "/jimaku_search" -> search(prefs = prefs, params = params)
                else -> null
            }
        return response
    }

    private fun key(prefs: JimakuPrefs, params: Map<String, String>): JSONObject {
        val key =
            runBlocking {
                params["set"]?.let { prefs.setApiKey(it) }
                prefs.currentKey()
            }
        return JSONObject().put(OK, true).put("hasKey", key.isNotEmpty()).put("keyTail", key.takeLast(KEY_TAIL))
    }

    private fun search(prefs: JimakuPrefs, params: Map<String, String>): JSONObject {
        val derived = JimakuQuery.from(seriesTitle = params["q"].orEmpty(), fileName = params["file"].orEmpty())
        val episode = params["episode"]?.toIntOrNull() ?: derived.episode
        val isAnime = params[ANIME] != "0"
        val out = JSONObject().put("query", derived.text).put("episode", episode ?: JSONObject.NULL).put(ANIME, isAnime)
        runBlocking {
            val key = prefs.currentKey()
            val entryId = params["entry"]?.toLongOrNull()
            try {
                if (entryId == null) {
                    val entries = JimakuClient().search(apiKey = key, query = derived.text, isAnime = isAnime)
                    out.put("entries", JSONArray(entries.map { describe(it) }))
                } else {
                    files(out = out, key = key, entryId = entryId, episode = episode, download = params["download"])
                }
                out.put(OK, true)
            } catch (e: JimakuException) {
                out
                    .put(OK, false)
                    .put("problem", e.problem.name)
                    .put("title", e.title)
                    .put("advice", e.advice)
                    .put("detail", e.message.orEmpty())
                    .put("retryAfter", e.retryAfterSeconds)
            }
        }
        return out
    }

    private suspend fun files(out: JSONObject, key: String, entryId: Long, episode: Int?, download: String?) {
        val client = JimakuClient()
        val files = client.files(apiKey = key, entryId = entryId)
        val forEpisode = JimakuFiles.forEpisode(files = files, episode = episode).map { it.name }
        out.put("files", JSONArray(files.map { describe(it) })).put("forEpisode", JSONArray(forEpisode))
        val file = files.firstOrNull { it.name == download }
        if (file != null) {
            val subtitles = client.download(apiKey = key, file = file, episode = episode)
            val names = subtitles.map { JSONObject().put(NAME, it.name).put("bytes", it.bytes.size) }
            out.put("subtitles", JSONArray(names))
        }
    }

    private fun describe(entry: JimakuEntry): JSONObject {
        val json =
            JSONObject()
                .put("id", entry.id)
                .put(NAME, entry.name)
                .put("japanese", entry.japaneseName ?: JSONObject.NULL)
                .put("english", entry.englishName ?: JSONObject.NULL)
                .put(ANIME, entry.flags.isAnime)
                .put("movie", entry.flags.isMovie)
        return json
    }

    private fun describe(file: JimakuFile): JSONObject =
        JSONObject().put(NAME, file.name).put("size", file.size).put("url", file.url)
}
