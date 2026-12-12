package io.github.wilsonnet.droidsentenceminer.lang.ja

import io.github.wilsonnet.droidsentenceminer.lang.Candidate

/**
 * Kana script variants of a lookup surface, ported from Yomitan's `convertHiraganaToKatakana` text
 * preprocessor: games and manga write native words in katakana for effect (ハナシ for 話, カワイイ),
 * which only a hiragana reading lists, and loanwords in hiragana (てれび). Each variant is deinflected
 * like the original, so ハナシテ still reaches 話す.
 */
object JapaneseKana {
    private const val HIRAGANA_FIRST = 'ぁ'
    private const val HIRAGANA_LAST = 'ゖ'
    private const val KATAKANA_FIRST = 'ァ'
    private const val KATAKANA_LAST = 'ヶ'
    private const val KANA_OFFSET = KATAKANA_FIRST - HIRAGANA_FIRST
    private const val SMALL_KA = 'ヵ'
    private const val SMALL_KE = 'ヶ'
    private const val PROLONGED_MARK = 'ー'

    // Yomitan's VOWEL_TO_KANA_MAPPING: the vowel a kana ends in, for spelling ー out in hiragana.
    private val VOWELS =
        mapOf(
            'a' to "ぁあかがさざただなはばぱまゃやらゎわヵァアカガサザタダナハバパマャヤラヮワヵヷ",
            'i' to "ぃいきぎしじちぢにひびぴみりゐィイキギシジチヂニヒビピミリヰヸ",
            'u' to "ぅうくぐすずっつづぬふぶぷむゅゆるゥウクグスズッツヅヌフブプムュユルヴ",
            'e' to "ぇえけげせぜてでねへべぺめれゑヶェエケゲセゼテデネヘベペメレヱヶヹ",
            'o' to "ぉおこごそぞとどのほぼぽもょよろをォオコゴソゾトドノホボポモョヨロヲヺ",
        )

    // After an o-row kana ー is read う (ソーダ → そうだ), as in Yomitan's getProlongedHiragana.
    private val PROLONGED_HIRAGANA =
        buildMap {
            for ((vowel, kana) in VOWELS) {
                val long =
                    when (vowel) {
                        'a' -> 'あ'
                        'i' -> 'い'
                        'e' -> 'え'
                        else -> 'う'
                    }
                for (c in kana) putIfAbsent(c, long)
            }
            // のノ have no vowel entry in Yomitan's table (its '' row), so ー after them stays.
            remove('の')
            remove('ノ')
        }

    /** [text], then its katakana written in hiragana, then its hiragana written in katakana (duplicates dropped). */
    fun variants(text: String): List<String> = listOf(text, toHiragana(text), toKatakana(text)).distinct()

    /** Katakana in hiragana, ー spelled as the vowel before it (カワイイ → かわいい, ソーダ → そうだ); ヵヶ kept. */
    fun toHiragana(text: String): String {
        val out = StringBuilder(text.length)
        for (c in text) {
            val converted =
                when {
                    c == SMALL_KA || c == SMALL_KE -> c
                    c == PROLONGED_MARK -> out.lastOrNull()?.let { PROLONGED_HIRAGANA[it] } ?: c
                    c in KATAKANA_FIRST..KATAKANA_LAST -> c - KANA_OFFSET
                    else -> c
                }
            out.append(converted)
        }
        return out.toString()
    }

    /** Hiragana in katakana (てれび → テレビ). */
    fun toKatakana(text: String): String {
        val out = StringBuilder(text.length)
        for (c in text) out.append(if (c in HIRAGANA_FIRST..HIRAGANA_LAST) c + KANA_OFFSET else c)
        return out.toString()
    }

    /**
     * Deinflection candidates of [surface] and of its hiragana spelling (ハナシテ → 話す), the original's
     * first, plus its katakana spelling as written (てれび → テレビ): katakana words barely inflect, and
     * deinflecting that variant too doubled the scan's forms for nothing. One per (term, conditions).
     */
    fun deinflectVariants(surface: String): List<Candidate> {
        val hiragana = toHiragana(surface)
        val katakana = toKatakana(surface)
        if (hiragana == surface && katakana == surface) return JapaneseDeinflector.deinflect(surface)
        val out = LinkedHashMap<Pair<String, Long>, Candidate>()

        fun addAll(candidates: List<Candidate>) {
            for (candidate in candidates) out.putIfAbsent(candidate.term to candidate.conditions, candidate)
        }
        addAll(JapaneseDeinflector.deinflect(surface))
        if (hiragana != surface) addAll(JapaneseDeinflector.deinflect(hiragana))
        if (katakana != surface) addAll(listOf(Candidate(term = katakana, conditions = 0L)))
        return out.values.toList()
    }
}
