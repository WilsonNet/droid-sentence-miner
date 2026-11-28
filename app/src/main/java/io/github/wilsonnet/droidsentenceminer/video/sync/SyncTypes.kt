package io.github.wilsonnet.droidsentenceminer.video.sync

import io.github.wilsonnet.droidsentenceminer.video.subs.SubtitleCue

/**
 * Activity per [FRAME_MS] frame, 0 (silence / no line) to 1 (speech / a line on screen): the speech
 * detector's output for audio sync, a reference track's cue spans for reference sync.
 *
 * @property values one value per frame; frame i covers `[i, i + 1) × FRAME_MS`.
 */
class ActivitySignal(val values: FloatArray) {
    /** Length of the signal in milliseconds. */
    val durationMs: Long get() = values.size.toLong() * FRAME_MS

    /** Frame constants. */
    companion object {
        /** Milliseconds per frame (100 Hz). */
        const val FRAME_MS = 10

        /** Frames per second. */
        const val FRAMES_PER_SECOND = 1000 / FRAME_MS
    }
}

/** How a [SyncResult] was computed. */
enum class SyncMethod {
    /** Against the media's speech (voice activity). */
    AUDIO,

    /** Against another, correctly timed subtitle track. */
    REFERENCE,
}

/**
 * One stretch of cues moved by the same amount.
 *
 * @property fromCueIndex first cue of the stretch (index into the input cue list, inclusive).
 * @property toCueIndex last cue of the stretch (inclusive).
 * @property offsetMs milliseconds added to the stretch's (framerate-scaled) times.
 */
data class OffsetSegment(val fromCueIndex: Int, val toCueIndex: Int, val offsetMs: Long)

/**
 * A synchronized track.
 *
 * @property cues the input cues retimed, same order and count as the input.
 * @property segments the offsets applied, in cue order, covering every cue.
 * @property fpsRatio the framerate correction applied before the offsets (times are multiplied by it).
 * @property confidence 0..1: how clearly the best alignment beats the others (peak-to-sidelobe ratio of
 *   the global correlation). Below [SubtitleSync.LOW_CONFIDENCE] the caller should ask before applying.
 * @property method what the cues were synced against.
 */
data class SyncResult(
    val cues: List<SubtitleCue>,
    val segments: List<OffsetSegment>,
    val fpsRatio: Double,
    val confidence: Double,
    val method: SyncMethod,
)

/**
 * Tuning of [SubtitleSync]. Defaults are the measured best on broadcast captions
 * (tools/sub-sync-eval/README.md).
 *
 * @property maxOffsetMs largest shift searched either way.
 * @property fpsRatios framerate corrections tried (1 = none).
 * @property areSplitsAllowed false for one global offset only.
 * @property blockGapMs a pause longer than this between lines may take a new offset.
 * @property splitPenalty cost of a new offset, in seconds of perfectly matching speech it must win back.
 * @property cheapSplitGapMs pauses at least this long (CM breaks, eyecatches) split at [cheapSplitFactor] of the cost.
 * @property cheapSplitFactor share of [splitPenalty] paid at a long pause.
 * @property spanHeadMs only the first this-many ms of each line are matched (0 = whole line): captions
 *   linger after the speech ends, and matching their whole span pulls them early.
 * @property refineRadiusMs per-line onset snapping range (0 = off), see [refineMinContrast].
 * @property refineMinContrast a line start moves only to an edge where the activity rises by at least this.
 */
data class SyncOptions(
    val maxOffsetMs: Long = DEFAULT_MAX_OFFSET_MS,
    val fpsRatios: List<Double> = DEFAULT_FPS_RATIOS,
    val areSplitsAllowed: Boolean = true,
    val blockGapMs: Long = DEFAULT_BLOCK_GAP_MS,
    val splitPenalty: Double = DEFAULT_SPLIT_PENALTY,
    val cheapSplitGapMs: Long = DEFAULT_CHEAP_SPLIT_GAP_MS,
    val cheapSplitFactor: Double = DEFAULT_CHEAP_SPLIT_FACTOR,
    val spanHeadMs: Long = DEFAULT_SPAN_HEAD_MS,
    val refineRadiusMs: Long = 0L,
    val refineMinContrast: Double = DEFAULT_REFINE_MIN_CONTRAST,
) {
    /** Defaults. */
    companion object {
        /** ±5 minutes: covers a full CM break or a missing intro. */
        const val DEFAULT_MAX_OFFSET_MS = 300_000L

        /** See [SyncOptions.blockGapMs]. */
        const val DEFAULT_BLOCK_GAP_MS = 2_000L

        /** See [SyncOptions.splitPenalty]. */
        const val DEFAULT_SPLIT_PENALTY = 8.0

        /** See [SyncOptions.cheapSplitGapMs]. */
        const val DEFAULT_CHEAP_SPLIT_GAP_MS = 5_000L

        /** See [SyncOptions.refineMinContrast]. */
        const val DEFAULT_REFINE_MIN_CONTRAST = 0.3

        /** See [SyncOptions.spanHeadMs]. */
        const val DEFAULT_SPAN_HEAD_MS = 2_000L

        /** See [SyncOptions.cheapSplitFactor]. */
        const val DEFAULT_CHEAP_SPLIT_FACTOR = 0.6

        private const val FILM = 24_000.0 / 1_001.0
        private const val PAL = 25.0
        private const val CINEMA = 24.0

        /** 1, 24/23.976, 25/23.976, 25/24 and their inverses. */
        val DEFAULT_FPS_RATIOS: List<Double> =
            listOf(1.0, CINEMA / FILM, FILM / CINEMA, PAL / FILM, FILM / PAL, PAL / CINEMA, CINEMA / PAL)
    }
}
