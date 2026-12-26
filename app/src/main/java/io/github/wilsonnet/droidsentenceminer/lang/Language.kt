package io.github.wilsonnet.droidsentenceminer.lang

import io.github.wilsonnet.droidsentenceminer.lang.de.GermanLanguage
import io.github.wilsonnet.droidsentenceminer.lang.en.EnglishLanguage
import io.github.wilsonnet.droidsentenceminer.lang.fr.FrenchLanguage
import io.github.wilsonnet.droidsentenceminer.lang.ja.JapaneseLanguage
import io.github.wilsonnet.droidsentenceminer.lang.ko.KoreanLanguage
import io.github.wilsonnet.droidsentenceminer.library.LibraryProfile

/**
 * Everything that differs between study languages, behind one small interface.
 *
 * A module is plain Kotlin (no assets, no native code): the heavy, language-specific parts —
 * dictionaries, OCR models — are downloaded on demand once the user picks the language, so a
 * Japanese learner never stores English data and vice versa. To add a language, implement this
 * interface in `lang/<code>/`, list it in [Languages.ALL], and add its recommended dictionaries
 * to `RecommendedDictionaries` with that language code.
 */
@Suppress("TooManyFunctions") // One hook per language-specific behavior, by design (dsm-language skill).
interface LanguageModule {
    /** ISO 639-1 code; also what Yomitan dictionaries put in `index.json` `sourceLanguage`. */
    val code: String

    /** English name ("Japanese"), used in the UI. */
    val displayName: String

    /** The language's own name ("日本語"), shown beside [displayName] in the picker. */
    val nativeName: String

    /** A short sample used in the picker and empty states. */
    val sample: String

    /** True when words are separated by spaces: scanning starts and ends only at word edges. */
    val usesSpaces: Boolean

    /** Whether the game-trained meikiocr models apply (they only read horizontal Japanese). */
    val supportsMeikiOcr: Boolean

    /**
     * Downloadable data for this language (OCR models), fetched only when the user asks; null when
     * the language needs none. See [LanguagePacks].
     */
    val pack: LanguagePack? get() = null

    /**
     * Lingua Libre's file prefix for this language on Wikimedia Commons (`LL-<Wikidata id> (<ISO 639-3>)`,
     * e.g. `LL-Q1860 (eng)`): a word-audio source after Wiktionary. Null to skip it.
     */
    val linguaLibrePrefix: String? get() = null

    /**
     * Articles Lingua Libre speakers often record with a noun (`LL-Q188 (deu)-<speaker>-der Hund.wav`):
     * such files also count as the bare word, after the ones without an article.
     */
    val linguaLibreArticles: List<String> get() = emptyList()

    /**
     * Preferred regional Wiktionary recordings, best first: the code between language and word in
     * `En-us-word.ogg`; "" is a file without one (`De-Hund.ogg`). Unlisted regions come last.
     */
    val wiktionaryRegions: List<String> get() = listOf("us", "uk")

    /**
     * Anki: true when the card's pronunciation is IPA (an "IPA" field) rather than a reading in
     * another script (Japanese kana, the "Reading" field).
     */
    val hasIpaReading: Boolean get() = true

    /** Anki: whether cards get a pitch accent graph field (Japanese). */
    val hasPitchAccent: Boolean get() = false

    /** Anki: whether nouns have a grammatical gender worth its own card field (German der/die/das). */
    val hasNounGender: Boolean get() = false

    /** Anki: whether words can have a Hanja spelling worth its own card field (Korean 학교 學校). */
    val hasHanja: Boolean get() = false

    /** Whether [pack] is the only on-device reader of this script: the built-in one (Latin, Japanese) can't read it. */
    val isPackRequired: Boolean get() = false

    /**
     * Whether every letter fills its row (Hangul), so rows of one speech bubble nearly touch. Latin
     * rows look farther apart: capitals leave out the space for descenders.
     */
    val hasSquareLetters: Boolean get() = false

    /** This language's word-audio sources, tried in order; no other source is ever queried. */
    val wordAudioSources: List<WordAudioSource> get() = emptyList()

    /**
     * The lookup engine's optional steps this language wants ([LookupFeature]); defaults to what
     * Wiktionary-based languages need.
     */
    val lookupFeatures: Set<LookupFeature> get() = LookupFeature.WIKTIONARY

    /** Lookup behaviors the user may switch off in Settings (on by default), on top of [lookupFeatures]. */
    val lookupOptions: List<LookupOption> get() = emptyList()

