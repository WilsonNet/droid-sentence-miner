package io.github.wilsonnet.droidsentenceminer.ui.screens

/** Spacing between the subtitle and the controls / screen edge. */
internal object VideoControlsMetrics {
    /** Room the bottom control bar takes when visible. */
    const val BOTTOM_BAR_DP = 112

    /** Room the seek bar alone takes on a short (compact) stage, where the centre row moves up. */
    const val COMPACT_BOTTOM_BAR_DP = 64

    /** Stages shorter than this (a phone in portrait) get the compact control layout. */
    const val COMPACT_STAGE_DP = 360

    /** Subtitle distance from the bottom edge with the controls hidden. */
    const val SUBTITLE_MARGIN_DP = 28
}
