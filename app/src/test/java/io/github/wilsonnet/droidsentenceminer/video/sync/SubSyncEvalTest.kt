package io.github.wilsonnet.droidsentenceminer.video.sync

import io.github.wilsonnet.droidsentenceminer.video.subs.SrtWriter
import io.github.wilsonnet.droidsentenceminer.video.subs.SubtitleFiles
import io.github.wilsonnet.droidsentenceminer.video.subs.SubtitleParser
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale

/**
 * Host harness for tools/sub-sync-eval: runs the sync engine over the cases in
 * `$DSM_SYNC_DIR/cases.tsv` and writes one synced .srt per case. Skipped when the variable is unset
 * (CI). Columns: name, input srt, mode (`audio` | `ref`), reference srt or speech file (`.f32`,
 * 100 Hz float32 LE, e.g. Silero) or `-`, output srt. Audio comes from `$DSM_SYNC_DIR/audio.pcm`
 * (16 kHz mono s16le).
 */
class SubSyncEvalTest {
    @Test
    fun `sync every case of the evaluation set`() {
        val dir = System.getenv("DSM_SYNC_DIR")?.let(::File)
        val casesName = System.getenv("DSM_SYNC_CASES") ?: "cases.tsv"
        assumeTrue(dir != null && File(dir, casesName).isFile)
        val root = checkNotNull(dir)
        val speech: ActivitySignal by lazy {
            val samples = readPcm(File(root, "audio.pcm"))
            val start = System.nanoTime()
            val signal = ModulationVad().detect(samples = samples, sampleRate = SAMPLE_RATE)
            File(root, "vad_ms.txt").writeText("${(System.nanoTime() - start) / NANOS_PER_MS}")
            writeSignal(file = File(root, "modvad.f32"), signal = signal)
            signal
        }
        val report = StringBuilder()
        val lines = File(root, casesName).readLines().filter { it.isNotBlank() && !it.startsWith("#") }
        for (line in lines) {
            val columns = line.split('\t')
            val cues = parse(File(columns[1]))
            val extra = columns[3]
            val options = optionsOf(columns.getOrElse(5) { "" })
            val start = System.nanoTime()
            val result =
                when {
                    columns[2] == "ref" -> SubtitleSync.toReference(cues = cues, reference = parse(File(extra)), options = options)
                    extra.endsWith(".f32") -> SubtitleSync.toAudio(cues = cues, speech = readSignal(File(extra)), options = options)
                    else -> SubtitleSync.toAudio(cues = cues, speech = speech, options = options)
                }
            val ms = (System.nanoTime() - start) / NANOS_PER_MS
            File(columns[4]).writeText(SrtWriter.write(result.cues))
            val segments = result.segments.joinToString(" ") { "${it.fromCueIndex}-${it.toCueIndex}:${it.offsetMs}" }
            val ratio = "ratio=" + String.format(Locale.ROOT, "%.5f", result.fpsRatio)
            val confidence = "conf=" + String.format(Locale.ROOT, "%.2f", result.confidence)
            val fields = listOf(columns[0], "${ms}ms", ratio, confidence, segments)
            report.append(fields.joinToString(separator = "\t", postfix = "\n"))
        }
        File(root, casesName.replace(oldValue = ".tsv", newValue = ".report.tsv")).writeText(report.toString())
    }

    private fun optionsOf(spec: String): SyncOptions {
        var options = SyncOptions()
        for (pair in spec.split(',').filter { it.contains('=') }) {
            val (key, value) = pair.split('=')
            options =
                when (key) {
                    "penalty" -> options.copy(splitPenalty = value.toDouble())
                    "splits" -> options.copy(areSplitsAllowed = value == "1")
                    "gap" -> options.copy(blockGapMs = value.toLong())
                    "cheap" -> options.copy(cheapSplitFactor = value.toDouble())
                    "cheapgap" -> options.copy(cheapSplitGapMs = value.toLong())
                    "head" -> options.copy(spanHeadMs = value.toLong())
                    "refine" -> options.copy(refineRadiusMs = value.toLong())
                    "contrast" -> options.copy(refineMinContrast = value.toDouble())
                    else -> options
                }
        }
        return options
    }

    private fun parse(file: File) =
        SubtitleParser.parse(content = SubtitleFiles.decode(file.readBytes()), fileName = file.name).cues

    private fun readPcm(file: File): FloatArray {
        val buffer = ByteBuffer.wrap(file.readBytes()).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
        return FloatArray(buffer.remaining()) { buffer.get(it) / SHORT_SCALE }
    }

    private fun readSignal(file: File): ActivitySignal {
        val buffer = ByteBuffer.wrap(file.readBytes()).order(ByteOrder.LITTLE_ENDIAN).asFloatBuffer()
        return ActivitySignal(FloatArray(buffer.remaining()) { buffer.get(it) })
    }

    private fun writeSignal(file: File, signal: ActivitySignal) {
        val buffer = ByteBuffer.allocate(signal.values.size * Float.SIZE_BYTES).order(ByteOrder.LITTLE_ENDIAN)
        signal.values.forEach { buffer.putFloat(it) }
        file.writeBytes(buffer.array())
    }

    private companion object {
        const val SAMPLE_RATE = 16_000
        const val NANOS_PER_MS = 1_000_000L
        const val SHORT_SCALE = 32_768f
    }
}
