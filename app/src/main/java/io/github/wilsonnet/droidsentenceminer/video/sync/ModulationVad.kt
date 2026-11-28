package io.github.wilsonnet.droidsentenceminer.video.sync

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.log10

/** Turns mono PCM into speech activity at 100 Hz ([ActivitySignal]). */
interface SpeechActivityDetector {
    /** A detector fed in chunks (decoder output), so a whole episode's PCM never sits in memory. */
    fun stream(sampleRate: Int): SpeechActivityStream

    /** Activity of [samples] (mono, [sampleRate] Hz, −1..1), one value per [ActivitySignal.FRAME_MS]. */
    fun detect(samples: FloatArray, sampleRate: Int): ActivitySignal {
        val stream = stream(sampleRate)
        stream.push(samples)
        return stream.finish()
    }
}

/** One detection run over chunks of audio. */
interface SpeechActivityStream {
    /** Feeds the next [length] samples of [samples] from [offset]. */
    fun push(samples: FloatArray, offset: Int = 0, length: Int = samples.size - offset)

    /** The activity of everything pushed. Call once. */
    fun finish(): ActivitySignal
}

/**
 * Pure-Kotlin voice activity for sync: syllabic modulation of the speech band.
 *
 * Speech switches energy between frequency bands several times a second (syllables, ~4 Hz); music
 * and effects mostly hold it. Per 20 ms frame: log energies of five bands between 300 and 4000 Hz
 * (256-point FFT), each band's deviation from its own 250 ms average, squared and averaged over
 * 500 ms, summed over bands; mapped through a logistic around the episode's median, and gated off
 * near the adaptive noise floor (3 s sliding minimum of the band energy).
 *
 * Measured on a BGM-heavy tokusatsu episode (tools/sub-sync-eval): frame AUC 0.84 against Silero VAD
 * and 0.77 against ASR word timings (Silero's own: 0.80; plain band energy: 0.62), and sync lands
 * closer to the hand-checked onsets than with Silero's probabilities. ~0.3 s per 24 minutes on a
 * desktop JVM.
 */
class ModulationVad : SpeechActivityDetector {
    override fun stream(sampleRate: Int): SpeechActivityStream = Stream(sampleRate)

    // Band energies are computed as samples arrive; the rest needs the whole episode's statistics.
    private class Stream(private val sampleRate: Int) : SpeechActivityStream {
        private val hop = (sampleRate * HOP_MS / MS_PER_SECOND).coerceAtLeast(1)
        private val fft = Fft(WINDOW)
        private val window = DoubleArray(WINDOW) { 0.5 - 0.5 * cos(2 * PI * it / WINDOW) }
        private val bandOfBin = bandsOfBins(sampleRate)
        private val features = Array(BAND_COUNT + 1) { GrowableDoubles() }
        private val re = DoubleArray(WINDOW)
        private val im = DoubleArray(WINDOW)
        private val sums = DoubleArray(BAND_COUNT)
        private var pending = FloatArray(WINDOW * 2)
        private var pendingSize = 0

        // Absolute index of pending[0], and of every sample received.
        private var pendingStart = -(WINDOW / 2 - hop / 2).toLong()
        private var received = 0L
        private var frames = 0

        init {
            // The first window starts before the first sample: zeros.
            pendingSize = (-pendingStart).toInt().coerceAtLeast(0)
            pendingStart = minOf(a = pendingStart, b = 0L)
        }

        override fun push(samples: FloatArray, offset: Int, length: Int) {
            append(samples = samples, offset = offset, length = length)
            received += length
            analyzeReady()
        }

        override fun finish(): ActivitySignal {
            val total = (received / hop).toInt()
            if (total > 0) {
                // Zeros after the last sample complete the last frame's window.
                val missing = windowStart(total - 1) + WINDOW - (pendingStart + pendingSize)
                if (missing > 0) append(samples = FloatArray(missing.toInt()), offset = 0, length = missing.toInt())
                analyzeReady()
            }
            val bands = Array(BAND_COUNT) { features[it].toArray(total) }
            val perFrame = ModulationScoring.activity(bands = bands, total = features[BAND_COUNT].toArray(total))
            return ActivitySignal(upsample(perFrame))
        }

        private fun append(samples: FloatArray, offset: Int, length: Int) {
            if (pendingSize + length > pending.size) pending = pending.copyOf(maxOf(a = pendingSize + length, b = pending.size * 2))
            samples.copyInto(destination = pending, destinationOffset = pendingSize, startIndex = offset, endIndex = offset + length)
            pendingSize += length
        }

