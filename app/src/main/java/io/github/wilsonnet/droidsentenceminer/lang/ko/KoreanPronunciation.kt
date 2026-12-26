package io.github.wilsonnet.droidsentenceminer.lang.ko

/**
 * How a word is said, spelled in Hangul the way Korean dictionaries do (국물 → 궁물, 같이 → 가치):
 * the Standard Pronunciation rules that follow from the spelling — liaison, ㅎ merging, tensing,
 * assimilation, final neutralization. What depends on the word (갈등 [갈뜽], vowel length) needs a
 * pronunciation dictionary; this fills in for words and inflected forms it doesn't list.
 */
internal object KoreanPronunciation {
    private const val SILENT = 'ㅇ'
    private const val NONE = HangulJamo.NO_FINAL
    private val PALATALIZED = mapOf('ㄷ' to 'ㅈ', 'ㅌ' to 'ㅊ')
    private val ASPIRATED = mapOf('ㄱ' to 'ㅋ', 'ㄷ' to 'ㅌ', 'ㅂ' to 'ㅍ', 'ㅈ' to 'ㅊ')
    private val TENSED = mapOf('ㄱ' to 'ㄲ', 'ㄷ' to 'ㄸ', 'ㅂ' to 'ㅃ', 'ㅅ' to 'ㅆ', 'ㅈ' to 'ㅉ')
    private val NASALIZED = mapOf('ㄱ' to 'ㅇ', 'ㄷ' to 'ㄴ', 'ㅂ' to 'ㅁ')
    private val PLAIN_VOWEL = mapOf('ㅕ' to 'ㅓ', 'ㅑ' to 'ㅏ', 'ㅛ' to 'ㅗ', 'ㅠ' to 'ㅜ', 'ㅖ' to 'ㅔ', 'ㅒ' to 'ㅐ')

    // Final clusters: what stays and what moves on to a following vowel.
    private val CLUSTERS =
        mapOf(
            'ㄳ' to "ㄱㅅ", 'ㄵ' to "ㄴㅈ", 'ㄶ' to "ㄴㅎ", 'ㄺ' to "ㄹㄱ", 'ㄻ' to "ㄹㅁ", 'ㄼ' to "ㄹㅂ", 'ㄽ' to "ㄹㅅ",
            'ㄾ' to "ㄹㅌ", 'ㄿ' to "ㄹㅍ", 'ㅀ' to "ㄹㅎ", 'ㅄ' to "ㅂㅅ",
        )

    // The seven sounds a final can have.
    private val NEUTRALIZED =
        mapOf(
            'ㄲ' to 'ㄱ', 'ㅋ' to 'ㄱ', 'ㄳ' to 'ㄱ', 'ㄺ' to 'ㄱ', 'ㅅ' to 'ㄷ', 'ㅆ' to 'ㄷ', 'ㅈ' to 'ㄷ', 'ㅊ' to 'ㄷ', 'ㅌ' to 'ㄷ',
            'ㅎ' to 'ㄷ', 'ㅍ' to 'ㅂ', 'ㅄ' to 'ㅂ', 'ㄿ' to 'ㅂ', 'ㄵ' to 'ㄴ', 'ㄶ' to 'ㄴ', 'ㄼ' to 'ㄹ', 'ㄽ' to 'ㄹ', 'ㄾ' to 'ㄹ',
            'ㅀ' to 'ㄹ', 'ㄻ' to 'ㅁ',
        )

    // Finals that tense the next consonant though they end up as a sonorant (앉다 [안따], 넓다 [널따]).
    private const val TENSING_CLUSTERS = "ㄵㄼㄾ"
    private const val STOPS = "ㄱㄷㅂ"

    private class Syllable(var initial: Char, var vowel: Char, var final: Char) {
        fun write(): Char = HangulJamo.syllable(initial = initial, vowel = vowel, final = final)
    }

    /**
     * [word] as pronounced; characters other than syllables stay. A verb's dictionary form
     * ([isDictionaryForm]) tenses 다 after ㄴ and ㅁ too (신다 [신따], unlike 간다).
     */
    fun pronounce(word: String, isDictionaryForm: Boolean = false): String {
        val syllables = word.map(::syllableOf)
        val pairs =
            syllables.zipWithNext().mapNotNull { (left, right) ->
                if (left == null || right == null) null else left to right
            }
        if (isDictionaryForm && word.endsWith("다")) {
            pairs.lastOrNull()?.let { (stem, ending) ->
                tenseStem(stem = stem, ending = ending)
            }
        }
        pairs.forEach { (left, right) -> connect(left = left, right = right) }
        syllables.filterNotNull().forEach(::settle)
        pairs.forEach { (left, right) -> assimilate(left = left, right = right) }
        val said = syllables.mapIndexed { index, syllable -> syllable?.write() ?: word[index] }
        return said.joinToString("")
    }

