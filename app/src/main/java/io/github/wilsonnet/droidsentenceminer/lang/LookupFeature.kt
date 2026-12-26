package io.github.wilsonnet.droidsentenceminer.lang

/**
 * Optional behaviors of the lookup engine (`dict/TermLookup`, implemented in `dict/LookupSteps`).
 * Scanning and deinflection are already per language ([LanguageModule.candidateLengths],
 * [LanguageModule.deinflect]); these are the engine steps around them that only make sense for some
 * languages or dictionaries. A language lists the ones it wants in [LanguageModule.lookupFeatures].
 *
 * Adding one: a value here, its implementation in `LookupSteps` (a post-lookup `LookupStep`
 * step or a scan/rank switch in `TermLookup`), then opt in from the languages that need it.
 */
enum class LookupFeature {
    /**
     * Replace "form of" entries — a glossary that is only `["lemma", ["inflection"]]`, as Wiktionary
     * (wty) dictionaries list conjugated forms — by the lemma's own entry with that inflection,
     * following chains two levels (allées → allé → aller). Yomitan's behavior.
     */
    FORM_OF_ENTRIES,

    /**
     * Keep rows that share headword, reading, tags and sequence apart when their glossaries differ:
     * wty numbers every row 0, so homographs (suis: être / suivre) would collapse into one.
     */
    SEPARATE_HOMOGRAPHS,

    /**
     * While scanning a line, skip one-character kana matches that are only particles, copulas or
     * auxiliaries (Japanese: full dictionaries otherwise turn every は and の into a word).
     */
    SKIP_GRAMMAR_NOISE,

    /** Look up the kanji of the word in kanji dictionaries (KANJIDIC) for the popup. */
    KANJI_INFO,

    /**
     * Join a verb with a particle its sentence moved to the end of the clause
     * ([LanguageModule.clauseForms]: German "Ich stehe früh auf" → aufstehen), listed first.
     */
    SEPARABLE_VERBS,

    /**
     * A word no dictionary lists is split into parts it does list ([LanguageModule.compoundSplits]:
     * German "Fensterputzmittel" → Fenster + Putzmittel), the head (last part) first.
     */
    SPLIT_COMPOUNDS,

    /**
     * Rows listed under a word's Hanja (價格, reading 가격) become the Hangul headword with the Hanja
     * beside it, so homographs with different Hanja (사과 沙果 / 謝過) are separate entries.
     */
    HANJA_HEADWORDS,

    /**
     * Follow "form of" entries only when nothing else was found, and leave them out otherwise. For a
     * language whose own rules undo every ending, Wiktionary's pointers add dialect and Hanja spellings.
     */
    FORM_OF_FALLBACK,

    /**
     * Rank a common word above a rare exact match: with particles glued to nouns, 배가 is far more often
     * 배 (stomach) + 가 than 배가 (doubling). An exact match still wins over one up to ten times as common.
     */
    FREQUENCY_FIRST,
    ;

    /** Default selections. */
    companion object {
        /** What a language built on Wiktionary (wty) dictionaries wants: English, German, French. */
        val WIKTIONARY: Set<LookupFeature> = setOf(FORM_OF_ENTRIES, SEPARATE_HOMOGRAPHS)
    }
}
