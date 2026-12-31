package io.github.wilsonnet.droidsentenceminer.remote

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.IOException

class WebSocketFramesTest {
    private fun bytes(vararg values: Int): ByteArray = ByteArray(values.size) { values[it].toByte() }

    private fun read(data: ByteArray, onControl: (WebSocketFrames.Message) -> Unit = {}): WebSocketFrames.Message =
        DataInputStream(data.inputStream()).use { WebSocketFrames.read(it, onControl) }

    @Test
    fun `the handshake key is RFC 6455's example`() {
        assertEquals("s3pPLMBiTxaQ9kYGzzhZRbK+xOo=", WebSocketFrames.acceptKey("dGhlIHNhbXBsZSBub25jZQ=="))
    }

    @Test
    fun `a masked frame is unmasked`() {
        val hello = bytes(0x81, 0x85, 0x37, 0xfa, 0x21, 0x3d, 0x7f, 0x9f, 0x4d, 0x51, 0x58)
        assertEquals("Hello", read(hello).text)
    }

    @Test
    fun `fragments are joined around a ping`() {
        val controls = mutableListOf<Int>()
        val data = bytes(0x01, 0x03, 'H'.code, 'e'.code, 'l'.code, 0x89, 0x00, 0x80, 0x02, 'l'.code, 'o'.code)
        assertEquals("Hello", read(data) { controls += it.opcode }.text)
        assertEquals(listOf(WebSocketFrames.PING), controls)
    }

    @Test
    fun `every length form survives a round trip`() {
        for (size in listOf(0, 125, 126, 65_535, 65_536, 200_000)) {
            val payload = ByteArray(size) { it.toByte() }
            val out = ByteArrayOutputStream()
            WebSocketFrames.write(out = out, opcode = WebSocketFrames.TEXT, payload = payload)
            assertArrayEquals(payload, read(out.toByteArray()).payload)
        }
    }

    @Test
    fun `an absurd length is refused before anything is allocated`() {
        val data = bytes(0x81, 0x7f, 0x7f, 0xff, 0xff, 0xff, 0xff, 0xff, 0xff, 0xff)
        assertThrows(IOException::class.java) { read(data) }
    }

    @Test
    fun `Wi-Fi wins over mobile data`() {
        assertEquals("wlan0", listOf("rmnet0", "eth0", "wlan0").minByOrNull(RemoteAddress::rank))
    }
}
