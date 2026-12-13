package io.github.wilsonnet.droidsentenceminer.debug

import android.app.Application
import io.github.wilsonnet.droidsentenceminer.AppContainer
import io.github.wilsonnet.droidsentenceminer.localaudio.LocalAudioStatus
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject

/**
 * `/local_audio`: the collection's state and settings; `?load=1` re-reads the folder,
 * `?term=&reading=` lists the recordings a card would pick from (first = the card's), with the
 * first one's size and the time the lookup + read took.
 */
object LocalAudioDebug {
    /** Paths answered by [handle]. */
    val PATHS = setOf("/local_audio")

    private const val NANOS_PER_MS = 1_000_000L

    /** Answers one request. */
    fun handle(app: Application, params: Map<String, String>): JSONObject {
        val localAudio = AppContainer.from(app).localAudio
        return runBlocking {
            if (params["load"] == "1") localAudio.library.load() else localAudio.library.ensureLoaded()
            val folder = localAudio.prefs.folder.first()
            val json =
                JSONObject()
                    .put("ok", true)
                    .put("language", folder.language)
                    .put("folder", folder.uri ?: JSONObject.NULL)
                    .put("enabled", localAudio.prefs.enabled.first())
                    .put("server", localAudio.serving.value)
                    .put("status", status(localAudio.library.status.value))
            val term = params["term"]
            if (term != null) {
                val reading = params["reading"]
                val t0 = System.nanoTime()
                val hits = localAudio.library.lookup(term = term, reading = reading)
                val clip = localAudio.library.firstClip(term = term, reading = reading)
                val found = JSONArray()
                hits.forEach {
                    found.put(JSONObject().put("source", it.source.id).put("name", it.name).put("file", it.file))
                }
                json.put("ms", (System.nanoTime() - t0) / NANOS_PER_MS)
                json.put("hits", found)
                json.put("firstBytes", clip?.run { bytes.size } ?: 0)
            }
            json
        }
    }

    private fun status(status: LocalAudioStatus): JSONObject {
        val json = JSONObject().put("state", status::class.simpleName)
        when (status) {
            is LocalAudioStatus.Ready -> {
                json.put("label", status.folder)
                json.put(
                    "sources",
                    JSONArray(
                        status.sources.map {
                            JSONObject().put("name", it.name).put("entries", it.entries).put("folder", it.hasFolder)
                        },
                    ),
                )
            }

            is LocalAudioStatus.Failed -> {
                json.put("message", status.message)
            }

            LocalAudioStatus.Loading, LocalAudioStatus.NotSet -> {
                // Nothing more to say.
            }
        }
        return json
    }
}
