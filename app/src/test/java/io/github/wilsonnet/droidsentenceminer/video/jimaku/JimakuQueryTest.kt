package io.github.wilsonnet.droidsentenceminer.video.jimaku

import org.junit.Assert.assertEquals
import org.junit.Test

class JimakuQueryTest {
    @Test
    fun `the series title wins, the episode comes from the file`() {
        val query = JimakuQuery.from(seriesTitle = "未来戦隊タイムレンジャー", fileName = "Mirai Sentai Timeranger - 24.mkv")
        assertEquals(JimakuQuery(text = "未来戦隊タイムレンジャー", episode = 24), query)
    }

    @Test
    fun `a blank title falls back to the file's series`() {
        val query = JimakuQuery.from(seriesTitle = " ", fileName = "[Group] Sousou no Frieren - 05 (1080p) [ABCD1234].mkv")
        assertEquals(JimakuQuery(text = "Sousou no Frieren", episode = 5), query)
    }

    @Test
    fun `a bare number file name searches its stem`() {
        assertEquals(JimakuQuery(text = "24", episode = 24), JimakuQuery.from(seriesTitle = "", fileName = "24.mkv"))
    }
}
