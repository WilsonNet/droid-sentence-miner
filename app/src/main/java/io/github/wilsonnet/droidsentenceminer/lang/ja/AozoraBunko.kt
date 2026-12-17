package io.github.wilsonnet.droidsentenceminer.lang.ja

import io.github.wilsonnet.droidsentenceminer.library.EpubWriter
import io.github.wilsonnet.droidsentenceminer.library.LibraryEnv
import io.github.wilsonnet.droidsentenceminer.library.LibraryHttp
import io.github.wilsonnet.droidsentenceminer.library.LibrarySource
import io.github.wilsonnet.droidsentenceminer.library.SourceHit
import io.github.wilsonnet.droidsentenceminer.library.SourceRef
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.util.UUID
import java.util.concurrent.TimeUnit
import java.util.zip.ZipInputStream

/**
 * 青空文庫 (Aozora Bunko): 17,000+ public-domain Japanese works typed in by volunteers. Search
 * runs on the device over the official index (2 MB zip, fetched on the first search and every
 * 30 days); a book is its XHTML file converted to a vertical EPUB by [AozoraEpub].
 */
object AozoraBunko : LibrarySource {
    override val id = "aozora"
    override val name = "青空文庫"
    override val homepage = "https://www.aozora.gr.jp"

    private const val INDEX_URL = "https://www.aozora.gr.jp/index_pages/list_person_all_extended_utf8.zip"
    private const val INDEX_FILE = "library/aozora-index.tsv"
    private const val GAIJI_ASSET = "library/jisx0213.tsv"
    private const val INDEX_MAX_AGE_DAYS = 30L
    private const val NOTE_TRANSLATION = "Translation"
    private const val NOTE_OLD_KANA = "旧仮名"

    private val indexLock = Mutex()

    @Volatile
    private var works: List<AozoraWork>? = null

    @Volatile
    private var converter: AozoraEpub? = null

    override suspend fun search(env: LibraryEnv, query: String, language: String): List<SourceHit> {
        val hits = AozoraIndex.search(works = index(env), query = query)
        return hits.map { work ->
            val note =
                when {
                    work.isTranslation -> NOTE_TRANSLATION
                    NOTE_OLD_KANA in work.orthography -> NOTE_OLD_KANA
                    else -> null
                }
            SourceHit(
                ref =
                SourceRef(
                    source = id,
                    sourceId = work.workId,
                    title = work.fullTitle,
                    author = work.author,
                    language = language,
                    url = work.xhtmlUrl,
                ),
                note = note,
            )
        }
    }

    override suspend fun fetchEpub(env: LibraryEnv, ref: SourceRef, onProgress: (Float?) -> Unit): File {
        val listed = ref.url ?: index(env).firstOrNull { it.workId == ref.sourceId }?.xhtmlUrl
        val url = listed ?: throw IOException("Not in Aozora's index")
        val page = File(env.cacheDir, "library/aozora-${ref.sourceId}-${UUID.randomUUID()}.html")
        val epub = File(env.cacheDir, "library/aozora-${ref.sourceId}-${UUID.randomUUID()}.epub")
        try {
            LibraryHttp.download(http = env.http, url = url, into = page, onProgress = onProgress)
            onProgress(null)
            convert(env = env, page = page, ref = ref, into = epub)
        } finally {
            page.delete()
        }
        return epub
    }

    override fun pageOf(ref: SourceRef): String? {
        val url = ref.url ?: return null
        val card = url.substringBefore("/files/")
        return "$card/card${ref.sourceId}.html"
    }

    private suspend fun convert(
        env: LibraryEnv,
        page: File,
        ref: SourceRef,
        into: File,
        io: CoroutineDispatcher = Dispatchers.IO,
    ) {
        withContext(io) {
            val draft = converter(env).convert(bytes = page.readBytes(), title = ref.title, author = ref.author)
            EpubWriter.write(draft = draft, into = into)
        }
    }

    private fun converter(env: LibraryEnv): AozoraEpub =
        converter ?: AozoraEpub(AozoraEpub.parseGaiji(env.readAsset(GAIJI_ASSET).toString(Charsets.UTF_8))).also {
            converter = it
        }

    // The index, from memory, from the saved file, or downloaded (first search, or older than 30 days).
    private suspend fun index(env: LibraryEnv, io: CoroutineDispatcher = Dispatchers.IO): List<AozoraWork> =
        indexLock.withLock {
            works ?: withContext(io) {
                val file = File(env.filesDir, INDEX_FILE)
                val age = System.currentTimeMillis() - file.lastModified()
                val isFresh = file.isFile && age < TimeUnit.DAYS.toMillis(INDEX_MAX_AGE_DAYS)
                val loaded = if (isFresh) AozoraIndex.load(file) else downloadIndex(env = env, into = file)
                loaded.also { works = it }
            }
        }

    private suspend fun downloadIndex(env: LibraryEnv, into: File): List<AozoraWork> {
        val zip = File(env.cacheDir, "library/aozora-index-${UUID.randomUUID()}.zip")
        return try {
            LibraryHttp.download(http = env.http, url = INDEX_URL, into = zip, onProgress = {})
            val parsed =
                ZipInputStream(zip.inputStream().buffered()).use { input ->
                    var entry = input.nextEntry
                    while (entry != null && !entry.name.endsWith(".csv")) entry = input.nextEntry
                    if (entry == null) throw IOException("No CSV in Aozora's index")
                    input.bufferedReader(Charsets.UTF_8).use { AozoraIndex.fromCsv(it) }
                }
            AozoraIndex.save(works = parsed, file = into)
            parsed
        } catch (e: IOException) {
            // An old index beats none.
            if (into.isFile) AozoraIndex.load(into) else throw e
        } finally {
            zip.delete()
        }
    }
}
