package io.github.wilsonnet.droidsentenceminer.library.sources

import io.github.wilsonnet.droidsentenceminer.library.EpubChapter
import io.github.wilsonnet.droidsentenceminer.library.EpubDraft
import io.github.wilsonnet.droidsentenceminer.library.EpubWriter
import io.github.wilsonnet.droidsentenceminer.library.LibraryEnv
import io.github.wilsonnet.droidsentenceminer.library.LibraryHttp
import io.github.wilsonnet.droidsentenceminer.library.LibrarySource
import io.github.wilsonnet.droidsentenceminer.library.SourceHit
import io.github.wilsonnet.droidsentenceminer.library.SourceRef
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.io.IOException
import java.net.URLEncoder
import java.util.UUID

/**
 * Wikisource in the study language (de.wikisource.org, fr.wikisource.org…): proofread
 * transcriptions, many not on Gutenberg. Search is the wiki's search API (main namespace,
 * subpages dropped). A book is built here from the parse API — the work's page, then its
 * chapters (subpages, one level deep, two when the first level are contents pages) — since
 * Wikimedia's ws-export answered 503 or ran past three minutes for whole novels.
 */
object Wikisource : LibrarySource {
    override val id = "wikisource"
    override val name = "Wikisource"
    override val homepage = "https://wikisource.org"

    private const val LIMIT = 30
    private const val UTF_8 = "UTF-8"
    private const val CHAPTER_WORDS = 1000
    private const val CONTENTS_WORDS = 400
    private const val MAX_PAGES = 400
    private val json = Json { ignoreUnknownKeys = true }

    override suspend fun search(env: LibraryEnv, query: String, language: String): List<SourceHit> {
        val terms = URLEncoder.encode(query, UTF_8)
        val url = "${api(language)}?action=query&list=search&srnamespace=0&srlimit=$LIMIT&format=json&srsearch=$terms"
        return parseSearch(answer = LibraryHttp.text(http = env.http, url = url), language = language)
    }

    override suspend fun fetchEpub(env: LibraryEnv, ref: SourceRef, onProgress: (Float?) -> Unit): File {
        val main = page(env = env, language = ref.language, title = ref.sourceId)
        val pages = mutableListOf<Pair<String, String>>()
        if (WikisourceHtml.words(main) >= CHAPTER_WORDS) pages += ref.title to main
        val subpages = WikisourceHtml.subpages(html = main, page = ref.sourceId)
        subpages.forEachIndexed { index, title ->
            if (pages.size < MAX_PAGES) {
                onProgress((index + 1f) / (subpages.size + 1))
                pages += chapters(env = env, ref = ref, title = title)
            }
        }
        if (pages.isEmpty()) pages += ref.title to main
        val chapters = pages.map { (title, html) -> EpubChapter(title = title, body = WikisourceHtml.clean(html)) }
        onProgress(null)
        return write(env = env, draft = EpubDraft(title = ref.title, author = ref.author, language = ref.language, chapters = chapters))
    }

    override fun pageOf(ref: SourceRef): String {
        val page = URLEncoder.encode(ref.sourceId.replace(oldChar = ' ', newChar = '_'), UTF_8)
        return "https://${ref.language}.wikisource.org/wiki/$page"
    }

    /** The top-level pages in a search API [answer]; chapters (`Book/Chapter`) are left out. */
    internal fun parseSearch(answer: String, language: String): List<SourceHit> {
        val results =
            json
                .parseToJsonElement(answer)
                .jsonObject["query"]
                ?.jsonObject
                ?.get("search")
                ?.jsonArray
                .orEmpty()
        val titles = results.mapNotNull { result -> result.jsonObject["title"]?.run { jsonPrimitive.contentOrNull } }
        return titles.filter { '/' !in it }.map { title ->
            SourceHit(ref = SourceRef(source = id, sourceId = title, title = title, author = "", language = language))
        }
    }

    // A subpage, or the chapters under it when it is only a contents page (a "Buch" of chapters).
    private suspend fun chapters(env: LibraryEnv, ref: SourceRef, title: String): List<Pair<String, String>> {
        val html = page(env = env, language = ref.language, title = title)
        val deeper = WikisourceHtml.subpages(html = html, page = title)
        val isContents = WikisourceHtml.words(html) < CONTENTS_WORDS && deeper.isNotEmpty()
        return if (isContents) {
            deeper.map { WikisourceHtml.chapterTitle(it) to page(env = env, language = ref.language, title = it) }
        } else {
            listOf(WikisourceHtml.chapterTitle(title) to html)
        }
    }

    private suspend fun page(env: LibraryEnv, language: String, title: String): String {
        val page = URLEncoder.encode(title, UTF_8)
        val url = "${api(language)}?action=parse&prop=text&format=json&formatversion=2&redirects=1&disableeditsection=1&page=$page"
        val answer = json.parseToJsonElement(LibraryHttp.text(http = env.http, url = url)).jsonObject
        val parse = answer["parse"]?.jsonObject
        val text = parse?.get("text")?.run { jsonPrimitive.contentOrNull }
        return text ?: throw IOException("Wikisource has no page “$title”")
    }

    private suspend fun write(env: LibraryEnv, draft: EpubDraft, io: CoroutineDispatcher = Dispatchers.IO): File =
        withContext(io) {
            File(env.cacheDir, "library/wikisource-${UUID.randomUUID()}.epub").also {
                EpubWriter.write(draft = draft, into = it)
            }
        }

    private fun api(language: String): String = "https://$language.wikisource.org/w/api.php"
}
