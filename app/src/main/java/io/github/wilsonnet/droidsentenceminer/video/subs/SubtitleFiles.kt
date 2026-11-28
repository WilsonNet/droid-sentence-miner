package io.github.wilsonnet.droidsentenceminer.video.subs

import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction

/** Subtitle file bytes → text, sniffing the encoding fan and broadcast subtitles come in. */
object SubtitleFiles {
    private const val BOM = '\uFEFF'
    private const val BYTE_MASK = 0xFF
    private const val BOM_UTF8_0 = 0xEF
    private const val BOM_UTF8_1 = 0xBB
    private const val BOM_UTF8_2 = 0xBF
    private const val BOM_FE = 0xFE
    private const val BOM_FF = 0xFF
    private const val UTF8_BOM_SIZE = 3
    private const val UTF16_BOM_SIZE = 2
    private const val UTF16_SNIFF_BYTES = 512

    // A BOM-less UTF-16 file has a zero in (nearly) every other byte for ASCII-heavy text.
    private const val UTF16_ZERO_SHARE = 0.3

    // Tried in order when the text isn't valid UTF-8. A Shift_JIS file almost never decodes as
    // strict EUC-JP (its kana lead bytes 0x82/0x83 aren't EUC lead bytes), so EUC-JP goes first.
    private val FALLBACKS = listOf("EUC-JP", "windows-31j", "windows-1252")

    /**
     * Decodes [bytes]: UTF-8/UTF-16 LE/UTF-16 BE by BOM (BOM removed), BOM-less UTF-16 by its zero
     * bytes, then strict UTF-8, then EUC-JP, Shift_JIS (windows-31j) and windows-1252, the first that
     * decodes without errors. Never throws.
     */
    fun decode(bytes: ByteArray): String {
        val bom = bomCharset(bytes)
        val text =
            if (bom != null) {
                bytes.copyOfRange(fromIndex = bom.second, toIndex = bytes.size).toString(bom.first)
            } else {
                utf16WithoutBom(bytes) ?: strict(bytes = bytes, charset = Charsets.UTF_8) ?: fallback(bytes)
            }
        return text.trimStart(BOM)
    }

    private fun bomCharset(bytes: ByteArray): Pair<Charset, Int>? {
        val b0 = byteAt(bytes = bytes, index = 0)
        val b1 = byteAt(bytes = bytes, index = 1)
        val b2 = byteAt(bytes = bytes, index = 2)
        return when {
            b0 == BOM_UTF8_0 && b1 == BOM_UTF8_1 && b2 == BOM_UTF8_2 -> Charsets.UTF_8 to UTF8_BOM_SIZE
            b0 == BOM_FF && b1 == BOM_FE -> Charsets.UTF_16LE to UTF16_BOM_SIZE
            b0 == BOM_FE && b1 == BOM_FF -> Charsets.UTF_16BE to UTF16_BOM_SIZE
            else -> null
        }
    }

    private fun byteAt(bytes: ByteArray, index: Int): Int? =
        if (index < bytes.size) bytes[index].toInt() and BYTE_MASK else null

    private fun utf16WithoutBom(bytes: ByteArray): String? {
        val sample = bytes.size.coerceAtMost(UTF16_SNIFF_BYTES) and 1.inv()
        if (sample < 2) return null
        val evenZeros = (0 until sample step 2).count { bytes[it].toInt() == 0 }
        val oddZeros = (1 until sample step 2).count { bytes[it].toInt() == 0 }
        val pairs = sample / 2
        val charset =
            when {
                oddZeros > pairs * UTF16_ZERO_SHARE && evenZeros == 0 -> Charsets.UTF_16LE
                evenZeros > pairs * UTF16_ZERO_SHARE && oddZeros == 0 -> Charsets.UTF_16BE
                else -> null
            }
        return charset?.let { strict(bytes = bytes, charset = it) }
    }

    private fun fallback(bytes: ByteArray): String {
        for (name in FALLBACKS) {
            val decoded = runCatching { Charset.forName(name) }.getOrNull()?.let { strict(bytes = bytes, charset = it) }
            if (decoded != null) return decoded
        }
        return String(bytes, Charsets.ISO_8859_1)
    }

    private fun strict(bytes: ByteArray, charset: Charset): String? {
        val decoder =
            charset
                .newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
        return try {
            decoder.decode(ByteBuffer.wrap(bytes)).toString()
        } catch (_: CharacterCodingException) {
            null
        }
    }
}
