package io.github.wilsonnet.droidsentenceminer.video.sync

import io.github.wilsonnet.droidsentenceminer.lang.LanguageModule
import io.github.wilsonnet.droidsentenceminer.lang.Languages
import io.github.wilsonnet.droidsentenceminer.video.subs.SubtitleCue
import io.github.wilsonnet.droidsentenceminer.video.subs.SubtitleText
import kotlin.math.roundToInt

/**
 * Automatic subtitle synchronization, to the media's speech or to a reference track.
 *
 * 1. Global: FFT cross-correlation of the zero-mean target activity against the line spans, for each
 *    framerate ratio in [SyncOptions.fpsRatios]; the best ratio and its peak-to-sidelobe ratio
 *    (confidence) win.
 * 2. Split: lines grouped at pauses into blocks; dynamic programming picks one offset per block
 *    (coarse grid over the whole window, then 10 ms steps around the coarse answer and the global
 *    peaks), paying [SyncOptions.splitPenalty] per change (less at CM-length pauses) and never letting
 *    a block start before the previous one ends.
 *
 * Music, sound-effect and sign lines ([SubtitleText.isNonSpeech]) aren't scored; they move with
 * their neighbours. Pure Kotlin; a 24-minute episode takes well under a second.
 */
object SubtitleSync {
    /** Below this [SyncResult.confidence] the result is a guess: ask before applying it. */
    const val LOW_CONFIDENCE = 0.4

    private const val COARSE_STEP_FRAMES = 5
    private const val REFINE_EDGE_MS = 300L
    private const val FINE_RADIUS_FRAMES = 12

    // A non-1 framerate ratio must beat ratio 1 by this share, or it's noise.
    private const val RATIO_MARGIN = 0.03

    // Peak-to-sidelobe ratios mapped to confidence 0 and 1 (measured: a correct ep24 fit is ~14–20,
    // shuffled lines stay under 5).
    private const val PSR_FLOOR = 5.0
    private const val PSR_CEILING = 12.0

    /** [cues] synced to [speech], the media's voice activity (`video.media.SpeechDetector`). */
    fun toAudio(
        cues: List<SubtitleCue>,
        speech: ActivitySignal,
        options: SyncOptions = SyncOptions(),
        language: LanguageModule = Languages.current,
    ): SyncResult =
        align(cues = cues, target = speech.values, options = options, method = SyncMethod.AUDIO, language = language)

    /** [cues] synced to [reference], a correctly timed track of the same media (any language). */
    fun toReference(
        cues: List<SubtitleCue>,
        reference: List<SubtitleCue>,
        options: SyncOptions = SyncOptions(),
        language: LanguageModule = Languages.current,
    ): SyncResult {
        val target = activityOf(cues = reference, language = language)
        return align(cues = cues, target = target.values, options = options, method = SyncMethod.REFERENCE, language = language)
    }

    /** The frames where [cues] show speech lines: 1 inside a line, 0 elsewhere (non-speech lines left out). */
    fun activityOf(cues: List<SubtitleCue>, language: LanguageModule = Languages.current): ActivitySignal {
        val spoken = cues.filterNot { SubtitleText.isNonSpeech(cue = it, language = language) }
        val length = ((spoken.maxOfOrNull { it.endMs } ?: 0L) / ActivitySignal.FRAME_MS).toInt() + 1
        val values = FloatArray(length)
        for (cue in spoken) {
            val start = (cue.startMs / ActivitySignal.FRAME_MS).toInt().coerceIn(minimumValue = 0, maximumValue = length)
            val end = (cue.endMs / ActivitySignal.FRAME_MS).toInt().coerceIn(minimumValue = 0, maximumValue = length)
            for (t in start until end) values[t] = 1f
        }
        return ActivitySignal(values)
    }

    private fun align(
        cues: List<SubtitleCue>,
        target: FloatArray,
        options: SyncOptions,
        method: SyncMethod,
        language: LanguageModule,
    ): SyncResult {
        val scored = cues.indices.filterNot { SubtitleText.isNonSpeech(cue = cues[it], language = language) }
        val isEmpty = scored.isEmpty() || target.isEmpty()
        return if (isEmpty) {
            SyncResult(cues = cues, segments = whole(cues), fpsRatio = 1.0, confidence = 0.0, method = method)
        } else {
            alignScored(cues = cues, scored = scored, target = target, options = options, method = method)
        }
    }