        private fun windowStart(frame: Int): Long = frame.toLong() * hop + hop / 2 - WINDOW / 2

        private fun analyzeReady() {
            while (windowStart(frames) + WINDOW <= pendingStart + pendingSize) {
                analyze((windowStart(frames) - pendingStart).toInt())
                frames++
            }
            val drop = (windowStart(frames) - pendingStart).toInt().coerceIn(minimumValue = 0, maximumValue = pendingSize)
            if (drop > 0) {
                pending.copyInto(destination = pending, destinationOffset = 0, startIndex = drop, endIndex = pendingSize)
                pendingSize -= drop
                pendingStart += drop
            }
        }

        private fun analyze(at: Int) {
            for (k in 0 until WINDOW) {
                re[k] = pending[at + k] * window[k]
                im[k] = 0.0
            }
            fft.forward(re = re, im = im)
            sums.fill(0.0)
            for (bin in 1 until WINDOW / 2) {
                val band = bandOfBin[bin]
                if (band >= 0) sums[band] += re[bin] * re[bin] + im[bin] * im[bin]
            }
            for (b in 0 until BAND_COUNT) features[b].add(log10(sums[b] + ENERGY_EPSILON))
            features[BAND_COUNT].add(log10(sums.sum() + ENERGY_EPSILON))
        }

        // 20 ms frames → 10 ms frames.
        private fun upsample(perFrame: FloatArray): FloatArray {
            val count = (received * ActivitySignal.FRAMES_PER_SECOND / sampleRate).toInt()
            return FloatArray(count) { i ->
                val sample = i.toLong() * sampleRate / ActivitySignal.FRAMES_PER_SECOND
                if (perFrame.isEmpty()) 0f else perFrame[(sample / hop).toInt().coerceAtMost(perFrame.lastIndex)]
            }
        }
    }

    /** Analysis constants. */
    companion object {
        private const val MS_PER_SECOND = 1000
        private const val HOP_MS = 20
        private const val WINDOW = 256
        private val BAND_EDGES_HZ = doubleArrayOf(300.0, 600.0, 1000.0, 1600.0, 2500.0, 4000.0)
        private val BAND_COUNT = BAND_EDGES_HZ.size - 1
        private const val ENERGY_EPSILON = 1e-10

        // Band index of each FFT bin, -1 outside 300–4000 Hz.
        internal fun bandsOfBins(sampleRate: Int): IntArray {
            val binHz = sampleRate.toDouble() / WINDOW
            return IntArray(WINDOW / 2) { bin ->
                val hz = bin * binHz
                if (hz < BAND_EDGES_HZ.first() || hz >= BAND_EDGES_HZ.last()) {
                    -1
                } else {
                    BAND_EDGES_HZ.indexOfLast {
                        it <= hz
                    }
                }
            }
        }
    }
}

/** The whole-episode half of [ModulationVad]: band log energies per frame → activity per frame. */
internal object ModulationScoring {
    private const val DEVIATION_FRAMES = 13
    private const val MODULATION_FRAMES = 25
    private const val FLOOR_FRAMES = 150
    private const val GATE_WIDTH = 0.5
    private const val MODULATION_EPSILON = 1e-9
    private const val MIN_SPREAD = 1e-6

    /** Activity 0..1 per frame from per-band log energies [bands] and the whole band's [total]. */
    fun activity(bands: Array<DoubleArray>, total: DoubleArray): FloatArray {
        val frames = total.size
        val modulation = DoubleArray(frames)
        for (band in bands) {
            val average = SignalWindows.movingAverage(values = band, width = DEVIATION_FRAMES)
            val deviation = DoubleArray(frames) { (band[it] - average[it]) * (band[it] - average[it]) }
            val smoothed = SignalWindows.movingAverage(values = deviation, width = MODULATION_FRAMES)
            for (t in 0 until frames) modulation[t] += smoothed[t]
        }
        val floor =
            SignalWindows.movingAverage(
                values = SignalWindows.slidingMin(values = total, width = FLOOR_FRAMES),
                width = FLOOR_FRAMES,
            )
        val logModulation = DoubleArray(frames) { ln(modulation[it] + MODULATION_EPSILON) }
        val center = SignalWindows.median(logModulation)
        val spread = SignalWindows.standardDeviation(logModulation).coerceAtLeast(MIN_SPREAD)
        return FloatArray(frames) { t ->
            val probability = 1.0 / (1.0 + exp(-(logModulation[t] - center) / spread))
            val gate = ((total[t] - floor[t]) / GATE_WIDTH).coerceIn(minimumValue = 0.0, maximumValue = 1.0)
            (probability * gate).toFloat()
        }
    }
}
