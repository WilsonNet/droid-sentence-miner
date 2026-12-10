package io.github.wilsonnet.droidsentenceminer.debug

import android.app.Application
import android.graphics.Bitmap
import io.github.wilsonnet.droidsentenceminer.AppContainer
import io.github.wilsonnet.droidsentenceminer.manga.MangaVolumeEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * `/manga_volume`: the manga library without the picker. `?import=<path>` imports a `.cbz`/`.pdf`
 * file the app can read (copy it into `files/` with `run-as` first on Android 11+); no argument
 * lists the volumes; `?id=&page=` decodes one page the way the reader does and reports its size and
 * milliseconds, `&out=<name>` also saves it as `files/manga-debug/<name>.png` (feed that path to
 * `/manga_ocr?engine=reader`); `?delete=<id>` removes a volume.
 */
internal object VolumeDebug {
    private const val NANOS_PER_MS = 1_000_000L
    private const val PNG_QUALITY = 100
    private const val OK = "ok"

    /** Answers one `/manga_volume` request. */
    fun handle(app: Application, params: Map<String, String>): JSONObject {
        val container = AppContainer.from(app)
        val repo = container.mangaRepo
        val importPath = params["import"]
        val id = params["id"]?.toLongOrNull()
        val deleteId = params["delete"]?.toLongOrNull()
        return runBlocking {
            when {
                importPath != null -> {
                    val file = File(importPath)
                    val volume = repo.importCbzFile(sourceFile = file, displayName = file.name)
                    JSONObject().put(OK, true).put("volume", describe(volume, repo.entriesOf(volume)))
                }

                deleteId != null -> {
                    val volume = repo.db.volumeDao().getVolume(deleteId)
                    volume?.let { repo.deleteVolume(it) }
                    JSONObject().put(OK, volume != null)
                }

                id != null -> {
                    page(app = app, id = id, params = params)
                }

                else -> {
                    val dao = repo.db.volumeDao()
                    val volumes = dao.observeVolumes().first()
                    val list = JSONArray(volumes.map { describe(volume = it, entries = emptyList()) })
                    JSONObject().put(OK, true).put("volumes", list)
                }
            }
        }
    }

    private suspend fun page(app: Application, id: Long, params: Map<String, String>): JSONObject {
        val repo = AppContainer.from(app).mangaRepo
        val volume = repo.db.volumeDao().getVolume(id) ?: return JSONObject().put(OK, false).put("error", "no volume $id")
        val index = params["page"]?.toIntOrNull() ?: 0
        val entries = repo.entriesOf(volume)
        repo.bitmaps.evictVolume(id)
        val started = System.nanoTime()
        val bitmap = repo.decodePage(volume = volume, entries = entries, pageIndex = index)
        val ms = (System.nanoTime() - started) / NANOS_PER_MS
        val out = params["out"]
        val saved =
            if (bitmap != null && out != null) {
                val file = File(app.filesDir, "manga-debug/$out.png")
                file.parentFile?.mkdirs()
                file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, PNG_QUALITY, it) }
                file.absolutePath
            } else {
                null
            }
        return JSONObject()
            .put(OK, bitmap != null)
            .put("entry", entries.getOrNull(index) ?: JSONObject.NULL)
            .put("width", bitmap?.width ?: 0)
            .put("height", bitmap?.height ?: 0)
            .put("ms", ms)
            .put("file", saved ?: JSONObject.NULL)
    }

    private fun describe(volume: MangaVolumeEntity, entries: List<String>): JSONObject {
        val json =
            JSONObject()
                .put("id", volume.id)
                .put("title", volume.title)
                .put("pages", volume.pageCount)
                .put("path", volume.cbzPath)
                .put("cover", volume.coverPath ?: JSONObject.NULL)
                .put("firstEntries", JSONArray(entries.take(3)))
        return json
    }
}
