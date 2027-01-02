package io.github.wilsonnet.droidsentenceminer.remote.player

import io.github.wilsonnet.droidsentenceminer.remote.HttpPages
import io.github.wilsonnet.droidsentenceminer.remote.HttpReply
import io.github.wilsonnet.droidsentenceminer.remote.HttpRequest
import io.github.wilsonnet.droidsentenceminer.remote.WebSocketServer
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.io.EOFException
import java.io.File
import java.io.InputStream
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * Serves the player page to the computer's browser and talks to it. Everything lives under the
 * secret [token], so other devices on the network find nothing. The newest page is the one used.
 */
class PlayerLink(
    private val token: String,
    private val scope: CoroutineScope,
    private val files: Files,
    private val listener: Listener,
    io: CoroutineDispatcher = Dispatchers.IO,
) {
    /** What happens on the connection; called on I/O threads. */
    interface Listener {
        /** A page connected: what to tell it first. */
        fun onConnected()

        /** The page is gone. */
        fun onDisconnected()

        /** The page told something. */
        fun onReport(report: PlayerReport)

        /** The page hands over a subtitle file. */
        fun onSubtitle(file: PlayerSubtitleFile)
    }

    /**
     * Where the page comes from and where answers go.
     *
     * @property page reads the player page.
     * @property folder keeps answers (clips, pictures, an episode's audio) until they are read.
     */
    @Suppress("UseDataClass") // Holds a function.
    class Files(val page: () -> ByteArray, val folder: File)

    private val pending = ConcurrentHashMap<String, CompletableDeferred<File?>>()

    // One at a time: a seek sent after a pause arrives after it.
    private val sender = io.limitedParallelism(1)

    @Volatile private var client: WebSocketServer.Client? = null

    private val server =
        WebSocketServer(
            port = PORT,
            path = "/$token/ws",
            scope = scope,
            listener = Events(),
            pages = HttpPages(::answer),
            idleTimeoutMs = IDLE_TIMEOUT_MS,
        )

    /** Starts serving; false when the port is taken by another app. */
    fun start(): Boolean = server.start()

    /** Stops serving and drops the page. */
    fun stop() {
        server.stop()
        files.folder.deleteRecursively()
    }

    /** Sends a command; nothing happens without a page. */
    fun send(command: PlayerCommand) {
        val to = client
        if (to != null) scope.launch(sender) { to.send(PlayerCommand.write(command)) }
    }

    /**
     * Asks the page for a file and waits for it; null when it has none or doesn't answer. The caller
     * deletes the file.
     */
    suspend fun request(timeoutMs: Long, command: (id: String) -> PlayerCommand): File? {
        val id = UUID.randomUUID().toString()
        val answer = CompletableDeferred<File?>()
        pending[id] = answer
        return try {
            send(command(id))
            withTimeoutOrNull(timeoutMs) { answer.await() }
        } finally {
            pending.remove(id)
        }
    }

    private fun answer(request: HttpRequest): HttpReply {
        val name = request.path.removePrefix("/$token").trim('/')
        return when {
            request.path != "/$token" && !request.path.startsWith("/$token/") -> {
                HttpReply.NOT_FOUND
            }

            request.method == "GET" && name.isEmpty() -> {
                HttpReply(status = "200 OK", type = HTML, body = files.page())
            }

            request.method == "POST" && name == "answer" -> {
                receiveAnswer(request)
            }

            request.method == "POST" && name == "subtitle" -> {
                receiveSubtitle(request)
            }

            else -> {
                HttpReply.NOT_FOUND
            }
        }
    }

    private fun receiveAnswer(request: HttpRequest): HttpReply {
        val waiting = pending[request.query["id"]]
        if (waiting == null || request.length > MAX_ANSWER) return HttpReply.NOT_FOUND
        files.folder.mkdirs()
        val file = File(files.folder, UUID.randomUUID().toString())
        file.outputStream().use { out ->
            copy(from = request.body, length = request.length) { bytes, size -> out.write(bytes, 0, size) }
        }
        // Nobody waits any more: the file would stay.
        if (!waiting.complete(file)) file.delete()
        return HttpReply.DONE
    }

    private fun receiveSubtitle(request: HttpRequest): HttpReply {
        if (request.length > MAX_SUBTITLE) return HttpReply("413 Content Too Large")
        val bytes = ByteArray(request.length.toInt())
        var at = 0
        copy(from = request.body, length = request.length) { part, size ->
            part.copyInto(destination = bytes, destinationOffset = at, startIndex = 0, endIndex = size)
            at += size
        }
        listener.onSubtitle(
            PlayerSubtitleFile(
                video = request.query["video"].orEmpty(),
                name = request.query["name"].orEmpty(),
                bytes = bytes,
                isPicked = request.query["picked"] == "true",
            ),
        )
        return HttpReply.DONE
    }

    private fun copy(from: InputStream, length: Long, onBytes: (ByteArray, Int) -> Unit) {
        val buffer = ByteArray(BUFFER)
        var left = length
        while (left > 0) {
            val size = from.read(buffer, 0, minOf(a = left, b = BUFFER.toLong()).toInt())
            if (size < 0) throw EOFException("the page stopped sending")
            onBytes(buffer, size)
            left -= size
        }
    }

    private inner class Events : WebSocketServer.Listener {
        override fun onOpen(client: WebSocketServer.Client) {
            val previous = this@PlayerLink.client
            this@PlayerLink.client = client
            previous?.send(PlayerCommand.write(PlayerCommand.Replaced))
            listener.onConnected()
        }

        override fun onText(client: WebSocketServer.Client, text: String) {
            val report = if (client === this@PlayerLink.client) PlayerReport.parse(text) else null
            if (report is PlayerReport.Failed) pending[report.id]?.complete(null)
            if (report != null) listener.onReport(report)
        }

        override fun onClose(client: WebSocketServer.Client) {
            if (client === this@PlayerLink.client) {
                this@PlayerLink.client = null
                listener.onDisconnected()
            }
        }
    }

    /** Where the page is. */
    companion object {
        /** Next to the port asbplayer connects to. */
        const val PORT = 8767

        // A hidden tab's timers run once a minute, its keep-alive included.
        private const val IDLE_TIMEOUT_MS = 150_000

        // A film's 5.1 audio is about 300 MB.
        private const val MAX_ANSWER = 2L * 1024 * 1024 * 1024
        private const val MAX_SUBTITLE = 16L * 1024 * 1024
        private const val HTML = "text/html; charset=utf-8"
        private const val BUFFER = 64 * 1024
    }
}

/**
 * A subtitle file from the computer.
 *
 * @property video the file name of the video it belongs to.
 * @property name its own file name.
 * @property bytes what is in it.
 * @property isPicked dropped by hand, so it replaces the lines already there; else it was found next
 *   to the video.
 */
@Suppress("UseDataClass") // Holds a byte array: value equality would compare references.
class PlayerSubtitleFile(val video: String, val name: String, val bytes: ByteArray, val isPicked: Boolean)
