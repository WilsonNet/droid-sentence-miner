package io.github.wilsonnet.droidsentenceminer.video.jimaku

import kotlinx.serialization.json.Json
import kotlin.math.ceil

/** Parses Jimaku's JSON answers and turns its error responses into [JimakuException]s. */
internal object JimakuJson {
    private val json =
        Json {
            ignoreUnknownKeys = true
            coerceInputValues = true
            explicitNulls = false
        }
    private const val HTTP_UNAUTHORIZED = 401
    private const val HTTP_FORBIDDEN = 403
    private const val HTTP_NOT_FOUND = 404
    private const val HTTP_TOO_MANY = 429
    private const val MAX_DETAIL_CHARS = 200

    /** The entries of a search answer. */
    fun entries(body: String): List<JimakuEntry> = decode { json.decodeFromString<List<JimakuEntry>>(body) }

    /** The files of an entry. */
    fun files(body: String): List<JimakuFile> = decode { json.decodeFromString<List<JimakuFile>>(body) }

    /**
     * The failure for an HTTP [code] with error [body] (`{"error":"…","code":7}`); [resetAfter] is
     * the `x-ratelimit-reset-after` header (seconds, maybe fractional).
     */
    fun error(code: Int, body: String, resetAfter: String?): JimakuException {
        val parsed = runCatching { json.decodeFromString<JimakuApiError>(body) }.getOrNull()
        val message = parsed?.run { error.takeIf { it.isNotBlank() } }
        val detail = message ?: body.take(MAX_DETAIL_CHARS).ifBlank { "HTTP $code" }
        val problem =
            when (code) {
                HTTP_UNAUTHORIZED, HTTP_FORBIDDEN -> JimakuProblem.BAD_KEY
                HTTP_NOT_FOUND -> JimakuProblem.NOT_FOUND
                HTTP_TOO_MANY -> JimakuProblem.RATE_LIMITED
                else -> JimakuProblem.SERVER
            }
        val wait = resetAfter?.trim()?.toDoubleOrNull()?.let { ceil(it).toInt() } ?: 0
        return JimakuException(problem = problem, message = "HTTP $code: $detail", retryAfterSeconds = wait, code = code)
    }

    private fun <T> decode(block: () -> T): T {
        val result =
            try {
                block()
            } catch (e: IllegalArgumentException) {
                // kotlinx.serialization's SerializationException is an IllegalArgumentException.
                throw JimakuException(problem = JimakuProblem.SERVER, message = "Unreadable answer: ${e.message.orEmpty()}", cause = e)
            }
        return result
    }
}
