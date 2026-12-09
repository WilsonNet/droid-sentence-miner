package io.github.wilsonnet.droidsentenceminer.ui.screens

/** Spacing between the subtitle and the controls / screen edge. */
internal object VideoControlsMetrics {
    /** Room the bottom control bar takes when visible. */
    const val BOTTOM_BAR_DP = 112

    /** Room the seek bar alone takes on a short (compact) stage, where the centre row moves up. */
    const val COMPACT_BOTTOM_BAR_DP = 64

    /**
     * Stages shorter than this (a phone either way up) get the compact layout: play/pause moves
     * into the dock under the top bar, so the centre play button can't land on the subtitle.
     */
    const val COMPACT_STAGE_DP = 480

    /** Subtitle distance from the bottom edge with the controls hidden. */
    const val SUBTITLE_MARGIN_DP = 28
}
