package io.github.wilsonnet.droidsentenceminer.remote

import java.io.DataInputStream
import java.io.IOException
import java.io.OutputStream
import java.security.MessageDigest
import java.util.Base64

/** The parts of RFC 6455 a small WebSocket server needs: the handshake key and unextended frames. */
object WebSocketFrames {
    /** A text message. */
    const val TEXT = 0x1

    /** The peer closes the connection. */
    const val CLOSE = 0x8

    /** Protocol-level ping. */
    const val PING = 0x9

    /** Protocol-level pong. */
    const val PONG = 0xA

    private const val CONTINUATION = 0x0
    private const val GUID = "258EAFA5-E914-47DA-95CA-C5AB0DC85B11"
    private const val FIN = 0x80
    private const val MASKED = 0x80
    private const val OPCODE_BITS = 0x0F
    private const val LENGTH_BITS = 0x7F
    private const val LENGTH_16 = 126
    private const val LENGTH_64 = 127
    private const val MAX_16 = 0xFFFF
    private const val MASK_BYTES = 4

    // A mined line's audio and picture arrive as one base64 JSON message: a few MB at most.
    private const val MAX_MESSAGE = 48 * 1024 * 1024

    /**
     * One message.
     *
     * @property opcode [TEXT], [CLOSE], [PING], [PONG] or binary.
     * @property payload its unmasked bytes.
     */
    @Suppress("UseDataClass") // ByteArray equality would be by reference anyway.
    class Message(val opcode: Int, val payload: ByteArray) {
        /** The payload as UTF-8. */
        val text: String get() = payload.decodeToString()
    }

    /** `Sec-WebSocket-Accept` for a client's `Sec-WebSocket-Key`. */
    fun acceptKey(key: String): String {
        val digest = MessageDigest.getInstance("SHA-1").digest((key + GUID).toByteArray())
        return Base64.getEncoder().encodeToString(digest)
    }

    /** Reads one whole message (fragments joined; control frames are returned as they come). */
    fun read(input: DataInputStream, onControl: (Message) -> Unit): Message {
        var opcode = CONTINUATION
        var payload = ByteArray(0)
        var isDone = false
        while (!isDone) {
            val head = input.readUnsignedByte()
            val part = readPayload(input, MAX_MESSAGE - payload.size)
            val code = head and OPCODE_BITS
            if (code >= CLOSE) {
                onControl(Message(code, part))
                if (code == CLOSE) throw IOException("closed by peer")
            } else {
                if (code != CONTINUATION) opcode = code
                payload = if (payload.isEmpty()) part else payload + part
                isDone = head and FIN != 0
            }
        }
        return Message(opcode, payload)
    }

    private fun readPayload(input: DataInputStream, limit: Int): ByteArray {
        val second = input.readUnsignedByte()
        val length =
            when (val short = second and LENGTH_BITS) {
                LENGTH_16 -> input.readUnsignedShort().toLong()
                LENGTH_64 -> input.readLong()
                else -> short.toLong()
            }
        if (length < 0 || length > limit) throw IOException("message of $length bytes")
        val mask = if (second and MASKED != 0) ByteArray(MASK_BYTES).also(input::readFully) else null
        val bytes = ByteArray(length.toInt()).also(input::readFully)
        if (mask != null) {
            for (i in bytes.indices) bytes[i] = (bytes[i].toInt() xor mask[i % MASK_BYTES].toInt()).toByte()
        }
        return bytes
    }

    /** Writes one unfragmented, unmasked (server) frame. */
    fun write(out: OutputStream, opcode: Int, payload: ByteArray) {
        val size = payload.size
        val header =
            when {
                size < LENGTH_16 -> byteArrayOf((FIN or opcode).toByte(), size.toByte())
                size <= MAX_16 -> byteArrayOf((FIN or opcode).toByte(), LENGTH_16.toByte()) + bigEndian(size.toLong(), Short.SIZE_BYTES)
                else -> byteArrayOf((FIN or opcode).toByte(), LENGTH_64.toByte()) + bigEndian(size.toLong(), Long.SIZE_BYTES)
            }
        out.write(header + payload)
        out.flush()
    }

    private fun bigEndian(value: Long, bytes: Int): ByteArray {
        val shifts = (bytes - 1 downTo 0).map { it * Byte.SIZE_BITS }
        return ByteArray(bytes) { i -> (value shr shifts[i]).toByte() }
    }
}
