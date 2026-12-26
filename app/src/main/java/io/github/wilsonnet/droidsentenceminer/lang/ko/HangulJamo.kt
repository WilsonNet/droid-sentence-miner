package io.github.wilsonnet.droidsentenceminer.lang.ko

/**
 * Hangul as a flat run of compatibility jamo and back (먹어서 ↔ ㅁㅓㄱㅇㅓㅅㅓ), the way hangul.js
 * splits it for Yomitan's rules: compound vowels and final clusters come apart too (봐 → ㅂㅗㅏ,
 * 읽 → ㅇㅣㄹㄱ), so 보 + 아 and 봐 differ only by the silent ㅇ. Other characters pass through.
 */
internal object HangulJamo {
    /** The third part of a syllable without a final consonant. */
    const val NO_FINAL = ' '
    private const val PAIR = 2
    private const val SPLIT_GROWTH = 3
    private const val FIRST_SYLLABLE = '가'
    private const val LAST_SYLLABLE = '힣'
    private const val VOWELS = 21
    private const val FINALS = 28
    private const val INITIAL_JAMO = "ㄱㄲㄴㄷㄸㄹㅁㅂㅃㅅㅆㅇㅈㅉㅊㅋㅌㅍㅎ"
    private const val VOWEL_JAMO = "ㅏㅐㅑㅒㅓㅔㅕㅖㅗㅘㅙㅚㅛㅜㅝㅞㅟㅠㅡㅢㅣ"

    // Index 0 is "no final consonant".
    private const val FINAL_JAMO = " ㄱㄲㄳㄴㄵㄶㄷㄹㄺㄻㄼㄽㄾㄿㅀㅁㅂㅄㅅㅆㅇㅈㅊㅋㅌㅍㅎ"

    private val PARTS =
        mapOf(
            'ㅘ' to "ㅗㅏ", 'ㅙ' to "ㅗㅐ", 'ㅚ' to "ㅗㅣ", 'ㅝ' to "ㅜㅓ", 'ㅞ' to "ㅜㅔ", 'ㅟ' to "ㅜㅣ", 'ㅢ' to "ㅡㅣ",
            'ㄳ' to "ㄱㅅ", 'ㄵ' to "ㄴㅈ", 'ㄶ' to "ㄴㅎ", 'ㄺ' to "ㄹㄱ", 'ㄻ' to "ㄹㅁ", 'ㄼ' to "ㄹㅂ", 'ㄽ' to "ㄹㅅ",
            'ㄾ' to "ㄹㅌ", 'ㄿ' to "ㄹㅍ", 'ㅀ' to "ㄹㅎ", 'ㅄ' to "ㅂㅅ",
        )
    private val WHOLE = PARTS.entries.associate { (whole, parts) -> parts to whole }

    /** A precomposed Hangul syllable (가–힣). */
    fun isSyllable(c: Char): Boolean = c in FIRST_SYLLABLE..LAST_SYLLABLE

    /** A vowel jamo (ㅏ–ㅣ). */
    fun isVowel(c: Char): Boolean = c in 'ㅏ'..'ㅣ'

    /** A consonant jamo (ㄱ–ㅎ). */
    fun isConsonant(c: Char): Boolean = c in 'ㄱ'..'ㅎ'

    /** Initial, vowel and final ([NO_FINAL] when there is none) of [syllable]. */
    fun parts(syllable: Char): Triple<Char, Char, Char> {
        val code = syllable - FIRST_SYLLABLE
        return Triple(
            first = INITIAL_JAMO[code / (VOWELS * FINALS)],
            second = VOWEL_JAMO[code / FINALS % VOWELS],
            third = FINAL_JAMO[code % FINALS],
        )
    }

    /** The syllable of [initial], [vowel] and [final]. */
    fun syllable(initial: Char, vowel: Char, final: Char = NO_FINAL): Char {
        val block = INITIAL_JAMO.indexOf(initial) * VOWELS + VOWEL_JAMO.indexOf(vowel)
        return FIRST_SYLLABLE + block * FINALS + FINAL_JAMO.indexOf(final)
    }

    /** [text] as single jamo. */
    fun split(text: String): String {
        val jamo = StringBuilder(text.length * SPLIT_GROWTH)
        for (c in text) {
            if (isSyllable(c)) {
                val (initial, vowel, final) = parts(c)
                jamo.append(initial).append(PARTS[vowel] ?: vowel)
                if (final != NO_FINAL) jamo.append(PARTS[final] ?: final)
            } else {
                jamo.append(PARTS[c] ?: c)
            }
        }
        return jamo.toString()
    }

    /** [jamo] put back into syllables; jamo that form none stay as they are. */
    fun join(jamo: String): String {
        val text = StringBuilder(jamo.length)
        var i = 0
        while (i < jamo.length) {
            val hasSyllable = isConsonant(jamo[i]) && jamo[i] in INITIAL_JAMO && i + 1 < jamo.length && isVowel(jamo[i + 1])
            if (hasSyllable) {
                val vowelEnd = i + 1 + mergedLength(jamo = jamo, at = i + 1)
                val finalEnd = vowelEnd + finalLength(jamo = jamo, at = vowelEnd)
                val vowel = merged(jamo.substring(startIndex = i + 1, endIndex = vowelEnd))
                val final = jamo.substring(startIndex = vowelEnd, endIndex = finalEnd)
                text.append(syllable(initial = jamo[i], vowel = vowel, final = if (final.isEmpty()) NO_FINAL else merged(final)))
                i = finalEnd
            } else {
                text.append(jamo[i])
                i++
            }
        }
        return text.toString()
    }

    private fun merged(parts: String): Char = WHOLE[parts] ?: parts.first()

    // 2 when the jamo at [at] and the next form one compound (ㅗㅏ → ㅘ, ㄹㄱ → ㄺ), else 1.
    private fun mergedLength(jamo: String, at: Int): Int {
        val isPair = at + 1 < jamo.length && jamo.substring(startIndex = at, endIndex = at + PAIR) in WHOLE
        return if (isPair) PAIR else 1
    }

    // How many consonants from [at] close the syllable: all but the one the next vowel needs.
    private fun finalLength(jamo: String, at: Int): Int {
        var end = at
        while (end < jamo.length && isConsonant(jamo[end])) end++
        val hasNextVowel = end < jamo.length && isVowel(jamo[end])
        val free = end - at - if (hasNextVowel) 1 else 0
        val isClosing = free > 0 && jamo[at] in FINAL_JAMO
        return if (isClosing) minOf(a = free, b = mergedLength(jamo = jamo, at = at)) else 0
    }
}
