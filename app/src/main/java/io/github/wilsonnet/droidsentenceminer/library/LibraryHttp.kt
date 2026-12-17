package io.github.wilsonnet.droidsentenceminer.library

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.ResponseBody
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.coroutineContext

/** HTTP helpers shared by the library sources. */
object LibraryHttp {
    /** Sent with every request: some sources (Wikimedia) refuse anonymous agents. */
    const val USER_AGENT = "DroidSentenceMiner/1.0 (+https://github.com/WilsonNet/droid-sentence-miner)"

    private const val BUFFER = 64 * 1024
    private const val CONNECT_SECONDS = 20L
    private const val READ_SECONDS = 300L

    /** The library's client: long read timeout, since ws-export builds big EPUBs before answering. */
    val client: OkHttpClient by lazy {
        OkHttpClient
            .Builder()
            .connectTimeout(CONNECT_SECONDS, TimeUnit.SECONDS)
            .readTimeout(READ_SECONDS, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }

    /** GETs [url] as text; throws [IOException] on a non-2xx answer. */
    suspend fun text(http: OkHttpClient, url: String, io: CoroutineDispatcher = Dispatchers.IO): String =
        withContext(io) {
            http.newCall(request(url)).execute().use { response ->
                if (!response.isSuccessful) throw IOException("HTTP ${response.code} from ${hostOf(url)}")
                response.body?.string() ?: throw IOException("Empty answer from ${hostOf(url)}")
            }
        }

    /**
     * Downloads [url] into [into], reporting 0..1 to [onProgress] (null while the size is unknown).
     * Throws [IOException] on a non-2xx answer; a cancelled download deletes the partial file.
     */
    suspend fun download(
        http: OkHttpClient,
        url: String,
        into: File,
        onProgress: (Float?) -> Unit,
        io: CoroutineDispatcher = Dispatchers.IO,
    ) {
        withContext(io) {
            into.parentFile?.mkdirs()
            var isComplete = false
            try {
                http.newCall(request(url)).execute().use { response ->
                    if (!response.isSuccessful) throw IOException("HTTP ${response.code} from ${hostOf(url)}")
                    val body = response.body ?: throw IOException("Empty answer from ${hostOf(url)}")
                    copy(body = body, into = into, onProgress = onProgress)
                }
                isComplete = true
            } finally {
                if (!isComplete) into.delete()
            }
        }
    }

    private suspend fun copy(body: ResponseBody, into: File, onProgress: (Float?) -> Unit) {
        val total = body.contentLength()
        var done = 0L
        onProgress(if (total > 0) 0f else null)
        body.byteStream().use { input ->
            into.outputStream().use { output ->
                val buffer = ByteArray(BUFFER)
                while (true) {
                    coroutineContext.ensureActive()
                    val read = input.read(buffer)
                    if (read < 0) break
                    output.write(buffer, 0, read)
                    done += read
                    if (total > 0) onProgress((done.toFloat() / total).coerceAtMost(maximumValue = 1f))
                }
            }
        }
    }

    private fun request(url: String): Request {
        val builder = Request.Builder().url(url)
        return builder.header(name = "User-Agent", value = USER_AGENT).build()
    }

    private fun hostOf(url: String): String = url.substringAfter("://").substringBefore('/')
}
