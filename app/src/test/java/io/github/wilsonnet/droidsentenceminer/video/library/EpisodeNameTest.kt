package io.github.wilsonnet.droidsentenceminer.video.library

import org.junit.Assert.assertEquals
import org.junit.Test

class EpisodeNameTest {
    private fun check(fileName: String, series: String, episode: Int?) {
        assertEquals(fileName, EpisodeName.Parsed(series = series, episode = episode), EpisodeName.parse(fileName))
    }

    @Test
    fun `plain dash names`() {
        check(fileName = "Mirai Sentai Timeranger - 24.mkv", series = "Mirai Sentai Timeranger", episode = 24)
        check(fileName = "Mirai Sentai Timeranger - 24.srt", series = "Mirai Sentai Timeranger", episode = 24)
        check(fileName = "Show - 05v2.mkv", series = "Show", episode = 5)
        check(fileName = "Show - 00.mkv", series = "Show", episode = 0)
        check(fileName = "One Piece - 1071 (1080p).mkv", series = "One Piece", episode = 1071)
        check(fileName = "Show - 01 - The Beginning.mkv", series = "Show", episode = 1)
        check(fileName = "86 - 05.mkv", series = "86", episode = 5)
        check(fileName = "Show 2nd Season - 03.mkv", series = "Show 2nd Season", episode = 3)
        check(fileName = "Show (2023) - 01.mkv", series = "Show", episode = 1)
    }

    @Test
    fun `fansub release names`() {
        check(fileName = "[Group] Show - 05 (1080p) [ABCD1234].mkv", series = "Show", episode = 5)
        check(fileName = "[SubsPlease] Sousou no Frieren - 05 (1080p) [F02B9CEE].mkv", series = "Sousou no Frieren", episode = 5)
        check(
            fileName = "[Erai-raws] Kusuriya no Hitorigoto - 12 [720p][Multiple Subtitle].mkv",
            series = "Kusuriya no Hitorigoto",
            episode = 12,
        )
        check(fileName = "[Group] Show [05][1080p][x264].mkv", series = "Show", episode = 5)
        check(fileName = "[Group][Show][05][BIG5][1080P].mp4", series = "Show", episode = 5)
        check(fileName = "Frieren_-_05_[1080p].mkv", series = "Frieren", episode = 5)
        check(fileName = "Show 05 [1080p].mkv", series = "Show", episode = 5)
    }

    @Test
    fun `scene and streaming names`() {
        check(fileName = "Show S01E05.mkv", series = "Show", episode = 5)
        check(fileName = "Sousou.no.Frieren.S01E05.1080p.WEB.H264-GROUP.mkv", series = "Sousou no Frieren", episode = 5)
        check(fileName = "Show.Name.s02e113.720p.mkv", series = "Show Name", episode = 113)
        check(fileName = "Show 1x05.mkv", series = "Show", episode = 5)
        check(fileName = "Kimetsu no Yaiba Ep.05.mkv", series = "Kimetsu no Yaiba", episode = 5)
        check(fileName = "Kimetsu no Yaiba Episode 5.mp4", series = "Kimetsu no Yaiba", episode = 5)
        check(fileName = "Show EP05 1080p.mkv", series = "Show", episode = 5)
        check(fileName = "Show #05.mkv", series = "Show", episode = 5)
        check(fileName = "Timeranger.24.mkv", series = "Timeranger", episode = 24)
        check(fileName = "Show 2 05.mkv", series = "Show 2", episode = 5)
    }

    @Test
    fun `japanese names`() {
        check(fileName = "未来戦隊タイムレンジャー 第24話「未来への帰還」.mkv", series = "未来戦隊タイムレンジャー", episode = 24)
        check(fileName = "未来戦隊タイムレンジャー 第２４話.mkv", series = "未来戦隊タイムレンジャー", episode = 24)
        check(fileName = "タイムレンジャー24話.mp4", series = "タイムレンジャー", episode = 24)
        check(fileName = "番組 第二十四話.mkv", series = "番組", episode = 24)
        check(fileName = "番組 第十話.mkv", series = "番組", episode = 10)
        check(fileName = "番組 第3回.mkv", series = "番組", episode = 3)
        check(fileName = "番組 第2期 第05話.mkv", series = "番組 第2期", episode = 5)
        check(fileName = "タイムレンジャー#24.mkv", series = "タイムレンジャー", episode = 24)
        check(fileName = "未来戦隊タイムレンジャー 24.mkv", series = "未来戦隊タイムレンジャー", episode = 24)
    }

    @Test
    fun `names without an episode`() {
        check(fileName = "Movie.mkv", series = "Movie", episode = null)
        check(fileName = "Your Name (2016) [1080p].mkv", series = "Your Name", episode = null)
        check(fileName = "Show 01-12 batch.zip", series = "Show", episode = null)
        check(fileName = "Show 1080p.mkv", series = "Show", episode = null)
        check(fileName = "24.mkv", series = "", episode = 24)
        check(fileName = "/storage/emulated/0/Movies/Show - 07.mkv", series = "Show", episode = 7)
    }
}
