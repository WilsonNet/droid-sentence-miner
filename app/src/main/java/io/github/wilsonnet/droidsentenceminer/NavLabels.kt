package io.github.wilsonnet.droidsentenceminer

import android.content.res.Configuration
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * How the bottom navigation bar shows its labels. Six destinations share a phone's width: at
 * 320 dp or a large font, "Settings" was cut to "Setting" and at 1.3× every label was clipped.
 *
 * @property isAlwaysShown every item shows its label (else only the selected one).
 * @property isTight letter spacing dropped to fit.
 */
internal enum class NavLabelMode(val isAlwaysShown: Boolean, val isTight: Boolean) {
    /** Every label fits as styled. */
    ALL(isAlwaysShown = true, isTight = false),

    /** Every label fits once letter spacing is dropped. */
    TIGHT(isAlwaysShown = true, isTight = true),

    /** Labels don't fit: icons only, the selected item's label overflows into its neighbours' free space. */
    SELECTED(isAlwaysShown = false, isTight = true),
}

/** Fits the navigation bar's labels to its items. */
internal object NavLabels {
    // Material's NavigationBar pads 8 dp at each end and between items; a label keeps 1 dp clear
    // of each side. Without the end padding "Settings" passed the check at 320 dp and was still cut.
    private val BAR_PADDING = 16.dp
    private val ITEM_GAP = 8.dp
    private val LABEL_MARGIN = 2.dp
    private const val RAIL_MIN_WIDTH_DP = 600

    // Six 80 dp rail items plus the status and gesture bars.
    private const val RAIL_MIN_HEIGHT_DP = 540

    /** Whether the side rail replaces the bottom bar: a wide screen tall enough for every item. */
    fun isRail(config: Configuration): Boolean =
        config.screenWidthDp >= RAIL_MIN_WIDTH_DP && config.screenHeightDp >= RAIL_MIN_HEIGHT_DP

    /** The width a label may take in one of [count] items across [barWidth]. */
    fun labelWidth(barWidth: Dp, count: Int): Dp =
        (barWidth - BAR_PADDING - ITEM_GAP * (count - 1)) / count - LABEL_MARGIN

    /**
     * The first mode where every label of [labels] fits [labelWidthPx]; [measure] gives a label's
     * width in px, tight (no letter spacing) or not.
     */
    fun mode(labels: List<String>, labelWidthPx: Float, measure: (String, Boolean) -> Int): NavLabelMode {
        val fits = { isTight: Boolean -> labels.all { measure(it, isTight) <= labelWidthPx } }
        return when {
            fits(false) -> NavLabelMode.ALL
            fits(true) -> NavLabelMode.TIGHT
            else -> NavLabelMode.SELECTED
        }
    }

    /** [base] without letter spacing when [isTight]. */
    fun style(base: TextStyle, isTight: Boolean): TextStyle = if (isTight) base.copy(letterSpacing = 0.sp) else base

    /** Where an overflowing selected label is anchored: edge items grow inwards, so it stays on screen. */
    fun anchor(index: Int, count: Int): Alignment.Horizontal {
        val anchor =
            when (index) {
                0 -> Alignment.Start
                count - 1 -> Alignment.End
                else -> Alignment.CenterHorizontally
            }
        return anchor
    }
}
