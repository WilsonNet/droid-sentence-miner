package io.github.wilsonnet.droidsentenceminer.localaudio

import android.util.Log
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.io.IOException
import java.io.OutputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import java.net.URLEncoder

/**
 * The Anki add-on's HTTP API on `127.0.0.1:5050`, answered from the same folder, so Yomitan in a
 * browser on this device uses the collection without the add-on (or a second copy):
 * `/?term=&reading=` lists recordings as Yomitan's `audioSourceList` JSON (custom URL (JSON) source),
 * `/<source>/<file>` sends one. Loopback only, read-only; lives while the app's process does.
 */
class LocalAudioServer(
    private val library: LocalAudioLibrary,
    private val scope: CoroutineScope,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) {
    @Volatile private var socket: ServerSocket? = null
    private var job: Job? = null

    /** The server is listening. */
    val isRunning: Boolean get() = socket != null

    /** Starts listening (no-op when running). False when the port is taken. */
    @Synchronized
    @Suppress("MissingUseCall") // The socket lives until stop() closes it.
    fun start(): Boolean {
        if (socket == null) {
            val server =
                runCatching { ServerSocket(PORT, BACKLOG, InetAddress.getLoopbackAddress()) }
                    .onFailure { Log.w(TAG, "port $PORT: $it") }
                    .getOrNull()
            if (server != null) listen(server)
        }
        return socket != null
    }

    private fun listen(server: ServerSocket) {
        socket = server
        job =
            scope.launch(io) {
                while (isActive) {
                    val client = runCatching { server.accept() }.getOrNull() ?: break
                    launch { client.use { serve(it) } }
                }
            }
    }

    /** Stops listening. */
    @Synchronized
    fun stop() {
        runCatching { socket?.close() }
        socket = null
        job?.cancel()
        job = null
    }

    private fun serve(client: Socket) {
        val requestLine = runCatching { client.getInputStream().bufferedReader().readLine() }.getOrNull().orEmpty()
        val target = requestLine.split(' ').getOrNull(1).orEmpty()
        val path = decode(target.substringBefore('?'))
        val query = parseQuery(target.substringAfter('?', ""))
        val out = client.getOutputStream()
        try {
            route(out = out, path = path, query = query)
        } catch (e: IOException) {
            Log.w(TAG, "request $path: $e")
        }
    }

    private fun route(out: OutputStream, path: String, query: Map<String, String>) {
        val parts = path.removePrefix("/").split('/', limit = 2)
        val source = parts.getOrNull(0).orEmpty()
        val isFile = parts.size == 2 && library.sources().any { it.id == source }
        when {
            isFile -> sendFile(out = out, source = source, file = parts[1])
            query.containsKey("term") || query.containsKey("expression") -> sendList(out, query)
            path == "/" || path.isEmpty() -> send(out = out, status = OK, type = "text/plain; charset=UTF-8", body = VERSION.toByteArray())
            else -> send(out = out, status = BAD_REQUEST, type = TEXT, body = ByteArray(0))
        }
    }

    private fun sendFile(out: OutputStream, source: String, file: String) {
        val type = LocalAudioSources.mimeType(file)
        val bytes = type?.let { library.open(source = source, file = file)?.use { stream -> stream.readBytes() } }
        if (type == null || bytes == null) {
            send(out = out, status = BAD_REQUEST, type = TEXT, body = ByteArray(0))
        } else {
            send(out = out, status = OK, type = type, body = bytes)
        }
    }

    private fun sendList(out: OutputStream, query: Map<String, String>) {
        val term = query["term"] ?: query["expression"].orEmpty()
        val wanted = query["sources"]?.run { split(',').map(String::trim).toSet() }
        val hits = runBlocking { library.lookup(term = term, reading = query["reading"]) }
        val entries =
            hits.filter { wanted == null || it.source.id in wanted }.map { hit ->
                val url = "http://127.0.0.1:$PORT/${hit.source.id}/" + hit.file.split('/').joinToString("/", transform = ::encode)
                JsonObject(mapOf("name" to JsonPrimitive(hit.name), "url" to JsonPrimitive(url)))
            }
        val json = JsonObject(mapOf("type" to JsonPrimitive("audioSourceList"), "audioSources" to JsonArray(entries)))
        send(out = out, status = OK, type = "application/json", body = json.toString().toByteArray())
    }

    private fun send(out: OutputStream, status: String, type: String, body: ByteArray) {
        val lines =
            listOf("HTTP/1.1 $status", "Content-Type: $type", "Content-Length: ${body.size}", "Connection: close", "", "")
        val head = lines.joinToString(CRLF)
        out.write(head.toByteArray())
        out.write(body)
        out.flush()
    }

    private fun parseQuery(query: String): Map<String, String> =
        query.split('&').filter { it.isNotEmpty() }.associate { pair ->
            decode(pair.substringBefore('=')) to decode(pair.substringAfter('=', ""))
        }

    private fun decode(text: String): String = runCatching { URLDecoder.decode(text, UTF_8) }.getOrDefault(text)

    private fun encode(text: String): String = URLEncoder.encode(text, UTF_8).replace(oldValue = "+", newValue = "%20")

    /** Constants of the add-on's server. */
    companion object {
        /** The add-on's port, so Yomitan's URL is the same as on the desktop. */
        const val PORT = 5050

        /** What Yomitan's custom audio URL (JSON) should be. */
        const val YOMITAN_URL = "http://127.0.0.1:5050/?term={term}&reading={reading}"

        private const val TAG = "DSM-LocalAudio"
        private const val BACKLOG = 16
        private const val UTF_8 = "UTF-8"
        private const val CRLF = "\r\n"
        private const val OK = "200 OK"
        private const val BAD_REQUEST = "400 Bad Request"
        private const val TEXT = "text/plain"
        private const val VERSION = "Local Audio Server (Droid Sentence Miner)"
    }
}
