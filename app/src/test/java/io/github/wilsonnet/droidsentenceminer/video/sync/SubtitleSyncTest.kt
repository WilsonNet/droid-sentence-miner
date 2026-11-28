package io.github.wilsonnet.droidsentenceminer.video.sync

import io.github.wilsonnet.droidsentenceminer.lang.ja.JapaneseLanguage
import io.github.wilsonnet.droidsentenceminer.video.subs.SubtitleCue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random
import kotlin.math.abs

class SubtitleSyncTest {
    // A 20-minute "episode": lines of 1–4 s speech, 0.3–3 s pauses, longer pauses now and then.
    // The cue lingers 0.6 s after the speech, like broadcast captions.
    private val truth: List<SubtitleCue> = buildTruth()

    private fun buildTruth(): List<SubtitleCue> {
        val random = Random(SEED)
        val cues = ArrayList<SubtitleCue>()
        var t = 5_000L
        while (t < EPISODE_MS) {
            val speech = 1_000L + random.nextInt(3_000)
            cues += SubtitleCue(startMs = t, endMs = t + speech + LINGER_MS, text = "せりふ${cues.size}")
            t += speech + 300L + random.nextInt(2_700) + if (random.nextInt(8) == 0) 6_000L else 0L
        }
        return cues
    }

    // Speech activity of the truth (speech part only), with 5 % of frames flipped.
    private fun speechOf(cues: List<SubtitleCue>): ActivitySignal {
        val values = FloatArray((EPISODE_MS / ActivitySignal.FRAME_MS + 2_000).toInt())
        for (cue in cues) {
            for (t in cue.startMs / 10 until (cue.endMs - LINGER_MS) / 10) values[t.toInt()] = 1f
        }
        val random = Random(SEED + 1)
        for (i in values.indices) if (random.nextInt(20) == 0) values[i] = 1f - values[i]
        return ActivitySignal(values)
    }

    private fun maxStartError(result: SyncResult): Long {
        val errors = result.cues.indices.map { abs(result.cues[it].startMs - truth[it].startMs) }
        return errors.max()
    }

    private fun sync(cues: List<SubtitleCue>) =
        SubtitleSync.toAudio(cues = cues, speech = speechOf(truth), language = JapaneseLanguage)

    @Test
    fun `a constant offset is found to the frame`() {
        for (delta in listOf(-83_200L, -2_500L, 7_300L, 140_000L)) {
            val result = sync(SubtitleTiming.shift(cues = truth, deltaMs = delta))
            assertTrue("delta $delta: ${maxStartError(result)}", maxStartError(result) <= MAX_ERROR_MS)
            assertEquals(1, result.segments.size)
            assertEquals(
                -delta.toDouble(),
                result.segments
                    .single()
                    .offsetMs
                    .toDouble(),
                MAX_ERROR_MS.toDouble(),
            )
            assertTrue(result.confidence > SubtitleSync.LOW_CONFIDENCE)
            assertEquals(SyncMethod.AUDIO, result.method)
        }
    }

    @Test
    fun `a commercial break in the subtitles is split out`() {
        val index = truth.indexOfFirst { it.startMs > EPISODE_MS / 2 }
        val withBreak =
            SubtitleTiming.shiftFrom(
                cues = SubtitleTiming.shift(cues = truth, deltaMs = 30_000L),
                fromIndex = index,
                deltaMs = 90_000L,
            )
        val result = sync(withBreak)
        assertTrue(maxStartError(result).toString(), maxStartError(result) <= MAX_ERROR_MS)
        assertEquals(2, result.segments.size)
        assertEquals(index, result.segments[1].fromCueIndex)
    }

    @Test
    fun `a pal speed-up is undone`() {
        val ratio = 25.0 / (24_000.0 / 1_001.0)
        val result =
            sync(SubtitleTiming.shift(cues = SubtitleTiming.scale(cues = truth, ratio = 1 / ratio), deltaMs = 2_000L))
        assertEquals(ratio, result.fpsRatio, 1e-9)
        assertTrue(maxStartError(result).toString(), maxStartError(result) <= MAX_ERROR_MS)
    }

    @Test
    fun `reference sync follows another track with different line breaks`() {
        // The reference splits every line in two halves, like another language's track.
        val reference =
            truth.flatMap { cue ->
                val middle = (cue.startMs + cue.endMs) / 2
                listOf(cue.copy(endMs = middle - 100L), cue.copy(startMs = middle, text = "half"))
            }
        val result =
            SubtitleSync.toReference(
                cues = SubtitleTiming.shift(cues = truth, deltaMs = -41_000L),
                reference = reference,
                language = JapaneseLanguage,
            )
        assertEquals(SyncMethod.REFERENCE, result.method)
        assertTrue(maxStartError(result).toString(), maxStartError(result) <= MAX_ERROR_MS)
    }

    @Test
    fun `music lines move with their neighbours but are not scored`() {
        val withMusic = truth.toMutableList()
        withMusic.add(index = 3, element = SubtitleCue(startMs = truth[2].endMs, endMs = truth[3].startMs, text = "♬～"))
        val result =
            SubtitleSync.toAudio(
                cues = SubtitleTiming.shift(cues = withMusic, deltaMs = 5_000L),
                speech = speechOf(truth),
                language = JapaneseLanguage,
            )
        assertEquals(truth[2].endMs.toDouble(), result.cues[3].startMs.toDouble(), MAX_ERROR_MS.toDouble())
    }

    @Test
    fun `no speech or no lines leaves the cues alone with zero confidence`() {
        val result = SubtitleSync.toAudio(cues = listOf(SubtitleCue(startMs = 0L, endMs = 1_000L, text = "♬～")), speech = speechOf(truth))
        assertEquals(0.0, result.confidence, 0.0)
        assertEquals(0L, result.cues.single().startMs)
    }

    @Test
    fun `random speech gives low confidence`() {
        val random = Random(SEED + 2)
        val noise = ActivitySignal(FloatArray((EPISODE_MS / 10).toInt()) { if (random.nextInt(3) == 0) 1f else 0f })
        val result = SubtitleSync.toAudio(cues = truth, speech = noise, language = JapaneseLanguage)
        assertTrue(result.confidence.toString(), result.confidence < SubtitleSync.LOW_CONFIDENCE)
    }

    private companion object {
        const val SEED = 42L
        const val EPISODE_MS = 1_200_000L
        const val LINGER_MS = 600L
        const val MAX_ERROR_MS = 30L
    }
}
