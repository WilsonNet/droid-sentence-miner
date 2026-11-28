package io.github.wilsonnet.droidsentenceminer.video.subs

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SubtitleParserTest {
    private fun lines(vararg text: String) = text.joinToString("\n")

    @Test
    fun `srt with BOM, CRLF and half-width speaker labels`() {
        val srt =
            '\uFEFF' +
                lines(
                    "1",
                    "00:00:52,477 --> 00:00:54,412",
                    "(ﾅﾚｰﾀｰ)",
                    "<西暦３０００年の未来人たちと",
                    "",
                    "2",
                    "00:00:54,412 --> 00:00:56,348",
                    "１人の男が出会った>",
                    "",
                ).replace(oldValue = "\n", newValue = "\r\n")
        val track = SubtitleParser.parse(content = srt, fileName = "ep24.srt")
        assertEquals("srt", track.format)
        assertEquals(2, track.cues.size)
        assertEquals(52_477L, track.cues[0].startMs)
        assertEquals(54_412L, track.cues[0].endMs)
        // Narration brackets are text in SRT, not tags.
        assertEquals("(ﾅﾚｰﾀｰ)\n<西暦３０００年の未来人たちと", track.cues[0].text)
    }

    @Test
    fun `srt with broken numbering, duplicate indices and missing blank lines`() {
        val srt =
            lines(
                "1",
                "00:00:01,000 --> 00:00:02,000",
                "first",
                "1",
                "00:00:03,000 --> 00:00:04,000",
                "second",
                "",
                "",
                "00:00:05,000 --> 00:00:06,500",
                "<i>third</i> line",
                "{\\an8}top",
                "7",
                "00:00:07,000-->00:00:08,000",
                "fourth",
            )
        val cues = SubtitleParser.parse(content = srt, fileName = "x.srt").cues
        assertEquals(listOf("first", "second", "third line\ntop", "fourth"), cues.map { it.text })
        assertEquals(7_000L, cues[3].startMs)
    }

    @Test
    fun `srt sorts cues and drops empty or zero-length ones`() {
        val srt =
            lines(
                "1",
                "00:00:05,000 --> 00:00:06,000",
                "late",
                "",
                "2",
                "00:00:01,000 --> 00:00:02,000",
                "early",
                "",
                "3",
                "00:00:03,000 --> 00:00:03,000",
                "zero",
                "",
                "4",
                "00:00:04,000 --> 00:00:04,500",
                "",
            )
        assertEquals(
            listOf("early", "late"),
            SubtitleParser.parse(content = srt, fileName = "x.srt").cues.map {
                it.text
            },
        )
    }

    @Test
    fun `ass follows the Format line and strips overrides, drawings and comments`() {
        val ass =
            lines(
                "[Script Info]",
                "ScriptType: v4.00+",
                "",
                "[V4+ Styles]",
                "Format: Name, Fontname, Fontsize",
                "Style: Default,Arial,20",
                "",
                "[Events]",
                "Format: Layer, Style, Start, End, Name, MarginL, MarginR, MarginV, Effect, Text",
                """Dialogue: 0,Default,0:00:01.50,0:00:03.25,,0,0,0,,{\i1}Hello,{\i0} world\Nsecond line""",
                "Comment: 0,Default,0:00:02.00,0:00:03.00,,0,0,0,,not shown",
                "Dialogue: 0,Default,0:00:04.00,0:00:05.00,,0,0,0,,{\\p1}m 0 0 l 100 0 100 100{\\p0}",
                "Dialogue: 0,Default,0:00:06.00,0:00:07.00,,0,0,0,,a\\hb\\nc",
                "Dialogue: 0,Signs,0:00:08.00,0:00:09.00,,0,0,0,,{\\pos(10,10)}看板",
                "Dialogue: 0,OP_Romaji,0:00:10.00,0:00:11.00,,0,0,0,,{\\k20}la{\\k30}la",
            )
        val cues = SubtitleParser.parse(content = ass, fileName = "ep.ass").cues
        assertEquals(listOf("Hello, world\nsecond line", "a b c", "看板", "lala"), cues.map { it.text })
        assertEquals(1_500L, cues[0].startMs)
        assertEquals(3_250L, cues[0].endMs)
        assertEquals("Default", cues[0].style)
        assertFalse(cues[0].isSign)
        assertTrue(cues[2].isSign)
        assertTrue(cues[3].isSign)
    }

    @Test
    fun `ass drawing mode only drops the drawn part`() {
        assertEquals("before after", AssParser.displayText("before {\\p1}m 0 0 l 1 1{\\p0}after"))
    }

    @Test
    fun `ass style names that mark songs and signs`() {
        val styles =
            listOf("OP", "ED-JP", "Signs", "Song_Romaji", "Title", "Karaoke", "Default", "Main", "Italics", "Opinion")
        val signs =
            styles.map { style ->
                val cues = AssParser.parse(lines("[Events]", "Dialogue: 0,0:00:01.00,0:00:02.00,$style,,0,0,0,,x"))
                cues.single().isSign
            }
        assertEquals(listOf(true, true, true, true, true, true, false, false, false, false), signs)
    }

    @Test
    fun `webvtt with header, notes, identifiers, cue settings and tags`() {
        val vtt =
            lines(
                "WEBVTT - Example",
                "",
                "NOTE this is a note",
                "spanning two lines",
                "",
                "STYLE",
                "::cue { color: red }",
                "",
                "intro",
                "00:01.000 --> 00:02.500 position:10% align:start",
                "<v Roger>Hi &amp; <c.yellow>welcome</c></v>",
                "",
                "01:00:03.000 --> 01:00:04.000",
                "<ruby>漢字<rt>かんじ</rt></ruby>と<00:00:03.500>かな",
            )
        val track = SubtitleParser.parse(content = vtt, fileName = "a.vtt")
        assertEquals("vtt", track.format)
        assertEquals(listOf("Hi & welcome", "漢字とかな"), track.cues.map { it.text })
        assertEquals(1_000L, track.cues[0].startMs)
        assertEquals(2_500L, track.cues[0].endMs)
        assertEquals(3_603_000L, track.cues[1].startMs)
    }

    @Test
    fun `format is sniffed when the extension is unknown`() {
        val vtt = lines("WEBVTT", "", "00:01.000 --> 00:02.000", "x")
        assertEquals("vtt", SubtitleParser.parse(content = vtt, fileName = "subs.txt").format)
        assertEquals("ass", SubtitleParser.parse(content = "[Script Info]\n[Events]", fileName = "subs").format)
        assertEquals("srt", SubtitleParser.parse(content = "1\n00:00:01,000 --> 00:00:02,000\nx", fileName = "subs").format)
    }

    @Test
    fun `srt writer round-trips`() {
        val cues =
            listOf(
                SubtitleCue(startMs = 1_000L, endMs = 2_500L, text = "one\ntwo"),
                SubtitleCue(startMs = 3_723_004L, endMs = 3_724_000L, text = "three"),
            )
        val written = SrtWriter.write(cues)
        val expected =
            lines("1", "00:00:01,000 --> 00:00:02,500", "one", "two", "", "2", "01:02:03,004 --> 01:02:04,000", "three", "", "")
        assertEquals(expected, written)
        assertEquals(cues, SubtitleParser.parse(content = written, fileName = "w.srt").cues)
        assertEquals("00:00:00,000", SrtWriter.time(-5L))
    }
}
