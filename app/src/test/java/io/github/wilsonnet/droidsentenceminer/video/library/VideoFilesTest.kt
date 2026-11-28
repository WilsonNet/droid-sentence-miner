package io.github.wilsonnet.droidsentenceminer.video.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VideoFilesTest {
    private fun picked(name: String): VideoFiles.Picked<String> = VideoFiles.Picked(handle = name, name = name)

    private fun pairNames(videos: List<String>, subtitles: List<String>): Map<String, String?> {
        val pairing = VideoFiles.pair(videos = videos.map(::picked), subtitles = subtitles.map(::picked))
        return pairing.videos.associate { (video, sub) -> video.name to sub?.name }
    }

    @Test
    fun `classifies by extension then MIME type`() {
        assertEquals(
            VideoFiles.Kind.VIDEO,
            VideoFiles.kindOf(name = "Mirai Sentai Timeranger - 24.mkv", mimeType = "application/octet-stream"),
        )
        assertEquals(VideoFiles.Kind.SUBTITLE, VideoFiles.kindOf(name = "ep.ASS", mimeType = null))
        assertEquals(VideoFiles.Kind.SUBTITLE, VideoFiles.kindOf(name = "ep.srt", mimeType = "text/plain"))
        assertEquals(VideoFiles.Kind.VIDEO, VideoFiles.kindOf(name = "no extension", mimeType = "video/mp4"))
        assertEquals(VideoFiles.Kind.OTHER, VideoFiles.kindOf(name = "notes.txt", mimeType = "text/plain"))
    }

    @Test
    fun `local providers are linked, everything else is copied`() {
        assertTrue(VideoFiles.isLocalProvider("com.android.externalstorage.documents"))
        assertTrue(VideoFiles.isLocalProvider("com.android.providers.media.documents"))
        assertTrue(VideoFiles.isLocalProvider("com.android.providers.downloads.documents"))
        assertFalse(VideoFiles.isLocalProvider("com.google.android.apps.docs.storage"))
        assertFalse(VideoFiles.isLocalProvider("com.google.android.apps.docs.storage.legacy"))
        assertFalse(VideoFiles.isLocalProvider("com.dropbox.android.FileCache"))
        assertFalse(VideoFiles.isLocalProvider(null))
    }

    @Test
    fun `pairs videos and subtitles by stem ignoring case`() {
        val pairs =
            pairNames(
                videos = listOf("Mirai Sentai Timeranger - 24.mkv", "Mirai Sentai Timeranger - 25.mkv"),
                subtitles = listOf("mirai sentai timeranger - 25.SRT", "Mirai Sentai Timeranger - 24.srt"),
            )
        assertEquals("Mirai Sentai Timeranger - 24.srt", pairs["Mirai Sentai Timeranger - 24.mkv"])
        assertEquals("mirai sentai timeranger - 25.SRT", pairs["Mirai Sentai Timeranger - 25.mkv"])
    }

    @Test
    fun `language tags between stem and extension are ignored, Japanese preferred`() {
        val pairs =
            pairNames(
                videos = listOf("Show - 01.mkv", "Show - 02.mp4"),
                subtitles = listOf("Show - 01.en.srt", "Show - 01.ja.srt", "Show - 02.jpn.forced.ass"),
            )
        assertEquals("Show - 01.ja.srt", pairs["Show - 01.mkv"])
        assertEquals("Show - 02.jpn.forced.ass", pairs["Show - 02.mp4"])
    }

    @Test
    fun `a dotted episode stem is not mistaken for a tag`() {
        assertEquals(listOf("show.s01e02"), VideoFiles.subtitleStems("Show.S01E02.srt"))
        assertEquals(listOf("show - 24.ja", "show - 24"), VideoFiles.subtitleStems("Show - 24.ja.srt"))
    }

    @Test
    fun `one video and one subtitle pair even with different names`() {
        val pairing = VideoFiles.pair(videos = listOf(picked("video.mkv")), subtitles = listOf(picked("captions.srt")))
        assertEquals(
            "captions.srt",
            pairing.videos
                .single()
                .second
                ?.name,
        )
        assertTrue(pairing.strays.isEmpty())
    }

    @Test
    fun `unmatched subtitles are strays when the pick is ambiguous`() {
        val pairing =
            VideoFiles.pair(
                videos = listOf(picked("a - 01.mkv"), picked("a - 02.mkv")),
                subtitles = listOf(picked("a - 03.srt")),
            )
        assertTrue(pairing.videos.all { it.second == null })
        assertEquals(listOf("a - 03.srt"), pairing.strays.map { it.name })
    }

    @Test
    fun `stray subtitles match library videos by their original name`() {
        val library =
            listOf(
                VideoEntity(id = 1, uri = "file:///a", title = "x", seriesTitle = "x", addedAt = 0, sourceName = "Show - 24.mkv"),
                VideoEntity(id = 2, uri = "file:///b", title = "y", seriesTitle = "y", addedAt = 0, sourceName = "Show - 25.mkv"),
            )
        assertEquals(2L, VideoFiles.matchLibrary(name = "show - 25.ja.srt", library = library)?.id)
        assertNull(VideoFiles.matchLibrary(name = "Show - 26.srt", library = library))
    }

    @Test
    fun `safe file names keep Japanese and drop separators`() {
        assertEquals("タイムレンジャー_24.srt", VideoFiles.safeFileName("タイムレンジャー/24.srt"))
        assertEquals("file", VideoFiles.safeFileName("..."))
    }
}
