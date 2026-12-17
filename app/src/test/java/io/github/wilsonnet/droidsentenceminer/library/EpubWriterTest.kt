package io.github.wilsonnet.droidsentenceminer.library

import io.github.wilsonnet.droidsentenceminer.ebook.EpubPackage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipFile

class EpubWriterTest {
    @Test
    fun `a written book reads back with its metadata, spine, contents and direction`() {
        val file = File.createTempFile("book", ".epub")
        try {
            val draft =
                EpubDraft(
                    title = "走れメロス",
                    author = "太宰治 & co",
                    language = "ja",
                    chapters = listOf(EpubChapter(title = "一", body = "<p>メロスは激怒した。</p>"), EpubChapter(title = "二", body = "<p>b</p>")),
                    isVertical = true,
                )
            EpubWriter.write(draft = draft, into = file)
            ZipFile(file).use { zip ->
                val first = zip.entries().nextElement()
                assertEquals("mimetype", first.name)
                assertEquals(ZipEntry.STORED, first.method)
                val book =
                    EpubPackage.parse(fallbackTitle = "x") { path ->
                        zip.getEntry(path)?.let { zip.getInputStream(it).readBytes() }
                    }
                assertEquals("走れメロス", book.title)
                assertEquals("太宰治 & co", book.author)
                assertEquals(2, book.spine.size)
                assertTrue(book.isRightToLeft)
                assertEquals(listOf("一", "二"), book.toc.map { it.title })
                val css = zip.getInputStream(zip.getEntry("OEBPS/style.css")).readBytes().decodeToString()
                assertTrue(css.contains("vertical-rl"))
            }
        } finally {
            file.delete()
        }
    }
}
