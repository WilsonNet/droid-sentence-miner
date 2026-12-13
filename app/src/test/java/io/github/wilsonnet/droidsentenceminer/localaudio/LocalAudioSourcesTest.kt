package io.github.wilsonnet.droidsentenceminer.localaudio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalAudioSourcesTest {
    @Test
    fun `without a config every indexed source is used in index order with the folder convention`() {
        assertEquals(emptyList<LocalAudioSource>(), LocalAudioSources.parseConfig(null))
        assertEquals(emptyList<LocalAudioSource>(), LocalAudioSources.parseConfig("not json"))
        val sources = LocalAudioSources.resolve(present = listOf("beta", "alpha"), config = emptyList())
        assertEquals(listOf("beta", "alpha"), sources.map { it.id })
        assertEquals(listOf("beta_files", "alpha_files"), sources.map { it.folder })
    }

    @Test
    fun `a config's paths are read relative to user_files and absolute ones fall back`() {
        val config =
            listOf(
                """{"sources": [""",
                """{"type": "x", "id": "gamma", "path": "user_files/gamma_audio", "display": "Gamma (%s)"},""",
                """{"type": "x", "id": "beta", "path": "C:\\audio\\beta", "display": "Beta"},""",
                """{"type": "x", "id": "alpha", "path": "/home/me/alpha", "display": "Alpha %s"}""",
                "]}",
            ).joinToString("")
        val sources = LocalAudioSources.parseConfig(config)
        assertEquals(listOf("gamma", "beta", "alpha"), sources.map { it.id })
        assertEquals(listOf("gamma_audio", "beta_files", "alpha_files"), sources.map { it.folder })
    }

    @Test
    fun `configured sources come first and sources missing from the index are dropped`() {
        val config = listOf(LocalAudioSource(id = "gamma", folder = "g"), LocalAudioSource(id = "absent", folder = "a"))
        val sources = LocalAudioSources.resolve(present = listOf("alpha", "gamma"), config = config)
        assertEquals(listOf("gamma", "alpha"), sources.map { it.id })
        assertEquals(listOf("g", "alpha_files"), sources.map { it.folder })
    }

    @Test
    fun `the query matches the add-on's, with and without a reading`() {
        val sources = LocalAudioSources.resolve(present = listOf("alpha", "beta"), config = emptyList())
        val (withReading, args) = LocalAudioSources.query(expression = "帯広", reading = "おびひろ", sources = sources)
        assertTrue(withReading.contains("expression = ? AND (reading IS NULL OR reading = ?)"))
        assertTrue(withReading.endsWith("ORDER BY (CASE source WHEN ? THEN 0 WHEN ? THEN 1 END), reading"))
        assertEquals(listOf("帯広", "おびひろ", "alpha", "beta", "alpha", "beta"), args)
        val (anyReading, anyArgs) = LocalAudioSources.query(expression = "猫", reading = "", sources = sources)
        assertTrue(!anyReading.contains("reading = ?"))
        assertEquals(listOf("猫", "alpha", "beta", "alpha", "beta"), anyArgs)
    }

    @Test
    fun `names come from the config template, else the source id`() {
        val templated = LocalAudioSource(id = "alpha", folder = "alpha_files", display = "Alpha (%s)")
        val fixed = LocalAudioSource(id = "beta", folder = "beta_files", display = "Beta")
        val plain = LocalAudioSource(id = "gamma", folder = "gamma_files")
        assertEquals("Alpha (speaker)", LocalAudioSources.displayName(templated, "speaker"))
        assertEquals("Beta", LocalAudioSources.displayName(fixed, "ignored"))
        assertEquals("gamma ネ＼コ [1]", LocalAudioSources.displayName(plain, "ネ＼コ [1]"))
        assertEquals("gamma", LocalAudioSources.displayName(plain, null))
        assertEquals("Alpha", LocalAudioSources.shortName(templated))
        assertEquals("gamma", LocalAudioSources.shortName(plain))
    }

    @Test
    fun `paths cannot leave the source folder`() {
        assertEquals("speaker/目的.opus", LocalAudioSources.safeRelativePath("speaker/目的.opus"))
        assertEquals("media/x.opus", LocalAudioSources.safeRelativePath("media\\x.opus"))
        assertNull(LocalAudioSources.safeRelativePath("../entries.db"))
        assertNull(LocalAudioSources.safeRelativePath("/etc/hosts"))
        assertNull(LocalAudioSources.safeRelativePath("a//b"))
        assertNull(LocalAudioSources.safeRelativePath(""))
    }

    @Test
    fun `only audio files have a mime type`() {
        assertEquals("audio/ogg", LocalAudioSources.mimeType("audio/1.opus"))
        assertEquals("audio/mpeg", LocalAudioSources.mimeType("a.MP3"))
        assertNull(LocalAudioSources.mimeType("index.json"))
    }
}
