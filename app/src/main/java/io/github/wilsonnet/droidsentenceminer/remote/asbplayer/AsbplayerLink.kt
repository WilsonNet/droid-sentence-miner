package io.github.wilsonnet.droidsentenceminer.remote.asbplayer

import io.github.wilsonnet.droidsentenceminer.remote.WebSocketServer
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * The connection to asbplayer, which is the WebSocket *client*: it connects to this device and
 * answers the requests sent to it. With several browsers connected, the newest one is used.
 */
class AsbplayerLink(token: String, scope: CoroutineScope, private val io: CoroutineDispatcher = Dispatchers.IO) {
    private val pending = ConcurrentHashMap<String, CompletableDeferred<AsbProtocol.Response?>>()
    private val clients = MutableStateFlow<List<WebSocketServer.Client>>(emptyList())
    private val mutableClient = MutableStateFlow<WebSocketServer.Client?>(null)
    private val server = WebSocketServer(port = PORT, path = "$PATH/$token", scope = scope, listener = Events())

    /** The browser requests go to; null while none is connected. */
    val client: StateFlow<WebSocketServer.Client?> = mutableClient.asStateFlow()

    /** Listens for asbplayer; false when the port is taken by another app. */
    fun start(): Boolean = server.start()

    /** Drops the connection and stops listening. */
    fun stop() {
        server.stop()
    }

    /** Sends a request and waits for its result; null on an error, a timeout or no connection. */
    suspend fun call(
        method: String,
        params: Map<String, JsonElement> = emptyMap(),
        timeoutMs: Long = TIMEOUT_MS,
    ): JsonObject? {
        val client = clients.value.lastOrNull() ?: return null
        val id = UUID.randomUUID().toString()
        val answer = CompletableDeferred<AsbProtocol.Response?>()
        pending[id] = answer
        val response =
            try {
                val request = AsbProtocol.request(id = id, method = method, params = params)
                val isSent = withContext(io) { client.send(request) }
                if (isSent) withTimeoutOrNull(timeoutMs) { answer.await() } else null
            } finally {
                pending.remove(id)
            }
        return response?.result
    }

    internal fun update(change: (List<WebSocketServer.Client>) -> List<WebSocketServer.Client>) {
        synchronized(clients) {
            clients.value = change(clients.value)
            mutableClient.value = clients.value.lastOrNull()
        }
    }

    private inner class Events : WebSocketServer.Listener {
        override fun onOpen(client: WebSocketServer.Client) {
            update { it + client }
        }

        override fun onText(client: WebSocketServer.Client, text: String) {
            // asbplayer's own keep-alive is a text message; without the answer it reconnects.
            if (text == "PING") {
                client.send("PONG")
            } else {
                val response = AsbProtocol.response(text)
                if (response != null) pending[response.id]?.complete(response)
            }
        }

        override fun onClose(client: WebSocketServer.Client) {
            update { it - client }
        }
    }

    /** Where asbplayer connects. */
    companion object {
        /** The port of asbplayer's own servers. */
        const val PORT = 8766

        /** The path of asbplayer's own servers; the token follows it. */
        const val PATH = "/ws"
        private const val TIMEOUT_MS = 4_000L
    }
}