    private fun alignScored(
        cues: List<SubtitleCue>,
        scored: List<Int>,
        target: FloatArray,
        options: SyncOptions,
        method: SyncMethod,
    ): SyncResult {
        val maxOffset = (options.maxOffsetMs / ActivitySignal.FRAME_MS).toInt()
        val ratios = options.fpsRatios.ifEmpty { listOf(1.0) }
        val head = (options.spanHeadMs / ActivitySignal.FRAME_MS).toInt()
        val spansByRatio = ratios.map { spansOf(cues = cues, scored = scored, ratio = it, headFrames = head) }
        val global =
            GlobalAligner(
                target = target,
                maxOffsetFrames = maxOffset,
                maxSpanExtent =
                spansByRatio.maxOf {
                    it.extent
                },
            )
        val fits = ratios.indices.map { global.fit(spans = spansByRatio[it], ratio = ratios[it]) }
        val chosen = chooseRatio(fits)
        val fit = fits[chosen]
        val spans = spansByRatio[chosen]
        val blocks = SplitAligner.blocksOf(spans = spans, gapFrames = (options.blockGapMs / ActivitySignal.FRAME_MS).toInt())
        val blockOffsets =
            if (options.areSplitsAllowed && blocks.size > 1) {
                splitOffsets(target = target, spans = spans, blocks = blocks, fit = fit, options = options)
            } else {
                IntArray(blocks.size) { fit.best.offsetFrames }
            }
        val segments = segmentsOf(cues = cues, scored = scored, blocks = blocks, offsets = blockOffsets)
        val confidence = ((fit.sidelobeRatio - PSR_FLOOR) / (PSR_CEILING - PSR_FLOOR)).coerceIn(minimumValue = 0.0, maximumValue = 1.0)
        val shifted = SubtitleTiming.apply(cues = cues, segments = segments, ratio = fit.ratio)
        val refined =
            if (options.refineRadiusMs > 0) {
                LineRefiner(
                    target = target,
                    radiusMs = options.refineRadiusMs,
                    edgeMs = REFINE_EDGE_MS,
                    minContrast = options.refineMinContrast,
                ).refine(cues = shifted, scored = scored.toSet())
            } else {
                shifted
            }
        return SyncResult(
            cues = refined,
            segments = segments,
            fpsRatio = fit.ratio,
            confidence = confidence,
            method = method,
        )
    }

    private fun chooseRatio(fits: List<GlobalFit>): Int {
        val unit = fits.indexOfFirst { it.ratio == 1.0 }
        val best = fits.indices.maxBy { fits[it].best.score }
        val isClearlyBetter = unit < 0 || fits[best].best.score > fits[unit].best.score * (1 + RATIO_MARGIN)
        return if (isClearlyBetter) best else unit
    }

    private fun spansOf(cues: List<SubtitleCue>, scored: List<Int>, ratio: Double, headFrames: Int): Spans {
        val frame = ActivitySignal.FRAME_MS.toDouble()
        val starts = IntArray(scored.size) { (cues[scored[it]].startMs * ratio / frame).roundToInt() }
        val ends =
            IntArray(scored.size) { i ->
                val end = (cues[scored[i]].endMs * ratio / frame).roundToInt()
                if (headFrames > 0) minOf(a = end, b = starts[i] + headFrames) else end
            }
        return Spans(starts = starts, ends = ends)
    }

    private fun splitOffsets(
        target: FloatArray,
        spans: Spans,
        blocks: List<Block>,
        fit: GlobalFit,
        options: SyncOptions,
    ): IntArray {
        val aligner = SplitAligner(target = target, spans = spans, blocks = blocks)
        val basePenalty = options.splitPenalty * ActivitySignal.FRAMES_PER_SECOND * aligner.matchedFrameScore
        val cheapGap = options.cheapSplitGapMs / ActivitySignal.FRAME_MS
        val penalties =
            DoubleArray(blocks.size) { b ->
                val gap = if (b == 0) 0 else blocks[b].startFrame - blocks[b - 1].endFrame
                if (gap >= cheapGap) basePenalty * options.cheapSplitFactor else basePenalty
            }
        val maxOffset = (options.maxOffsetMs / ActivitySignal.FRAME_MS).toInt()
        val coarse = IntArray(2 * maxOffset / COARSE_STEP_FRAMES + 1) { -maxOffset + it * COARSE_STEP_FRAMES }
        val rough = aligner.solve(candidates = coarse, penalties = penalties).first
        val centers = rough.toList() + fit.peaks.map { it.offsetFrames }
        val fine = sortedSetOf<Int>()
        for (center in centers) {
            for (offset in center - FINE_RADIUS_FRAMES..center + FINE_RADIUS_FRAMES) if (offset in -maxOffset..maxOffset) fine += offset
        }
        return aligner.solve(candidates = fine.toIntArray(), penalties = penalties).first
    }

    // Block offsets → cue index ranges over all cues: an unscored line between two blocks joins the
    // nearer one, so ranges stay contiguous.
    private fun segmentsOf(
        cues: List<SubtitleCue>,
        scored: List<Int>,
        blocks: List<Block>,
        offsets: IntArray,
    ): List<OffsetSegment> {
        val segments = ArrayList<OffsetSegment>()
        var from = 0
        for (b in blocks.indices) {
            val isLast = b == blocks.lastIndex
            val to =
                if (isLast) {
                    cues.lastIndex
                } else {
                    val lastScored = scored[blocks[b].lastCue]
                    val nextScored = scored[blocks[b + 1].firstCue]
                    val middle = (cues[lastScored].endMs + cues[nextScored].startMs) / 2
                    (lastScored + 1 until nextScored).lastOrNull { cues[it].startMs < middle } ?: lastScored
                }
            val offsetMs = offsets[b].toLong() * ActivitySignal.FRAME_MS
            val previous = segments.lastOrNull()
            if (previous != null && previous.offsetMs == offsetMs) {
                segments[segments.lastIndex] = previous.copy(toCueIndex = to)
            } else {
                segments += OffsetSegment(fromCueIndex = from, toCueIndex = to, offsetMs = offsetMs)
            }
            from = to + 1
        }
        return segments
    }

    private fun whole(cues: List<SubtitleCue>): List<OffsetSegment> =
        if (cues.isEmpty()) emptyList() else listOf(OffsetSegment(fromCueIndex = 0, toCueIndex = cues.lastIndex, offsetMs = 0L))
}
