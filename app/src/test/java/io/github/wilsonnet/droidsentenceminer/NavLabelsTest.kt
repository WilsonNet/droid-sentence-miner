package io.github.wilsonnet.droidsentenceminer

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Test

class NavLabelsTest {
    private val labels = listOf("Home", "Video", "Settings")

    // Fake measure: 6 px per character, 1 px more per character with letter spacing.
    private fun widthOf(text: String, isTight: Boolean): Int = text.length * if (isTight) 6 else 7

    @Test
    fun `labels that fit are all shown, tightened only when needed`() {
        assertEquals(NavLabelMode.ALL, NavLabels.mode(labels = labels, labelWidthPx = 56f, measure = ::widthOf))
        assertEquals(NavLabelMode.TIGHT, NavLabels.mode(labels = labels, labelWidthPx = 50f, measure = ::widthOf))
        assertEquals(NavLabelMode.SELECTED, NavLabels.mode(labels = labels, labelWidthPx = 40f, measure = ::widthOf))
    }

    @Test
    fun `six items on a 360 dp bar leave each label under 49 dp`() {
        assertEquals(48.67f, NavLabels.labelWidth(barWidth = 360.dp, count = 6).value, 0.01f)
    }
}