    /** The Public Library's sources and level bands for this language; null when it has none yet. */
    val library: LibraryProfile? get() = null

    /** Longest surface, in characters, tried at one position while scanning. */
    val maxTermLength: Int

    /**
     * The article of a noun whose dictionary tags are [definitionTags] (Wiktionary's `masc`/`fem`/
     * `neut`), e.g. "der"; null when the language has none or the tags don't say.
     */
    fun nounArticle(definitionTags: Collection<String>): String? = null

    /** A character of this language's script (OCR filters count these). */
    fun isTargetChar(c: Char): Boolean

    /** A character that may be part of a dictionary headword. */
    fun isLookupable(c: Char): Boolean

    /**
     * Lengths of the surfaces to look up at [position] of [text], shortest first. Japanese tries
     * every length; spaced languages only whole words and multi-word phrases.
     */
    fun candidateLengths(text: String, position: Int, maxLength: Int): IntArray

    /** Dictionary-form candidates for [surface] (the surface itself included). */
    fun deinflect(surface: String): List<Candidate>

    /** A dictionary row's Yomitan `rules` string as this language's condition bits (parsed once per row). */
    fun ruleMask(rules: String): Long

    /** Whether a dictionary row with [ruleMask] fits a deinflection candidate with [conditions]. */
    fun termMatches(conditions: Long, ruleMask: Long): Boolean

    /**
     * A ruby/furigana character: small kana-only rows above bigger text are dropped by OCR
     * post-processing. False for languages without ruby.
     */
    fun isRubyChar(c: Char): Boolean = false

    /** An ideograph (kanji): manga sound effects are written without them. False for alphabets. */
    fun isIdeograph(c: Char): Boolean = false

    /** Scores OCR output as text of this language; higher is better (two-pass refinement). */
    fun textScore(text: String): Double

    /** True when [text] reads as this language (auto OCR drops reads that don't). */
    fun looksLikeText(text: String): Boolean

    /** OCR text normalization (width, punctuation, spacing). */
    fun normalizeOcr(text: String): String

    /** Joins OCR rows / wrapped lines into one sentence. */
    fun joinRows(previous: String, next: String): String

    /**
     * Extra surfaces for [word] that only its [sentence] reveals ([LookupFeature.SEPARABLE_VERBS]):
     * German "stehe" in "Ich stehe früh auf" → "aufstehe". Empty by default.
     */
    fun clauseForms(word: String, sentence: String): List<String> = emptyList()

    /**
     * [word] spelled the way it is said, for languages whose dictionaries give pronunciation in
     * their own script (Korean 국물 → 궁물); null for the others. [isDictionaryForm]: a headword, not
     * a form met in a text.
     */
    fun respell(word: String, isDictionaryForm: Boolean): String? = null

    /**
     * Ways to cut [word] into a modifier and a head for [LookupFeature.SPLIT_COMPOUNDS], most likely
     * first (the longest head first; linking letters such as German -s- dropped). Empty by default.
     */
    fun compoundSplits(word: String): List<Pair<String, String>> = emptyList()
}

/** The registry and the language the user studies. */
object Languages {
    /** Every study language, in picker order. */
    val ALL: List<LanguageModule> =
        listOf(JapaneseLanguage, EnglishLanguage, GermanLanguage, FrenchLanguage, KoreanLanguage)

    const val DEFAULT_CODE = "ja"

    /**
     * The active study language. Set from preferences at startup and on every change
     * (`AppContainer`); pure helpers read it so they need no plumbing.
     */
    @Volatile
    var current: LanguageModule = JapaneseLanguage

    /** Options ([LanguageModule.lookupOptions]) the user turned off; set from preferences by `AppContainer`. */
    @Volatile
    var disabledOptions: Set<LookupFeature> = emptySet()

    /** The study language's engine features: its own plus the options the user didn't turn off. */
    fun activeLookupFeatures(language: LanguageModule = current): Set<LookupFeature> =
        language.lookupFeatures + language.lookupOptions.map { it.feature }.filter { it !in disabledOptions }

    fun byCode(code: String?): LanguageModule = ALL.firstOrNull { it.code == code } ?: JapaneseLanguage

    /** The language a dictionary is for: its `sourceLanguage`, Japanese for dictionaries imported before languages existed. */
    fun codeOfDictionary(sourceLanguage: String?): String =
        sourceLanguage?.lowercase()?.substringBefore('-')?.takeIf { it.isNotBlank() } ?: DEFAULT_CODE
}
