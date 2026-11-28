package io.github.wilsonnet.droidsentenceminer.video.jimaku

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.nio.charset.Charset
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class JimakuFilesTest {
    private fun zip(names: List<String>, charset: Charset = Charsets.UTF_8): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out, charset).use { zip ->
            names.forEach { name ->
                zip.putNextEntry(ZipEntry(name))
                if (!name.endsWith("/")) zip.write(srt(name).toByteArray())
                zip.closeEntry()
            }
        }
        return out.toByteArray()
    }

    private fun problemOf(block: () -> Unit): JimakuProblem? =
        (runCatching(block).exceptionOrNull() as? JimakuException)?.problem

    private fun file(name: String) = JimakuFile(url = "https://jimaku.cc/x/$name", name = name)

    @Test
    fun `a subtitle download is used as is`() {
        val bytes = srt("こんにちは").toByteArray()
        val subtitles = JimakuFiles.extract(name = "Timeranger 24.srt", bytes = bytes, episode = 24)
        assertEquals("Timeranger 24.srt", subtitles.single().name)
        assertArrayEquals(bytes, subtitles.single().bytes)
    }

    @Test
    fun `a season zip is narrowed to the episode`() {
        val bytes =
            zip(
                listOf(
                    "Timeranger/",
                    "Timeranger/Mirai Sentai Timeranger - 23.srt",
                    "Timeranger/Mirai Sentai Timeranger - 24.srt",
                    "Timeranger/Mirai Sentai Timeranger - 24.ass",
                    "Timeranger/readme.txt",
                    "__MACOSX/Timeranger/._Mirai Sentai Timeranger - 24.srt",
                ),
            )
        val subtitles = JimakuFiles.extract(name = "Timeranger.zip", bytes = bytes, episode = 24)
        assertEquals(
            listOf("Mirai Sentai Timeranger - 24.ass", "Mirai Sentai Timeranger - 24.srt"),
            subtitles.map {
                it.name
            },
        )
    }

    @Test
    fun `a zip without the episode keeps every subtitle`() {
        val bytes = zip(listOf("b.srt", "a.ass", "cover.jpg"))
        assertEquals(
            listOf("a.ass", "b.srt"),
            JimakuFiles.extract(name = "x.zip", bytes = bytes, episode = 5).map {
                it.name
            },
        )
        assertEquals(
            listOf("a.ass", "b.srt"),
            JimakuFiles.extract(name = "x.zip", bytes = bytes, episode = null).map {
                it.name
            },
        )
    }

    @Test
    fun `shift_jis entry names are read`() {
        val bytes = zip(names = listOf("未来戦隊タイムレンジャー 第24話.srt"), charset = Charset.forName("Shift_JIS"))
        val subtitles = JimakuFiles.extract(name = "jp.zip", bytes = bytes, episode = 24)
        assertEquals("未来戦隊タイムレンジャー 第24話.srt", subtitles.single().name)
    }

    @Test
    fun `unsupported or empty archives fail clearly`() {
        val sevenZip = byteArrayOf(0x37, 0x7A, 0xBC.toByte(), 0xAF.toByte(), 0x27, 0x1C)
        assertEquals(
            JimakuProblem.UNSUPPORTED_ARCHIVE,
            problemOf {
                JimakuFiles.extract(name = "s.7z", bytes = sevenZip, episode = 1)
            },
        )
        val rar = "Rar!\u001a\u0007\u0000".toByteArray()
        assertEquals(
            JimakuProblem.UNSUPPORTED_ARCHIVE,
            problemOf {
                JimakuFiles.extract(name = "s.rar", bytes = rar, episode = 1)
            },
        )
        val noSubs = zip(listOf("readme.txt"))
        assertEquals(
            JimakuProblem.NO_SUBTITLES,
            problemOf {
                JimakuFiles.extract(name = "s.zip", bytes = noSubs, episode = 1)
            },
        )
    }

    @Test
    fun `files are narrowed to the episode`() {
        val files =
            listOf(
                file("Mirai Sentai Timeranger - 23.srt"),
                file("Mirai Sentai Timeranger - 24.srt"),
                file("[Group] Timeranger - 24 (DVD).ass"),
                file("Timeranger 01-25.zip"),
                file("Timeranger 26-51.zip"),
                file("Timeranger complete.zip"),
                file("notes.txt"),
            )
        val shown = JimakuFiles.forEpisode(files = files, episode = 24).map { it.name }
        assertEquals(
            listOf(
                "Mirai Sentai Timeranger - 24.srt",
                "[Group] Timeranger - 24 (DVD).ass",
                "Timeranger 01-25.zip",
                "Timeranger complete.zip",
            ),
            shown,
        )
        assertEquals(files, JimakuFiles.forEpisode(files = files, episode = null))
        assertEquals(emptyList<JimakuFile>(), JimakuFiles.forEpisode(files = files.take(2), episode = 7))
    }
}
