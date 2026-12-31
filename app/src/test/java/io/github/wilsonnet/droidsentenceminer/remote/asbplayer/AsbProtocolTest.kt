package io.github.wilsonnet.droidsentenceminer.remote.asbplayer

import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AsbProtocolTest {
    private fun result(json: String) = AsbProtocol.response("""{"jsonrpc":"2.0","id":"1","result":$json}""")?.result

    @Test
    fun `a request is JSON-RPC 2`() {
        val expected = """{"jsonrpc":"2.0","id":"a","method":"set-playback-state","params":{"paused":true}}"""
        assertEquals(
            expected,
            AsbProtocol.request(id = "a", method = AsbProtocol.SET_PLAYBACK, params = mapOf("paused" to JsonPrimitive(true))),
        )
    }

    @Test
    fun `an error answers the request without a result, junk is no response`() {
        val error = AsbProtocol.response("""{"jsonrpc":"2.0","id":"1","error":{"code":-32601,"message":"Method not found"}}""")
        assertNotNull(error)
        assertNull(error?.result)
        assertNull(AsbProtocol.response("PING"))
        assertNull(AsbProtocol.response("""{"jsonrpc":"2.0","id":null}"""))
    }

    @Test
    fun `media with and without subtitles`() {
        val media =
            AsbProtocol.media(
                result(
                    """{"media":[{"id":"a","type":"streaming","loadedSubtitles":[],"active":true},""" +
                        """{"id":"b","title":"T","loadedSubtitles":[{"trackNumber":1,"fileName":"ja.srt"}],"active":false}]}""",
                ),
            )
        assertEquals(listOf("a", "b"), media.map { it.id })
        assertEquals(listOf(AsbTrack(number = 1, name = "ja.srt")), media[1].tracks)
        assertEquals("b", AsbLines.choose(media = media, preferredId = null)?.id)
        assertEquals("a", AsbLines.choose(media = media, preferredId = "a")?.id)
        assertEquals("b", AsbLines.choose(media = media, preferredId = "gone")?.id)
    }

    @Test
    fun `lines are sorted and blank ones dropped`() {
        val lines =
            AsbProtocol.lines(
                result(
                    """{"subtitles":[{"text":"二","start":2000,"end":2500.5,"track":0},{"text":" ","start":10,"end":20,"track":0},""" +
                        """{"text":"一\n行","start":1000,"end":1500,"track":0}]}""",
                ),
            )
        assertEquals(listOf("一\n行", "二"), lines.map { it.text })
        assertEquals(-1, AsbLines.lastStarted(lines, 999))
        assertEquals(0, AsbLines.lastStarted(lines, 1000))
        assertEquals(0, AsbLines.lastStarted(lines, 1999))
        assertEquals(1, AsbLines.lastStarted(lines, 9000))
        assertEquals(-1, AsbLines.lastStarted(emptyList(), 9000))
    }

    @Test
    fun `the store version doesn't say whether subtitles are visible`() {
        val state =
            """{"playbackState":{"currentTimeMs":61234.7,"paused":false,"playbackRate":1.25,"subtitlesRevision":1795878000000,"sampledAt":1}}"""
        val playback = AsbProtocol.playback(result(state))
        assertEquals(61_234L, playback?.positionMs)
        assertEquals("1795878000000", playback?.revision)
        assertNull(playback?.areSubtitlesVisible)
        assertNull(AsbProtocol.playback(result("{}")))
    }

    @Test
    fun `a capture keeps the picture when the audio failed`() {
        assertNull(AsbProtocol.capture(result("""{"cards":[]}""")))
        val card =
            """{"id":"c","audio":{"base64":"","extension":"webm","error":1},"image":{"base64":"AQID","extension":"jpeg"}}"""
        val capture = AsbProtocol.capture(result("""{"cards":[$card]}"""))
        assertNull(capture?.audio)
        assertTrue(capture?.isDrmProtected == true)
        assertEquals(3, capture?.image?.size)
    }
}
