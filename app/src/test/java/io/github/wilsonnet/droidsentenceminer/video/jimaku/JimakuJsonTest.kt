package io.github.wilsonnet.droidsentenceminer.video.jimaku

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class JimakuJsonTest {
    private val searchBody =
        listOf(
            """[{"id":1234,"name":"Mirai Sentai Timeranger","japanese_name":"未来戦隊タイムレンジャー",""",
            """"english_name":null,"anilist_id":null,"tmdb_id":"tv:4571","creator_id":5,"notes":null,""",
            """"last_modified":"2025-03-01T10:00:00Z","flags":{"anime":false,"movie":false,"adult":false,""",
            """"external":true,"unverified":false}},""",
            """{"id":99,"name":"Sousou no Frieren","japanese_name":"葬送のフリーレン","english_name":"Frieren",""",
            """"anilist_id":154587,"last_modified":"2024-01-01T00:00:00Z","flags":{"anime":true}}]""",
        ).joinToString("")

    @Test
    fun `parses search entries`() {
        val entries = JimakuJson.entries(searchBody)
        assertEquals(2, entries.size)
        val timeranger = entries[0]
        assertEquals(1234L, timeranger.id)
        assertEquals("未来戦隊タイムレンジャー", timeranger.title)
        assertNull(timeranger.englishName)
        assertEquals("tv:4571", timeranger.tmdbId)
        assertFalse(timeranger.flags.isAnime)
        assertTrue(timeranger.flags.isExternal)
        val frieren = entries[1]
        assertEquals(154_587L, frieren.anilistId)
        assertTrue(frieren.flags.isAnime)
        assertFalse(frieren.flags.isMovie)
    }

    @Test
    fun `an entry without a japanese name shows romaji`() {
        val entry = JimakuJson.entries("""[{"id":1,"name":"Show","last_modified":"x","flags":{}}]""").single()
        assertEquals("Show", entry.title)
    }

    @Test
    fun `parses files`() {
        val body =
            listOf(
                """[{"url":"https://jimaku.cc/entry/1234/download/Timeranger%2024.srt","name":"Timeranger 24.srt",""",
                """"size":45678,"last_modified":"2025-03-01T10:00:00Z"},""",
                """{"url":"https://jimaku.cc/entry/1234/download/all.zip","name":"all.zip","size":1048576,""",
                """"last_modified":"2025-03-01T10:00:00Z"}]""",
            ).joinToString("")
        val files = JimakuJson.files(body)
        assertEquals(listOf("Timeranger 24.srt", "all.zip"), files.map { it.name })
        assertEquals(45_678L, files[0].size)
        assertEquals("https://jimaku.cc/entry/1234/download/Timeranger%2024.srt", files[0].url)
    }

    @Test
    fun `unauthorized is a refused key`() {
        // The live answer of /api/entries/search without a key (2026-11-28).
        val error = JimakuJson.error(code = 401, body = """{"error":"unauthorized","code":7}""", resetAfter = null)
        assertEquals(JimakuProblem.BAD_KEY, error.problem)
        assertEquals("HTTP 401: unauthorized", error.message)
        assertFalse(error.isRetryable)
    }

    @Test
    fun `rate limit carries the wait`() {
        val error = JimakuJson.error(code = 429, body = """{"error":"rate limited","code":3}""", resetAfter = "12.4")
        assertEquals(JimakuProblem.RATE_LIMITED, error.problem)
        assertEquals(13, error.retryAfterSeconds)
        assertTrue(error.advice.contains("13s"))
        assertTrue(error.isRetryable)
    }

    @Test
    fun `other statuses`() {
        assertEquals(JimakuProblem.NOT_FOUND, JimakuJson.error(code = 404, body = "", resetAfter = null).problem)
        val server = JimakuJson.error(code = 502, body = "<html>bad gateway</html>", resetAfter = null)
        assertEquals(JimakuProblem.SERVER, server.problem)
        assertEquals("HTTP 502: <html>bad gateway</html>", server.message)
    }

    @Test
    fun `garbage is a server problem`() {
        val error = runCatching { JimakuJson.entries("<html>") }.exceptionOrNull()
        assertEquals(JimakuProblem.SERVER, (error as? JimakuException)?.problem)
    }
}
