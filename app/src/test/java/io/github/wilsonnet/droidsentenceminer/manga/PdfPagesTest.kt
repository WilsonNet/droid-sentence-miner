package io.github.wilsonnet.droidsentenceminer.manga

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class PdfPagesTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun sniffsPdfByHeaderNotByName() {
        val pdf = tempFolder.newFile("volume.cbz").apply { writeText("%PDF-1.5\n%body") }
        val zip = tempFolder.newFile("volume.pdf").apply { writeBytes(byteArrayOf(0x50, 0x4B, 0x03, 0x04, 0x00)) }
        val tiny = tempFolder.newFile("tiny").apply { writeText("%PD") }
        assertTrue(PdfPages.isPdf(pdf))
        assertFalse(PdfPages.isPdf(zip))
        assertFalse(PdfPages.isPdf(tiny))
    }

    @Test
    fun volumeTitleDropsOnlyVolumeExtensions() {
        assertEquals("La Derniere Nuit", volumeTitleOf("La Derniere Nuit.pdf"))
        assertEquals("Vol 1", volumeTitleOf("Vol 1.CBZ"))
        assertEquals("Vol 1", volumeTitleOf("Vol 1.zip"))
        assertEquals("Mr. Smith", volumeTitleOf("Mr. Smith"))
    }
}
