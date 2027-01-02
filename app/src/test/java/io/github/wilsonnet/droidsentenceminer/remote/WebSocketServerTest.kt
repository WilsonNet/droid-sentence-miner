package io.github.wilsonnet.droidsentenceminer.remote

import io.kotest.matchers.shouldBe
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import org.junit.After
import org.junit.Before
import org.junit.Test
import java.net.HttpURLConnection
import java.net.ServerSocket
import java.net.URI

@Suppress("InjectDispatcher") // Real sockets need real threads.
class WebSocketServerTest {
    private val scope = CoroutineScope(Dispatchers.IO)
    private val port = ServerSocket(0).use { it.localPort }
    private val silent =
        object : WebSocketServer.Listener {
            override fun onOpen(client: WebSocketServer.Client) = Unit

            override fun onText(client: WebSocketServer.Client, text: String) = Unit

            override fun onClose(client: WebSocketServer.Client) = Unit
        }
    private val server =
        WebSocketServer(port = port, path = "/secret/ws", scope = scope, listener = silent, pages = HttpPages(::echo))

    @Before
    fun start() {
        server.start() shouldBe true
    }

    @After
    fun stop() {
        server.stop()
        scope.cancel()
    }

    @Test
    fun `plain requests reach the pages with query and body`() {
        val connection = open("/secret/subtitle?name=%E7%8C%AB%20a.srt")
        connection.doOutput = true
        connection.outputStream.use { it.write("lines".toByteArray()) }
        connection.responseCode shouldBe HttpURLConnection.HTTP_OK
        connection.inputStream.bufferedReader().readText() shouldBe "POST /secret/subtitle 猫 a.srt lines"
    }

    @Test
    fun `other paths are not found`() {
        open("/other").responseCode shouldBe HttpURLConnection.HTTP_NOT_FOUND
    }

    private fun open(path: String): HttpURLConnection =
        URI("http://127.0.0.1:$port$path").toURL().openConnection() as HttpURLConnection

    private fun echo(request: HttpRequest): HttpReply {
        if (!request.path.startsWith("/secret/")) return HttpReply.NOT_FOUND
        val body = CharArray(request.length.toInt()) { request.body.read().toChar() }.concatToString()
        val text = "${request.method} ${request.path} ${request.query["name"].orEmpty()} $body"
        return HttpReply(status = "200 OK", body = text.toByteArray())
    }
}
