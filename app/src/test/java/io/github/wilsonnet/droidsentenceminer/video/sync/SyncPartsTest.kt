package io.github.wilsonnet.droidsentenceminer.video.sync

import io.github.wilsonnet.droidsentenceminer.video.media.StreamingResampler
import io.github.wilsonnet.droidsentenceminer.video.subs.SubtitleCue
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

class SyncPartsTest {
    private val cues =
        listOf(
            SubtitleCue(startMs = 1_000L, endMs = 2_000L, text = "a"),
            SubtitleCue(startMs = 3_000L, endMs = 4_000L, text = "b"),
            SubtitleCue(startMs = 5_000L, endMs = 6_000L, text = "c"),
        )

    @Test
    fun `manual shifts and bring-line-to-now`() {
        assertEquals(
            listOf(500L, 2_500L, 4_500L),
            SubtitleTiming.shift(cues = cues, deltaMs = -500L).map {
                it.startMs
            },
        )
        assertEquals(
            listOf(1_000L, 3_700L, 5_700L),
            SubtitleTiming.shiftFrom(cues = cues, fromIndex = 1, deltaMs = 700L).map { it.startMs },
        )
        assertEquals(
            listOf(8_000L, 10_000L, 12_000L),
            SubtitleTiming.alignCueTo(cues = cues, index = 1, timeMs = 10_000L).map { it.startMs },
        )
        assertEquals(
            listOf(1_000L, 3_000L, 9_000L),
            SubtitleTiming.alignFrom(cues = cues, index = 2, timeMs = 9_000L).map {
                it.startMs
            },
        )
        assertEquals(cues, SubtitleTiming.alignCueTo(cues = cues, index = 9, timeMs = 0L))
        assertEquals(listOf(2_000L, 6_000L, 10_000L), SubtitleTiming.scale(cues = cues, ratio = 2.0).map { it.startMs })
        assertEquals(1, SubtitleTiming.cueAt(cues = cues, timeMs = 3_500L))
        assertEquals(-1, SubtitleTiming.cueAt(cues = cues, timeMs = 10L))
    }

    @Test
    fun `segments apply per cue range after scaling`() {
        val segments =
            listOf(
                OffsetSegment(fromCueIndex = 0, toCueIndex = 1, offsetMs = 100L),
                OffsetSegment(fromCueIndex = 2, toCueIndex = 2, offsetMs = -1_000L),
            )
        assertEquals(
            listOf(1_100L, 3_100L, 4_000L),
            SubtitleTiming.apply(cues = cues, segments = segments).map {
                it.startMs
            },
        )
    }

    @Test
    fun `fft matches a direct dft and inverts`() {
        val size = 64
        val random = Random(1L)
        val re = DoubleArray(size) { random.nextGaussian() }
        val im = DoubleArray(size) { random.nextGaussian() }
        val fft = Fft(size)
        val outRe = re.copyOf()
        val outIm = im.copyOf()
        fft.forward(re = outRe, im = outIm)
        for (k in 0 until size) {
            var sumRe = 0.0
            var sumIm = 0.0
            for (n in 0 until size) {
                val angle = -2 * PI * k * n / size
                sumRe += re[n] * cos(angle) - im[n] * sin(angle)
                sumIm += re[n] * sin(angle) + im[n] * cos(angle)
            }
            assertEquals(sumRe, outRe[k], 1e-9)
            assertEquals(sumIm, outIm[k], 1e-9)
        }
        fft.inverse(re = outRe, im = outIm)
        assertArrayEquals(re, outRe, 1e-9)
        assertArrayEquals(im, outIm, 1e-9)
    }

    @Test
    fun `split aligner never lets blocks overlap`() {
        // Two blocks 1 s apart; the target wants the first one 3 s later, which would overlap.
        val target = FloatArray(1_000)
        for (t in 400 until 500) target[t] = 1f
        for (t in 600 until 700) target[t] = 1f
        val spans = Spans(starts = intArrayOf(100, 300), ends = intArrayOf(200, 400))
        val blocks = SplitAligner.blocksOf(spans = spans, gapFrames = 50)
        assertEquals(2, blocks.size)
        val (offsets, _) =
            SplitAligner(
                target = target,
                spans = spans,
                blocks = blocks,
            ).solve(candidates = (0..400).toList().toIntArray(), penalties = doubleArrayOf(0.0, 0.0))
        assertTrue(offsets[0] + 200 <= offsets[1] + 300)
        assertEquals(300, offsets[1])
    }

    @Test
    fun `resampler keeps a 1 kHz tone and removes a 12 kHz one when going 48 to 16 kHz`() {
        val input = 48_000
        val toneLow = FloatArray(input) { (0.5 * sin(2 * PI * 1_000 * it / input)).toFloat() }
        val toneHigh = FloatArray(input) { (0.5 * sin(2 * PI * 12_000 * it / input)).toFloat() }
        assertEquals(0.5 / sqrt(2.0), rms(resample(samples = toneLow, from = input, to = 16_000)), 0.02)
        assertTrue(rms(resample(samples = toneHigh, from = input, to = 16_000)) < 0.01)
        assertEquals(16_000.0, resample(samples = toneLow, from = input, to = 16_000).size.toDouble(), 2.0)
        assertEquals(16_000.0, resample(samples = FloatArray(44_100), from = 44_100, to = 16_000).size.toDouble(), 2.0)
    }

    @Test
    fun `vad gives the same answer in one piece or in chunks, and marks speech-like modulation`() {
        val rate = 16_000
        val random = Random(3L)
        // 4 s of steady hum, then 4 s of 4 Hz on/off "syllables" of noise, twice.
        val samples =
            FloatArray(rate * 16) { i ->
                val second = i / rate
                val isSyllables = second % 8 >= 4
                val gate =
                    if (isSyllables && i * 8 / rate % 2 == 0) {
                        1.0
                    } else if (isSyllables) {
                        0.05
                    } else {
                        0.3
                    }
                (gate * random.nextGaussian() * 0.1 + 0.05 * sin(2 * PI * 440 * i / rate)).toFloat()
            }
        val whole = ModulationVad().detect(samples = samples, sampleRate = rate)
        val stream = ModulationVad().stream(rate)
        var at = 0
        while (at < samples.size) {
            val length = minOf(a = 1_234, b = samples.size - at)
            stream.push(samples = samples, offset = at, length = length)
            at += length
        }
        val chunked = stream.finish()
        assertEquals(1_600, whole.values.size)
        assertArrayEquals(whole.values, chunked.values, 1e-6f)
        val steady = whole.values.copyOfRange(fromIndex = 100, toIndex = 350).average()
        val syllables = whole.values.copyOfRange(fromIndex = 450, toIndex = 750).average()
        assertTrue("steady $steady syllables $syllables", syllables > steady + 0.2)
    }

    private fun resample(samples: FloatArray, from: Int, to: Int): FloatArray {
        val resampler = StreamingResampler(inputRate = from, outputRate = to)
        val first = resampler.process(input = samples, offset = 0, length = samples.size / 3)
        val second = resampler.process(input = samples, offset = samples.size / 3, length = samples.size - samples.size / 3)
        return first + second + resampler.flush()
    }

    private fun rms(samples: FloatArray): Double {
        val middle = samples.copyOfRange(fromIndex = samples.size / 4, toIndex = samples.size * 3 / 4)
        return sqrt(middle.sumOf { it.toDouble() * it } / middle.size)
    }
}
