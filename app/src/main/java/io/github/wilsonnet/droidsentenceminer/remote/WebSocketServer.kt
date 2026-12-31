package io.github.wilsonnet.droidsentenceminer.remote

import android.util.Log
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.BufferedInputStream
import java.io.DataInputStream
import java.io.IOException
import java.net.ServerSocket
import java.net.Socket

/**
 * A WebSocket server on the local network for a program on the user's computer to connect to.
 * Only clients that ask for exactly [path] are accepted: it holds a random token, so other
 * devices on the network can't pose as the player.
 */
class WebSocketServer(
    private val port: Int,
    private val path: String,
    private val scope: CoroutineScope,
    private val listener: Listener,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) {
    /** What happens on the server; called on I/O threads. */
    interface Listener {
        /** A client completed the handshake. */
        fun onOpen(client: Client)

        /** A text message arrived. */
        fun onText(client: Client, text: String)

        /** The client is gone. */
        fun onClose(client: Client)
    }

    /** One connected client. */
    class Client internal constructor(private val socket: Socket) {
        /** Sends a text message; false when the connection is broken. */
        fun send(text: String): Boolean = send(WebSocketFrames.TEXT, text.toByteArray())

        @Synchronized
        internal fun send(opcode: Int, payload: ByteArray): Boolean {
            val sent = runCatching { WebSocketFrames.write(socket.getOutputStream(), opcode, payload) }
            return sent.isSuccess
        }
    }

    private val sockets = mutableSetOf<Socket>()
    private var server: ServerSocket? = null
    private var job: Job? = null

    /** Starts listening. False when the port is taken. */
    @Synchronized
    @Suppress("MissingUseCall") // The socket lives until stop() closes it.
    fun start(): Boolean {
        if (server == null) {
            server = runCatching { ServerSocket(port) }.onFailure { Log.w(TAG, "port $port: $it") }.getOrNull()
            job = server?.let { listen(it) }
        }
        return server != null
    }

    private fun listen(socket: ServerSocket): Job {
        val loop =
            scope.launch(io) {
                while (isActive) {
                    val client = runCatching { socket.accept() }.getOrNull() ?: break
                    launch { client.use { serve(it) } }
                }
            }
        return loop
    }

    /** Stops listening and drops every client. */
    @Synchronized
    fun stop() {
        runCatching { server?.close() }
        server = null
        synchronized(sockets) { sockets.toList() }.forEach { runCatching { it.close() } }
        job?.cancel()
        job = null
    }

    private fun serve(socket: Socket) {
        try {
            socket.soTimeout = IDLE_TIMEOUT_MS
            socket.tcpNoDelay = true
            DataInputStream(BufferedInputStream(socket.getInputStream())).use { input ->
                if (handshake(socket, input)) talk(socket, input)
            }
        } catch (e: IOException) {
            Log.w(TAG, "client: $e")
        }
    }

    private fun talk(socket: Socket, input: DataInputStream) {
        val client = Client(socket)
        synchronized(sockets) { sockets += socket }
        listener.onOpen(client)
        try {
            while (true) {
                val message =
                    WebSocketFrames.read(input) { control ->
                        if (control.opcode == WebSocketFrames.PING) client.send(WebSocketFrames.PONG, control.payload)
                    }
                if (message.opcode == WebSocketFrames.TEXT) listener.onText(client, message.text)
            }
        } finally {
            synchronized(sockets) { sockets -= socket }
            listener.onClose(client)
        }
    }

    private fun handshake(socket: Socket, input: DataInputStream): Boolean {
        val request = readLine(input)
        val headers = mutableMapOf<String, String>()
        var line = readLine(input)
        while (line.isNotEmpty() && headers.size < MAX_HEADERS) {
            headers[line.substringBefore(':').trim().lowercase()] = line.substringAfter(':', "").trim()
            line = readLine(input)
        }
        val key = headers["sec-websocket-key"]
        val isAccepted = key != null && request.split(' ').getOrNull(1) == path
        val response =
            if (key != null && isAccepted) {
                listOf(
                    "HTTP/1.1 101 Switching Protocols",
                    "Upgrade: websocket",
                    "Connection: Upgrade",
                    "Sec-WebSocket-Accept: ${WebSocketFrames.acceptKey(key)}",
                )
            } else {
                Log.w(TAG, "refused a client: wrong address or not a WebSocket")
                listOf("HTTP/1.1 404 Not Found", "Content-Length: 0", "Connection: close")
            }
        socket.getOutputStream().write((response.joinToString(CRLF) + CRLF + CRLF).toByteArray())
        return isAccepted
    }

    private fun readLine(input: DataInputStream): String {
        val line = StringBuilder()
        var byte = input.readUnsignedByte()
        while (byte != '\n'.code) {
            if (line.length >= MAX_LINE) throw IOException("header too long")
            line.append(byte.toChar())
            byte = input.readUnsignedByte()
        }
        return line.toString().trimEnd('\r')
    }

    private companion object {
        const val TAG = "DSM-Remote"
        const val CRLF = "\r\n"
        const val MAX_LINE = 8192
        const val MAX_HEADERS = 64

        // asbplayer pings every 10 s: a client silent for longer than this is gone.
        const val IDLE_TIMEOUT_MS = 35_000
    }
}
