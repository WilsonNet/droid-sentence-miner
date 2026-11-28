package io.github.wilsonnet.droidsentenceminer.manga

import io.github.wilsonnet.droidsentenceminer.lang.LanguageModule
import io.github.wilsonnet.droidsentenceminer.lang.Languages

/**
 * Tells drawn sound effects (ドドド, ガシャ) from dialogue, so the reader can hide them.
 *
 * mokuro has no filter: its text detector rarely proposes stylized lettering. The on-device engine
 * reads every line PP-OCRv6_manga finds on the page, and the bubble detector's text regions
 * (speech and narration) only decide the grouping — so the lines that no region holds are the
 * sound effects. On the eval pages those were 23 of the 28 noise blocks and none of the 99
 * dialogue bubbles. Kanji keep a block as text: sound effects are written in kana, while a sign or
 * narration the detector missed usually has kanji. Blocks are flagged, never dropped: a wrong
 * guess is one tap away from coming back ("Show as text" in the box editor).
 */
object MangaSoundEffects {
    /** True when a block of [text] whose lines lie outside every text region reads as a sound effect. */
    fun isLikely(text: String, isOutsideRegions: Boolean, language: LanguageModule): Boolean {
        val hasScript = text.any { language.isTargetChar(it) }
        val hasKanji = text.any { language.isIdeograph(it) }
        return isOutsideRegions && !language.usesSpaces && hasScript && !hasKanji
    }

    /** [MangaOcrEngine.buildOrderedBlocks] for region-grouped lines, flagging likely sound effects. */
    fun buildBlocks(
        groups: List<MangaRegionGrouping.LineGroup>,
        language: LanguageModule = Languages.current,
    ): List<MangaBlock> {
        val blocks =
            groups.mapNotNull { group ->
                val block = MangaOcrEngine.buildOrderedBlocks(groups = listOf(group.lines), language = language).firstOrNull()
                val isEffect = block != null && isLikely(text = block.text, isOutsideRegions = group.isOutsideRegions, language = language)
                block?.copy(isSoundEffect = isEffect)
            }
        return blocks
    }
}
