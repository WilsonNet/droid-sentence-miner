package io.github.wilsonnet.droidsentenceminer.remote

import java.io.InputStream

/**
 * A plain HTTP request, on the same port as the WebSocket.
 *
 * @property method `GET`, `POST`…
 * @property path without the query.
 * @property query its parameters, decoded.
 * @property length bytes in [body].
 * @property body what was sent, not read yet.
 */
@Suppress("UseDataClass") // Holds a stream that can be read once: equality and copies mean nothing.
class HttpRequest(
    val method: String,
    val path: String,
    val query: Map<String, String>,
    val length: Long,
    val body: InputStream,
)

/**
 * What to answer.
 *
 * @property status the status line's code and reason.
 * @property type the body's content type.
 * @property body empty for none.
 */
@Suppress("UseDataClass") // Holds a byte array: value equality would compare references.
class HttpReply(val status: String, val type: String = "text/plain", val body: ByteArray = ByteArray(0)) {
    /** The usual ones. */
    companion object {
        /** Done, nothing to say. */
        val DONE = HttpReply("204 No Content")

        /** Nothing at that path. */
        val NOT_FOUND = HttpReply("404 Not Found")
    }
}

/** Answers the requests that aren't WebSocket handshakes; called on I/O threads. */
fun interface HttpPages {
    /** The answer to [request]. */
    fun answer(request: HttpRequest): HttpReply
}
