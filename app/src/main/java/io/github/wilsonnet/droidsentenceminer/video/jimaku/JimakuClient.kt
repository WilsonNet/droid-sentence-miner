package io.github.wilsonnet.droidsentenceminer.video.jimaku

import io.github.wilsonnet.droidsentenceminer.BuildConfig
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Jimaku's API (https://jimaku.cc/api/docs) with the user's own key: search entries, list an
 * entry's files, download one into subtitle files ([JimakuFiles]). Every failure is a
 * [JimakuException] with a [JimakuProblem].
 *
 * The key is sent raw in `Authorization` (no `Bearer`), and only to Jimaku's own host.
 */
class JimakuClient(
    private val io: CoroutineDispatcher = Dispatchers.IO,
    private val http: OkHttpClient = sharedHttp,
    private val baseUrl: String = BASE_URL,
    private val userAgent: String = USER_AGENT,
) {
    private val apiHost = baseUrl.toHttpUrl().host

    /** Entries matching [query] (a fuzzy search); [isAnime] false finds live-action shows and dramas. */
    suspend fun search(apiKey: String, query: String, isAnime: Boolean): List<JimakuEntry> {
        val url =
            "$baseUrl/api/entries/search"
                .toHttpUrl()
                .newBuilder()
                .addQueryParameter(name = "query", value = query.trim())
                .addQueryParameter(name = "anime", value = isAnime.toString())
                .build()
        val body = fetch(apiKey = apiKey, url = url)
        return JimakuJson.entries(body.decodeToString())
    }

    /** The files of entry [entryId]; [episode] lets Jimaku guess from the file names (archives are often dropped). */
    suspend fun files(apiKey: String, entryId: Long, episode: Int? = null): List<JimakuFile> {
        val builder = "$baseUrl/api/entries/$entryId/files".toHttpUrl().newBuilder()
        if (episode != null) builder.addQueryParameter(name = "episode", value = episode.toString())
        val body = fetch(apiKey = apiKey, url = builder.build())
        return JimakuJson.files(body.decodeToString())
    }

    /** Downloads [file] and returns its subtitle files, narrowed to [episode] inside archives. */
    suspend fun download(apiKey: String, file: JimakuFile, episode: Int?): List<JimakuSubtitle> {
        val url =
            file.url.toHttpUrlOrNull()
                ?: throw JimakuException(problem = JimakuProblem.SERVER, message = "Bad file URL ${file.url}")
        val bytes = fetch(apiKey = apiKey, url = url)
        return withContext(io) { JimakuFiles.extract(name = file.name, bytes = bytes, episode = episode) }
    }

    private suspend fun fetch(apiKey: String, url: HttpUrl): ByteArray {
        val key = apiKey.trim()
        if (key.isEmpty()) throw JimakuException(problem = JimakuProblem.NO_KEY, message = "No API key")
        val builder = Request.Builder().url(url).header(name = "User-Agent", value = userAgent)
        if (url.host == apiHost) builder.header(name = "Authorization", value = key)
        val request = builder.build()
        val bytes =
            withContext(io) {
                try {
                    http.newCall(request).execute().use { response -> read(response) }
                } catch (e: IOException) {
                    throw JimakuException(problem = JimakuProblem.OFFLINE, message = e.toString(), cause = e)
                }
            }
        return bytes
    }

    private fun read(response: Response): ByteArray {
        val body = response.body
        if (!response.isSuccessful) {
            val text = runCatching { body?.string().orEmpty() }.getOrDefault("")
            throw JimakuJson.error(code = response.code, body = text, resetAfter = response.header(RESET_AFTER))
        }
        if (body == null) throw JimakuException(problem = JimakuProblem.SERVER, message = "Empty response")
        return readCapped(body)
    }

    // Reads at most MAX_DOWNLOAD_BYTES: a bigger body fails instead of filling memory.
    private fun readCapped(body: ResponseBody): ByteArray {
        val bytes =
            body.source().use { source ->
                source.request(MAX_DOWNLOAD_BYTES + 1)
                if (source.buffer.size > MAX_DOWNLOAD_BYTES) {
                    throw JimakuException(problem = JimakuProblem.TOO_LARGE, message = "Over ${MAX_DOWNLOAD_BYTES / MIB} MB")
                }
                source.readByteArray()
            }
        return bytes
    }

    /** Defaults shared by every client. */
    companion object {
        /** Jimaku's site and API. */
        const val BASE_URL = "https://jimaku.cc"

        /** Where users find their API key. */
        const val ACCOUNT_URL = "https://jimaku.cc/account"

        /** Largest download accepted (subtitle archives of whole seasons are a few MB). */
        const val MAX_DOWNLOAD_BYTES = 50L * 1024 * 1024

        private const val RESET_AFTER = "x-ratelimit-reset-after"
        private const val MIB = 1024 * 1024
        private const val CONNECT_TIMEOUT_S = 15L
        private const val READ_TIMEOUT_S = 30L
        private val USER_AGENT = "DroidSentenceMiner/${BuildConfig.VERSION_NAME} (Android)"

        internal val sharedHttp: OkHttpClient by lazy {
            OkHttpClient
                .Builder()
                .connectTimeout(CONNECT_TIMEOUT_S, TimeUnit.SECONDS)
                .readTimeout(READ_TIMEOUT_S, TimeUnit.SECONDS)
                .build()
        }
    }
}
