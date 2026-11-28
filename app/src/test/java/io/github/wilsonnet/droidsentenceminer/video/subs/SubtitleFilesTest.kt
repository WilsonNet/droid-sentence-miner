package io.github.wilsonnet.droidsentenceminer.video.subs

import org.junit.Assert.assertEquals
import org.junit.Test
import java.nio.charset.Charset

class SubtitleFilesTest {
    private val text = listOf("1", "00:00:01,000 --> 00:00:02,000", "(ﾕｳﾘ)竜也 今回の作戦は", "").joinToString("\n")

    @Test
    fun `byte order marks pick the encoding and are removed`() {
        val utf8 = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()) + text.toByteArray(Charsets.UTF_8)
        val le = byteArrayOf(0xFF.toByte(), 0xFE.toByte()) + text.toByteArray(Charsets.UTF_16LE)
        val be = byteArrayOf(0xFE.toByte(), 0xFF.toByte()) + text.toByteArray(Charsets.UTF_16BE)
        assertEquals(text, SubtitleFiles.decode(utf8))
        assertEquals(text, SubtitleFiles.decode(le))
        assertEquals(text, SubtitleFiles.decode(be))
    }

    @Test
    fun `utf-16 without a bom is recognized by its zero bytes`() {
        assertEquals(text, SubtitleFiles.decode(text.toByteArray(Charsets.UTF_16LE)))
        assertEquals(text, SubtitleFiles.decode(text.toByteArray(Charsets.UTF_16BE)))
    }

    @Test
    fun `japanese legacy encodings when the bytes are not utf-8`() {
        val japanese = listOf("1", "00:00:01,000 --> 00:00:02,000", "ドモンさん また ホナミさんからメール来てますよ。", "").joinToString("\n")
        assertEquals(japanese, SubtitleFiles.decode(japanese.toByteArray(Charset.forName("Shift_JIS"))))
        assertEquals(japanese, SubtitleFiles.decode(japanese.toByteArray(Charset.forName("EUC-JP"))))
        assertEquals(japanese, SubtitleFiles.decode(japanese.toByteArray(Charsets.UTF_8)))
    }

    @Test
    fun `undecodable bytes still give text`() {
        assertEquals("café", SubtitleFiles.decode(byteArrayOf(0x63, 0x61, 0x66, 0xE9.toByte())))
    }
}
