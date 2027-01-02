package io.github.wilsonnet.droidsentenceminer.remote.player

import io.kotest.matchers.shouldBe
import org.junit.Test

class PlayerMessagesTest {
    @Test
    fun `reads what the page tells`() {
        val playlist = """{"event":"playlist","index":1,"items":[{"folder":"Season 2","label":"S02E01","name":"Show - S02E01.mkv"}]}"""
        val item = PlayerReport.Item(folder = "Season 2", label = "S02E01", name = "Show - S02E01.mkv")
        PlayerReport.parse(playlist) shouldBe PlayerReport.Playlist(index = 1, items = listOf(item))

        val state = """{"durationMs":1436114,"event":"state","paused":false,"positionMs":2950,"volume":0.5}"""
        PlayerReport.parse(state) shouldBe
            PlayerReport.State(positionMs = 2950, durationMs = 1_436_114, isPaused = false, volume = 0.5f)
    }

    @Test
    fun `leaves out what it does not know`() {
        PlayerReport.parse("""{"event":"failed","id":"a","message":"no sound","later":1}""") shouldBe
            PlayerReport.Failed(id = "a", message = "no sound")
        PlayerReport.parse("""{"event":"something new"}""") shouldBe null
        PlayerReport.parse("not json") shouldBe null
    }

    @Test
    fun `writes commands the way the page reads them`() {
        PlayerCommand.write(PlayerCommand.Pause) shouldBe """{"cmd":"pause"}"""
        PlayerCommand.write(PlayerCommand.ShowSubtitles(isShown = false)) shouldBe """{"cmd":"showSubtitles","shown":false}"""
        val line = PlayerCommand.Line(start = 1, end = 2, text = "猫")
        PlayerCommand.write(PlayerCommand.Subtitles(video = "a.mkv", cues = listOf(line))) shouldBe
            """{"cmd":"subtitles","video":"a.mkv","cues":[{"start":1,"end":2,"text":"猫"}]}"""
    }
}
