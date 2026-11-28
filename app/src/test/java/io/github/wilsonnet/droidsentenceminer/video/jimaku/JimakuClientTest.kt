package io.github.wilsonnet.droidsentenceminer.video.jimaku

import kotlinx.coroutines.test.runTest
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.IOException

class JimakuClientTest {
    private val requests = mutableListOf<Request>()

    @Suppress("MissingUseCall") // The fake interceptor hands its response to OkHttp, which closes it.
    private fun client(
        status: Int = 200,
        body: String = "[]",
        headers: Map<String, String> = emptyMap(),
        isOffline: Boolean = false,
    ): JimakuClient {
        val interceptor =
            Interceptor { chain ->
                requests += chain.request()
                if (isOffline) throw IOException("Unable to resolve host")
                val builder =
                    Response
                        .Builder()
                        .request(chain.request())
                        .protocol(Protocol.HTTP_1_1)
                        .code(status)
                        .message("status")
                        .body(body.toResponseBody("application/json".toMediaType()))
                headers.forEach { (name, value) -> builder.header(name = name, value = value) }
                builder.build()
            }
        val http = OkHttpClient.Builder().addInterceptor(interceptor).build()
        return JimakuClient(http = http, userAgent = "DroidSentenceMiner/test (Android)")
    }

    private suspend fun failureOf(block: suspend () -> Unit): JimakuException? {
        val failure =
            try {
                block()
                null
            } catch (e: JimakuException) {
                e
            }
        return failure
    }

    private suspend fun problemOf(block: suspend () -> Unit): JimakuProblem? = failureOf(block)?.problem

    @Test
    fun `search sends the raw key and the query`() {
        runTest {
            val body = """[{"id":7,"name":"Mirai Sentai Timeranger","last_modified":"x","flags":{"anime":false}}]"""
            val entries = client(body = body).search(apiKey = " secret-key ", query = "タイムレンジャー", isAnime = false)
            assertEquals(7L, entries.single().id)
            val request = requests.single()
            assertEquals("secret-key", request.header("Authorization"))
            assertEquals("DroidSentenceMiner/test (Android)", request.header("User-Agent"))
            assertEquals("/api/entries/search", request.url.encodedPath)
            assertEquals("タイムレンジャー", request.url.queryParameter("query"))
            assertEquals("false", request.url.queryParameter("anime"))
        }
    }

    @Test
    fun `files asks for the entry and episode`() {
        runTest {
            client().files(apiKey = "k", entryId = 1234, episode = 24)
            val url = requests.single().url
            assertEquals("/api/entries/1234/files", url.encodedPath)
            assertEquals("24", url.queryParameter("episode"))
        }
    }

    @Test
    fun `the key never goes to another host`() {
        runTest {
            val file = JimakuFile(url = "https://cdn.example.org/a.srt", name = "a.srt")
            client(body = srt("x")).download(apiKey = "k", file = file, episode = null)
            assertNull(requests.single().header("Authorization"))
        }
    }

    @Test
    fun `failures map to problems`() {
        runTest {
            assertEquals(JimakuProblem.NO_KEY, problemOf { client().search(apiKey = " ", query = "x", isAnime = true) })
            assertEquals(0, requests.size)
            val unauthorized = client(status = 401, body = """{"error":"unauthorized","code":7}""")
            assertEquals(
                JimakuProblem.BAD_KEY,
                problemOf {
                    unauthorized.search(apiKey = "bad", query = "x", isAnime = true)
                },
            )
            val limited = client(status = 429, body = "{}", headers = mapOf("x-ratelimit-reset-after" to "3"))
            val error = failureOf { limited.search(apiKey = "k", query = "x", isAnime = true) }
            assertEquals(3, error?.retryAfterSeconds)
            assertEquals(
                JimakuProblem.OFFLINE,
                problemOf {
                    client(isOffline = true).search(apiKey = "k", query = "x", isAnime = true)
                },
            )
        }
    }
}
