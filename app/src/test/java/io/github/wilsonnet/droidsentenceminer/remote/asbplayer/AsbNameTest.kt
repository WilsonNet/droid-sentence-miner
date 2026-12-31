package io.github.wilsonnet.droidsentenceminer.remote.asbplayer

import org.junit.Assert.assertEquals
import org.junit.Test

class AsbNameTest {
    private fun name(title: String, vararg files: String): AsbName {
        val tracks = files.mapIndexed { index, file -> AsbTrack(number = index, name = file) }
        return AsbName.from(media = AsbMedia(id = "a", title = title, tracks = tracks, isActive = true), number = 0)
    }

    @Test
    fun `a streaming video is named after its track, not the site`() {
        val file = "The Makanai: Cooking for the Maiko House S01E01 Change - ja - Japanese [CC].nfimsc"
        val expected =
            AsbName(title = "The Makanai: Cooking for the Maiko House S01E01 Change", detail = "Netflix · Japanese [CC]")
        assertEquals(expected, name("Netflix", file))
    }

    @Test
    fun `dashes in the title and regional language codes`() {
        assertEquals(AsbName(title = "A - B", detail = "Site · 中文"), name("Site", "A - B - zh-Hant - 中文.vtt"))
    }

    @Test
    fun `a tab title that names the video is not repeated`() {
        assertEquals(AsbName(title = "Video", detail = "Japanese"), name("Video - YouTube", "Video - ja - Japanese.srt"))
    }

    @Test
    fun `other files keep the tab's title`() {
        assertEquals(AsbName(title = "Netflix", detail = "show - 01.srt"), name("Netflix", "show - 01.srt"))
        assertEquals(AsbName(title = "Netflix", detail = ""), name("Netflix"))
    }
}
