package io.github.wilsonnet.droidsentenceminer.manga

import io.github.wilsonnet.droidsentenceminer.lang.en.EnglishLanguage
import io.github.wilsonnet.droidsentenceminer.lang.ja.JapaneseLanguage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MangaLetteringTest {
    private fun block(lines: List<String>, isVertical: Boolean = true, fontSize: Float = 30f): MangaBlock {
        val made =
            MangaBlock(
                text = lines.joinToString(separator = ""),
                box = BoundingBoxDto(left = 100, top = 100, right = 200, bottom = 300),
                isVertical = isVertical,
                fontSize = fontSize,
                lines = lines,
            )
        return made
    }

    @Test
    fun `vertical columns run right to left, top aligned`() {
        val layout = MangaLettering.layout(block(listOf("まだ", "死ぬな")))
        val first = layout.cells.first { it.index == 0 }.box
        val second = layout.cells.first { it.index == 2 }.box
        assertTrue("first column is right of the second", first.left > second.left)
        assertEquals(first.top, second.top, 0.01f)
        assertEquals(5, layout.cells.size)
    }

    @Test
    fun `text never grows past the page's own lettering at 100 percent`() {
        val layout = MangaLettering.layout(block(listOf("あ"), fontSize = 20f))
        assertTrue(layout.em <= 20f)
    }

    @Test
    fun `a pair of marks shares one cell`() {
        val layout = MangaLettering.layout(block(listOf("おい!!")))
        val a = layout.cells.first { it.index == 2 }.box
        val b = layout.cells.first { it.index == 3 }.box
        assertEquals(a.top, b.top, 0.01f)
        assertEquals(a.right, b.left, 0.01f)
    }

    @Test
    fun `three marks keep their own cells`() {
        val layout = MangaLettering.layout(block(listOf("あ!!!")))
        val tops = (1..3).map { i -> layout.cells.first { it.index == i }.box }.map { it.top }
        assertEquals(3, tops.distinct().size)
    }

    @Test
    fun `a larger size grows the patch past the bubble`() {
        val normal = MangaLettering.layout(block(listOf("おーし！！", "待ってろよ")), sizePercent = 100)
        val large = MangaLettering.layout(block(listOf("おーし！！", "待ってろよ")), sizePercent = 160)
        assertTrue(large.em > normal.em)
        assertTrue(large.patch.height > normal.patch.height)
    }

    @Test
    fun `relettered glyphs cover every character`() {
        val source = block(listOf("まだ", "死ぬな"))
        val relettered = MangaLettering.relettered(source, MangaLettering.layout(source))
        assertEquals(source.text.length, relettered.glyphs.size)
    }

    @Test
    fun `sound effects are kana outside every text region`() {
        assertTrue(MangaSoundEffects.isLikely(text = "ドドド", isOutsideRegions = true, language = JapaneseLanguage))
        assertFalse(MangaSoundEffects.isLikely(text = "ドドド", isOutsideRegions = false, language = JapaneseLanguage))
    }

    @Test
    fun `kanji keep a block outside the regions as text`() {
        assertFalse(MangaSoundEffects.isLikely(text = "城内中2階", isOutsideRegions = true, language = JapaneseLanguage))
    }

    @Test
    fun `spaced languages never flag sound effects`() {
        assertFalse(MangaSoundEffects.isLikely(text = "BOOM", isOutsideRegions = true, language = EnglishLanguage))
    }
}
