package io.github.wilsonnet.droidsentenceminer.lang.ko

import io.github.wilsonnet.droidsentenceminer.lang.Candidate
import io.github.wilsonnet.droidsentenceminer.lang.LanguageModule
import io.github.wilsonnet.droidsentenceminer.lang.LanguagePack
import io.github.wilsonnet.droidsentenceminer.lang.LookupFeature
import io.github.wilsonnet.droidsentenceminer.lang.WordAudioSource
import io.github.wilsonnet.droidsentenceminer.lang.kit.LatinText
import io.github.wilsonnet.droidsentenceminer.lang.kit.RowJoiner

/**
 * Korean: spaces separate phrases, each a word with its particles and endings glued on, so scanning
 * tries every length ([KoreanScanner]) and deinflection ([KoreanDeinflector]) undoes endings
 * (Yomitan's rules) and strips particles and the copula. Dictionaries are the National Institute of
 * Korean Language's; their Hanja rows become the headword's Hanja ([LookupFeature.HANJA_HEADWORDS]).
 * Pronunciation is respelled in Hangul as Korean dictionaries do ([KoreanPronunciation]).
 */
@Suppress("TooManyFunctions") // LanguageModule's hooks, each one line.
object KoreanLanguage : LanguageModule {
    override val code = "ko"
    override val displayName = "Korean"
    override val nativeName = "한국어"
    override val sample = "한국어로 읽기"
    override val usesSpaces = true
    override val supportsMeikiOcr = false
    override val hasHanja = true
    override val isPackRequired = true
    override val hasSquareLetters = true
    override val library = KOREAN_LIBRARY
    override val maxTermLength = 32
    override val linguaLibrePrefix = "LL-Q9176 (kor)"
    override val wiktionaryRegions = listOf("")
    override val wordAudioSources =
        listOf(WordAudioSource.KOREANCLASS101, WordAudioSource.WIKTIONARY, WordAudioSource.LINGUA_LIBRE)
    override val lookupFeatures =
        setOf(
            LookupFeature.SEPARATE_HOMOGRAPHS,
            LookupFeature.HANJA_HEADWORDS,
            LookupFeature.FORM_OF_FALLBACK,
            LookupFeature.FREQUENCY_FIRST,
        )

    /** PP-OCRv6 has no Hangul: the recognizer is a Korean fine-tune of its small model. */
    @Suppress("MultilineExpressionWrapping") // A property, not a function: the wrapping below is ktlint's own output.
    override val pack =
        LanguagePack(
            language = "ko",
            version = 1,
            name = "Korean OCR models",
            description =
            "PaddleOCR (PP-OCRv5 detector + a Korean PP-OCRv6 recognizer). Needed to read Korean from the screen: " +
                "the built-in reader has no Hangul.",
            url = "https://github.com/WilsonNet/droid-sentence-miner/releases/download/lang-ko-1/dsm-lang-ko-1.zip",
            sha256 = "15993aaeb55ed6f346ddfed90244876116e974d03a8b3151aa5c5ecc95ef8e6b",
            sizeMb = 20.9,
        )

    override fun isTargetChar(c: Char): Boolean = KoreanScanner.isHangul(c)

    /** Hangul, Hanja, and the letters and digits inside words (LG전자, 3월). */
    override fun isLookupable(c: Char): Boolean = c.isLetterOrDigit()

    override fun candidateLengths(text: String, position: Int, maxLength: Int): IntArray =
        KoreanScanner.candidateLengths(text = text, position = position, maxLength = maxLength)

    override fun deinflect(surface: String): List<Candidate> = KoreanDeinflector.deinflect(surface)

    override fun ruleMask(rules: String): Long = KoreanTags.mask(rules)

    /** Rows without a part of speech (adverbs, Wiktionary's nouns) take particles but never verb endings. */
    override fun termMatches(conditions: Long, ruleMask: Long): Boolean =
        KoreanTags.matches(conditions = conditions, mask = ruleMask)

    override fun respell(word: String, isDictionaryForm: Boolean): String =
        KoreanPronunciation.pronounce(word = word, isDictionaryForm = isDictionaryForm)

    override fun textScore(text: String): Double = LatinText.score(text = text, isTarget = KoreanScanner::isHangul)

    override fun looksLikeText(text: String): Boolean = KoreanScanner.looksLikeText(text)

    override fun normalizeOcr(text: String): String = KoreanScanner.normalizeOcr(text)

    override fun joinRows(previous: String, next: String): String =
        RowJoiner.join(previous = previous, next = next) { RowJoiner.Hyphen.KEEP }
}