    private fun syllableOf(c: Char): Syllable? {
        val parts = if (HangulJamo.isSyllable(c)) HangulJamo.parts(c) else null
        return parts?.let { (initial, vowel, final) -> Syllable(initial = initial, vowel = vowel, final = final) }
    }

    private fun tenseStem(stem: Syllable, ending: Syllable) {
        if (stem.final in "ㄴㅁㄻ") ending.initial = 'ㄸ'
    }

    // Consonants meeting across a syllable border, before finals are neutralized.
    private fun connect(left: Syllable, right: Syllable) {
        val base = CLUSTERS[left.final]?.first() ?: NONE
        val moving = CLUSTERS[left.final]?.last() ?: left.final
        when {
            left.final == NONE -> {
                // Nothing to connect.
            }

            moving == 'ㅎ' -> {
                afterHieut(left = left, right = right, base = base)
            }

            right.initial == 'ㅎ' -> {
                beforeHieut(left = left, right = right, base = base, moving = moving)
            }

            right.initial == SILENT -> {
                link(left = left, right = right, base = base, moving = moving)
            }

            else -> {
                tense(left = left, right = right)
            }
        }
    }

    // 좋고 [조코], 좋소 [조쏘], 놓는 [논는], 많아 [마나].
    private fun afterHieut(left: Syllable, right: Syllable, base: Char) {
        val merged = if (right.initial == 'ㅅ') 'ㅆ' else ASPIRATED[right.initial]
        when {
            merged != null -> {
                right.initial = merged
                left.final = base
            }

            right.initial == SILENT -> {
                if (base != NONE) right.initial = base
                left.final = NONE
            }

            else -> {
                left.final = if (base == NONE) 'ㄷ' else base
            }
        }
    }

    // 축하 [추카], 맞히다 [마치다], 못하다 [모타다], 닫히다 [다치다].
    private fun beforeHieut(left: Syllable, right: Syllable, base: Char, moving: Char) {
        val stop = if (moving == 'ㅈ') moving else NEUTRALIZED[moving] ?: moving
        val merged = if (stop == 'ㄷ' && right.vowel == 'ㅣ' && moving in PALATALIZED) 'ㅊ' else ASPIRATED[stop]
        if (merged != null) {
            right.initial = merged
            left.final = base
        }
    }

    // 옷이 [오시], 같이 [가치], 없어 [업써]; ㅇ stays a final.
    private fun link(left: Syllable, right: Syllable, base: Char, moving: Char) {
        if (moving == SILENT) return
        val palatalized = if (right.vowel == 'ㅣ' || right.vowel == 'ㅕ') PALATALIZED[moving] else null
        val tensed = if (base != NONE && moving == 'ㅅ') 'ㅆ' else null
        right.initial = palatalized ?: tensed ?: moving
        left.final = base
    }

    // 학교 [학꾜], 앉다 [안따].
    private fun tense(left: Syllable, right: Syllable) {
        val sounded = NEUTRALIZED[left.final] ?: left.final
        val isTensing = left.final in TENSING_CLUSTERS || sounded in STOPS
        val tensed = TENSED[right.initial]
        if (isTensing && tensed != null) {
            val isVerbStem = left.final == 'ㄺ' && right.initial == 'ㄱ'
            if (isVerbStem) left.final = 'ㄹ'
            right.initial = tensed
        }
    }

    // One syllable on its own: a sound-able final, 져 [저], 희 [히].
    private fun settle(syllable: Syllable) {
        syllable.final = NEUTRALIZED[syllable.final] ?: syllable.final
        if (syllable.initial in "ㅈㅉㅊ") syllable.vowel = PLAIN_VOWEL[syllable.vowel] ?: syllable.vowel
        if (syllable.vowel == 'ㅢ' && syllable.initial != SILENT) syllable.vowel = 'ㅣ'
    }

    // 국물 [궁물], 독립 [동닙], 신라 [실라].
    private fun assimilate(left: Syllable, right: Syllable) {
        val border = "${left.final}${right.initial}"
        if (border == "ㄴㄹ" || border == "ㄹㄴ") {
            left.final = 'ㄹ'
            right.initial = 'ㄹ'
        } else {
            if (right.initial == 'ㄹ' && left.final != NONE && left.final != 'ㄹ') right.initial = 'ㄴ'
            if (right.initial == 'ㄴ' || right.initial == 'ㅁ') left.final = NASALIZED[left.final] ?: left.final
        }
    }
}
