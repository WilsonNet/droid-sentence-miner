package io.github.wilsonnet.droidsentenceminer.manga

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PageStripsTest {
    @Test
    fun `a tall image is cut in the calm rows nearest an even split`() {
        val busyness = IntArray(100) { 50 }
        busyness[30] = 0
        busyness[70] = 0
        assertEquals(listOf(0, 3000, 7000, 10_000), PageStrips.cuts(busyness = busyness, height = 10_000, target = 3400))
    }

    @Test
    fun `equally calm rows cut evenly`() {
        assertEquals(listOf(0, 2000, 4000), PageStrips.cuts(busyness = IntArray(40), height = 4000, target = 2000))
    }

    @Test
    fun `strips are told from whole pages by name`() {
        assertTrue(PageStrips.isStrip("ep1/01.jpg#strip=0-1840"))
        assertFalse(PageStrips.isStrip("ep1/01.jpg"))
    }
}
