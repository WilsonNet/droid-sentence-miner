package io.github.wilsonnet.droidsentenceminer.dict

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.concurrent.TimeUnit

// Wiktionary dictionaries built by wty (yomidevs/wiktionary-to-yomitan) on Hugging Face.
private const val WTY = "https://huggingface.co/datasets/daxida/wty-release/resolve/main/latest"
private const val PAIR_DE_EN = "Pair it with Wiktionary German → English for full coverage."
private const val PAIR_FR_EN = "Pair it with Wiktionary French → English for full coverage."

/** Downloadable Yomitan dictionaries offered as one-click installs. */
data class RecommendedDictionary(
    val id: String,
    val name: String,
    val description: String,
    val url: String,
    val approximateSizeMb: Double,
    val kind: Kind = Kind.YOMITAN_ZIP,
    /** Remote Yomitan `index.json` URL for checking whether a newer revision is available. */
    val indexUrl: String? = null,
    /** Study language ([io.github.wilsonnet.droidsentenceminer.lang.LanguageModule.code]) the dictionary is for. */
    val language: String = "ja",
    /** Shown first with a "Recommended" label for its language. */
    val recommended: Boolean = false,
    /** The installed dictionary's exact title, when [name] isn't part of it (wty titles are ids). */
    val installedTitle: String? = null,
) {
    /** Whether an installed dictionary titled [title] is this one. */
    fun matches(title: String): Boolean = installedTitle?.equals(YomitanImporter.baseDictionaryTitle(title), ignoreCase = true)
        ?: title.contains(name, ignoreCase = true)

    enum class Kind {
        YOMITAN_ZIP,

        /** Kanjium `accents.txt` (term, reading, downstep positions), converted to Yomitan pitch metadata. */
        KANJIUM_ACCENTS,
    }
}

/** An available update for an installed dictionary (checked via Yomitan's `indexUrl`). */
data class DictionaryUpdate(
    val dictId: Long,
    val installedTitle: String,
    val installedRevision: String,
    val latestTitle: String,
    val latestRevision: String,
    val downloadUrl: String,
)

object RecommendedDictionaries {
    /** Every one-tap dictionary, all languages; [forLanguage] picks one language's. */
    @Suppress("MultilineExpressionWrapping") // Legacy layout; re-indenting the whole list resurfaces its baselined findings.
    val ALL = listOf(
        RecommendedDictionary(
            id = "jitendex",
            name = "Jitendex",
            description = "Japanese → English. The best free Yomitan dictionary: an enhanced JMdict build with example " +
                "sentences, furigana, usage notes, cross-references, antonyms and clear tags. Free (CC BY-SA 4.0) and " +
                "updated regularly. Recommended.",
            url = "https://github.com/stephenmk/stephenmk.github.io/releases/latest/download/jitendex-yomitan.zip",
            approximateSizeMb = 37.0,
            indexUrl = "https://jitendex.org/static/yomitan.json",
            recommended = true,
        ),
        RecommendedDictionary(
            id = "supaidex",
            name = "Supaidex",
            description = "Japanese → Japanese for learners: a free, open-source (FOSS) monolingual dictionary, AI-generated " +
                "from Jitendex. It rewrites all 211,900 entries in simple Japanese while keeping Jitendex's examples, " +
                "tags, forms, cross-references and attribution. A great way to read definitions in Japanese — pair it " +
                "with Jitendex or another dictionary, since AI definitions can be imprecise.",
            url = "https://wilsonnet.github.io/supaidex/supaidex-full.zip",
            approximateSizeMb = 37.5,
        ),
        RecommendedDictionary(
            id = "jmdict",
            name = "JMdict English",
            description = "Japanese → English. The classic EDRDG JMdict dictionary (over 200,000 entries): definitions, " +
                "readings, parts of speech and forms, rebuilt daily for Yomitan. Plainer than Jitendex; choose " +
                "Jitendex for richer formatting and examples.",
            url = "https://github.com/yomidevs/jmdict-yomitan/releases/latest/download/JMdict_english.zip",
            approximateSizeMb = 15.6,
            // Installed as "JMdict [<date>]": the name ("… English") isn't part of the title.
            installedTitle = "JMdict",
        ),
        RecommendedDictionary(
            id = "kanjidic",
            name = "KANJIDIC English",
            description = "Kanji dictionary for single characters: on/kun readings, English meanings, stroke counts, school " +
                "grades, newspaper frequency ranks and old JLPT levels for 13,108 kanji (EDRDG KANJIDIC2).",
            url = "https://github.com/yomidevs/jmdict-yomitan/releases/latest/download/KANJIDIC_english.zip",
            approximateSizeMb = 0.7,
            // Installed as "KANJIDIC [<date>]": the name ("… English") isn't part of the title.
            installedTitle = "KANJIDIC",
        ),
        RecommendedDictionary(
            id = PITCH_ID,
            name = "Kanjium pitch accents",
            description = "Pitch accent data for 124,137 words from Kanjium (CC BY-SA 4.0), drawn as pitch graphs in the popup " +
                "and written to a card's Graph field (e.g. Anime Cards). Covers standard Tokyo accent; mostly " +
                "compiled in 2022 and earlier.",
            url = "https://raw.githubusercontent.com/mifunetoshiro/kanjium/master/data/source_files/raw/accents.txt",
            approximateSizeMb = 3.2,
            kind = RecommendedDictionary.Kind.KANJIUM_ACCENTS,
        ),
        RecommendedDictionary(
            id = "pixiv-light",
            name = "Pixiv Light",
            description = "Japanese → Japanese encyclopedia of internet culture: short summaries from Pixiv Encyclopedia " +
                "(ピクシブ百科事典) for 700,000+ anime, manga, game, VTuber and slang terms. A lightweight build with " +
                "summaries only (no 概要 or related articles), rebuilt by MarvNC.",
            url = "https://github.com/MarvNC/pixiv-yomitan/releases/download/2026-10-31/PixivLight_2026-10-31.zip",
            approximateSizeMb = 54.0,
            indexUrl = "https://github.com/MarvNC/pixiv-yomitan/releases/latest/download/pixiv_light_index.json",
        ),
        // Frequency lists Yomitan recommends: the popup shows them, cards get Frequency / FreqSort fields.
        RecommendedDictionary(
            id = "jpdb-freq",
            name = "JPDBv2㋕",
            description = "Frequency ranks from jpdb.io's corpus of anime, dramas, light novels, visual novels and web novels. " +
                "JPDB v2.2 covers 99.99% of the corpus up to rank 25,000; ㋕ marks the kana-spelling rank. A strong " +
                "pick for FreqSort.",
            url = "https://github.com/Kuuuube/yomitan-dictionaries/releases/download/yomitan-permalink/JPDB_v2.2_Frequency_Kana.zip",
            approximateSizeMb = 5.7,
            installedTitle = "JPDBv2㋕",
        ),
        RecommendedDictionary(
            id = "jiten-freq",
            name = "Jiten",
            description = "Frequency ranks from jiten.moe's library of 18,000+ anime, manga, dramas, movies, novels, visual " +
                "novels and games. Favours words that appear across many titles; updated as the library grows (CC " +
                "BY-SA 4.0).",
            url = "https://api.jiten.moe/api/frequency-list/download?downloadType=yomitan",
            approximateSizeMb = 7.8,
            indexUrl = "https://api.jiten.moe/api/frequency-list/index",
            // Exact title: "Jiten" is also the start of "Jitendex".
            installedTitle = "Jiten",
        ),
        RecommendedDictionary(
            id = "bccwj-freq",
            name = "BCCWJ",
            description = "Frequency ranks from NINJAL's Balanced Corpus of Contemporary Written Japanese (BCCWJ): books, " +
                "magazines, newspapers, blogs and more (about 100 million words). Combines short-unit and long-unit " +
                "counts for a balanced view of written Japanese.",
            url = "https://github.com/Kuuuube/yomitan-dictionaries/releases/download/yomitan-permalink/BCCWJ_SUW_LUW_combined.zip",
            approximateSizeMb = 17.8,
            installedTitle = "BCCWJ",
        ),
        RecommendedDictionary(
            id = "jmnedict",
            name = "JMnedict",
            description = "Japanese proper-names dictionary from EDRDG: about 740,000 entries covering place names, surnames, " +
                "given names, companies, stations, products and works. Installs below vocabulary dictionaries so " +
                "names never shadow words.",
            url = "https://github.com/yomidevs/jmdict-yomitan/releases/latest/download/JMnedict.zip",
            approximateSizeMb = 10.9,
            indexUrl = "https://github.com/yomidevs/jmdict-yomitan/releases/latest/download/JMnedict.json",
        ),
        // English: Wiktionary via wty (yomidevs/wiktionary-to-yomitan), CC BY-SA, rebuilt from kaikki.org dumps.
        RecommendedDictionary(
            id = "wty-en-en",
            name = "Wiktionary English",
            description = "English → English from Wiktionary via wty: definitions, etymology, examples, idioms, phrasal verbs " +
                "and inflected forms (went → go). The most complete free English dictionary for Yomitan. Recommended.",
            url = "https://huggingface.co/datasets/daxida/wty-release/resolve/main/latest/dict/en/en/wty-en-en.zip?download=true",
            approximateSizeMb = 110.0,
            indexUrl = "https://huggingface.co/datasets/daxida/wty-release/resolve/main/latest/index/wty-en-en-index.json?download=true",
            language = "en",
            recommended = true,
            installedTitle = "wty-en-en",
        ),
        RecommendedDictionary(
            id = "wty-en-en-ipa",
            name = "Wiktionary English IPA",
            description = "UK and US pronunciation (IPA) for English words, from Wiktionary via wty; shown under the headword " +
                "in the popup and written to the card's IPA field.",
            url = "https://huggingface.co/datasets/daxida/wty-release/resolve/main/latest/dict/en/en/wty-en-en-ipa.zip?download=true",
            approximateSizeMb = 2.8,
            indexUrl = "https://huggingface.co/datasets/daxida/wty-release/resolve/main/latest/index/wty-en-en-ipa-index.json?download=true",
            language = "en",
            recommended = true,
            installedTitle = "wty-en-en-ipa",
        ),
        RecommendedDictionary(
            id = "wty-en-pt",
            name = "Wiktionary English → Portuguese",
            description = "English → Portuguese glosses from the Portuguese Wiktionary via wty. Compact and handy for " +
                "Portuguese speakers; pair it with Wiktionary English for full definitions and examples.",
            url = "https://huggingface.co/datasets/daxida/wty-release/resolve/main/latest/dict/en/pt/wty-en-pt.zip?download=true",
            approximateSizeMb = 1.0,
            indexUrl = "https://huggingface.co/datasets/daxida/wty-release/resolve/main/latest/index/wty-en-pt-index.json?download=true",
            language = "en",
            installedTitle = "wty-en-pt",
        ),
        RecommendedDictionary(
            id = "wty-en-es",
            name = "Wiktionary English → Spanish",
            description = "English → Spanish glosses from the Spanish Wiktionary via wty. One of the larger translation " +
                "glossaries here; pair it with Wiktionary English for full definitions and examples.",
            url = "https://huggingface.co/datasets/daxida/wty-release/resolve/main/latest/dict/en/es/wty-en-es.zip?download=true",
            approximateSizeMb = 1.6,
            indexUrl = "https://huggingface.co/datasets/daxida/wty-release/resolve/main/latest/index/wty-en-es-index.json?download=true",
            language = "en",
            installedTitle = "wty-en-es",
        ),
        RecommendedDictionary(
            id = "wty-en-de",
            name = "Wiktionary English → German",
            description = "English → German glosses from the German Wiktionary via wty. A compact German glossary; pair it with " +
                "Wiktionary English for definitions, examples and etymology.",
            url = "https://huggingface.co/datasets/daxida/wty-release/resolve/main/latest/dict/en/de/wty-en-de.zip?download=true",
            approximateSizeMb = 1.9,
            indexUrl = "https://huggingface.co/datasets/daxida/wty-release/resolve/main/latest/index/wty-en-de-index.json?download=true",
            language = "en",
            installedTitle = "wty-en-de",
        ),
        RecommendedDictionary(
            id = "wty-en-fr",
            name = "Wiktionary English → French",
            description = "English → French glosses from the French Wiktionary via wty. The largest English → Romance-language " +
                "glossary here; pair it with Wiktionary English for full definitions and examples.",
            url = "https://huggingface.co/datasets/daxida/wty-release/resolve/main/latest/dict/en/fr/wty-en-fr.zip?download=true",
            approximateSizeMb = 6.8,
            indexUrl = "https://huggingface.co/datasets/daxida/wty-release/resolve/main/latest/index/wty-en-fr-index.json?download=true",
            language = "en",
            installedTitle = "wty-en-fr",
        ),
        RecommendedDictionary(
            id = "wty-en-it",
            name = "Wiktionary English → Italian",
            description = "English → Italian glosses from the Italian Wiktionary via wty. Small and quick for Italian readers; " +
                "pair it with Wiktionary English for complete definitions.",
            url = "https://huggingface.co/datasets/daxida/wty-release/resolve/main/latest/dict/en/it/wty-en-it.zip?download=true",
            approximateSizeMb = 1.0,
            indexUrl = "https://huggingface.co/datasets/daxida/wty-release/resolve/main/latest/index/wty-en-it-index.json?download=true",
            language = "en",
            installedTitle = "wty-en-it",
        ),
        RecommendedDictionary(
            id = "wty-en-ru",
            name = "Wiktionary English → Russian",
            description = "English → Russian glosses from the Russian Wiktionary via wty. Covers a good share of common words; " +
                "pair it with Wiktionary English for full definitions and examples.",
            url = "https://huggingface.co/datasets/daxida/wty-release/resolve/main/latest/dict/en/ru/wty-en-ru.zip?download=true",
            approximateSizeMb = 4.1,
            indexUrl = "https://huggingface.co/datasets/daxida/wty-release/resolve/main/latest/index/wty-en-ru-index.json?download=true",
            language = "en",
            installedTitle = "wty-en-ru",
        ),
        RecommendedDictionary(
            id = "wty-en-zh",
            name = "Wiktionary English → Chinese",
            description = "English → Chinese glosses from the Chinese Wiktionary via wty. A sizeable glossary for Chinese " +
                "readers; pair it with Wiktionary English for complete definitions and examples.",
            url = "https://huggingface.co/datasets/daxida/wty-release/resolve/main/latest/dict/en/zh/wty-en-zh.zip?download=true",
            approximateSizeMb = 5.0,
            indexUrl = "https://huggingface.co/datasets/daxida/wty-release/resolve/main/latest/index/wty-en-zh-index.json?download=true",
            language = "en",
            installedTitle = "wty-en-zh",
        ),
        RecommendedDictionary(
            id = "wty-en-ja",
            name = "Wiktionary English → Japanese",
            description = "English → Japanese glosses from the Japanese Wiktionary via wty. A compact reverse glossary for " +
                "Japanese speakers; pair it with Wiktionary English for full definitions.",
            url = "https://huggingface.co/datasets/daxida/wty-release/resolve/main/latest/dict/en/ja/wty-en-ja.zip?download=true",
            approximateSizeMb = 3.7,
            indexUrl = "https://huggingface.co/datasets/daxida/wty-release/resolve/main/latest/index/wty-en-ja-index.json?download=true",
            language = "en",
            installedTitle = "wty-en-ja",
        ),
        RecommendedDictionary(
            id = "wty-en-ko",
            name = "Wiktionary English → Korean",
            description = "English → Korean glosses from the Korean Wiktionary via wty. Small and quick for Korean readers; " +
                "pair it with Wiktionary English for complete definitions.",
            url = "https://huggingface.co/datasets/daxida/wty-release/resolve/main/latest/dict/en/ko/wty-en-ko.zip?download=true",
            approximateSizeMb = 1.2,
            indexUrl = "https://huggingface.co/datasets/daxida/wty-release/resolve/main/latest/index/wty-en-ko-index.json?download=true",
            language = "en",
            installedTitle = "wty-en-ko",
        ),
        // German: Wiktionary via wty, CC BY-SA. wty-de-en lists inflected forms as entries, which GermanLanguage relies on.
        RecommendedDictionary(
            id = "wty-de-en",
            name = "Wiktionary German → English",
            description = "German → English from the English Wiktionary via wty: 600,000 entries including inflected forms " +
                "(ging → gehen, Häuser → Haus), with gender, examples and etymology. The main German dictionary. " +
                "Recommended.",
            url = "$WTY/dict/de/en/wty-de-en.zip?download=true",
            approximateSizeMb = 17.3,
            indexUrl = "$WTY/index/wty-de-en-index.json?download=true",
            language = "de",
            recommended = true,
            installedTitle = "wty-de-en",
        ),
        RecommendedDictionary(
            id = "wty-de-en-ipa",
            name = "Wiktionary German IPA",
            description = "IPA pronunciation for German words from the English Wiktionary via wty, shown in the popup and " +
                "written to the card's IPA field.",
            url = "$WTY/dict/de/en/wty-de-en-ipa.zip?download=true",
            approximateSizeMb = 1.5,
            indexUrl = "$WTY/index/wty-de-en-ipa-index.json?download=true",
            language = "de",
            recommended = true,
            installedTitle = "wty-de-en-ipa",
        ),
        RecommendedDictionary(
            id = "wty-de-de",
            name = "Wiktionary German",
            description = "German → German from the German Wiktionary via wty: definitions, examples, etymology and inflected " +
                "forms. Much larger than the English-side dictionary; use both or pick one.",
            url = "$WTY/dict/de/de/wty-de-de.zip?download=true",
            approximateSizeMb = 54.7,
            indexUrl = "$WTY/index/wty-de-de-index.json?download=true",
            language = "de",
            installedTitle = "wty-de-de",
        ),
        RecommendedDictionary(
            id = "wty-de-de-ipa",
            name = "Wiktionary German IPA (German Wiktionary)",
            description = "Additional IPA pronunciations from the German Wiktionary via wty, complementing the English " +
                "Wiktionary IPA dictionary.",
            url = "$WTY/dict/de/de/wty-de-de-ipa.zip?download=true",
            approximateSizeMb = 12.8,
            indexUrl = "$WTY/index/wty-de-de-ipa-index.json?download=true",
            language = "de",
            installedTitle = "wty-de-de-ipa",
        ),
        RecommendedDictionary(
            id = "wty-de-pt",
            name = "Wiktionary German → Portuguese",
            description = "German → Portuguese glosses from the Portuguese Wiktionary via wty. A small glossary. " +
                PAIR_DE_EN,
            url = "$WTY/dict/de/pt/wty-de-pt.zip?download=true",
            approximateSizeMb = 0.3,
            indexUrl = "$WTY/index/wty-de-pt-index.json?download=true",
            language = "de",
            installedTitle = "wty-de-pt",
        ),
        RecommendedDictionary(
            id = "wty-de-es",
            name = "Wiktionary German → Spanish",
            description = "German → Spanish glosses from the Spanish Wiktionary via wty. A small glossary. " +
                PAIR_DE_EN,
            url = "$WTY/dict/de/es/wty-de-es.zip?download=true",
            approximateSizeMb = 0.2,
            indexUrl = "$WTY/index/wty-de-es-index.json?download=true",
            language = "de",
            installedTitle = "wty-de-es",
        ),
        RecommendedDictionary(
            id = "wty-de-fr",
            name = "Wiktionary German → French",
            description = "German → French glosses from the French Wiktionary via wty. The largest German translation " +
                "glossary here. " +
                PAIR_DE_EN,
            url = "$WTY/dict/de/fr/wty-de-fr.zip?download=true",
            approximateSizeMb = 16.9,
            indexUrl = "$WTY/index/wty-de-fr-index.json?download=true",
            language = "de",
            installedTitle = "wty-de-fr",
        ),
        RecommendedDictionary(
            id = "wty-de-it",
            name = "Wiktionary German → Italian",
            description = "German → Italian glosses from the Italian Wiktionary via wty. A small glossary. " +
                PAIR_DE_EN,
            url = "$WTY/dict/de/it/wty-de-it.zip?download=true",
            approximateSizeMb = 0.5,
            indexUrl = "$WTY/index/wty-de-it-index.json?download=true",
            language = "de",
            installedTitle = "wty-de-it",
        ),
        RecommendedDictionary(
            id = "wty-de-ru",
            name = "Wiktionary German → Russian",
            description = "German → Russian glosses from the Russian Wiktionary via wty. A useful glossary of common words. " +
                PAIR_DE_EN,
            url = "$WTY/dict/de/ru/wty-de-ru.zip?download=true",
            approximateSizeMb = 5.1,
            indexUrl = "$WTY/index/wty-de-ru-index.json?download=true",
            language = "de",
            installedTitle = "wty-de-ru",
        ),
        RecommendedDictionary(
            id = "wty-de-zh",
            name = "Wiktionary German → Chinese",
            description = "German → Chinese glosses from the Chinese Wiktionary via wty. A sizeable translation glossary. " +
                PAIR_DE_EN,
            url = "$WTY/dict/de/zh/wty-de-zh.zip?download=true",
            approximateSizeMb = 5.7,
            indexUrl = "$WTY/index/wty-de-zh-index.json?download=true",
            language = "de",
            installedTitle = "wty-de-zh",
        ),
        RecommendedDictionary(
            id = "wty-de-ja",
            name = "Wiktionary German → Japanese",
            description = "German → Japanese glosses from the Japanese Wiktionary via wty. A small glossary. " +
                PAIR_DE_EN,
            url = "$WTY/dict/de/ja/wty-de-ja.zip?download=true",
            approximateSizeMb = 0.6,
            indexUrl = "$WTY/index/wty-de-ja-index.json?download=true",
            language = "de",
            installedTitle = "wty-de-ja",
        ),
        RecommendedDictionary(
            id = "wty-de-ko",
            name = "Wiktionary German → Korean",
            description = "German → Korean glosses from the Korean Wiktionary via wty. A small glossary. " +
                PAIR_DE_EN,
            url = "$WTY/dict/de/ko/wty-de-ko.zip?download=true",
            approximateSizeMb = 0.2,
            indexUrl = "$WTY/index/wty-de-ko-index.json?download=true",
            language = "de",
            installedTitle = "wty-de-ko",
        ),
        // French: Wiktionary via wty, CC BY-SA. wty-fr-en lists conjugated forms as entries, which FrenchLanguage relies on.
        RecommendedDictionary(
            id = "wty-fr-en",
            name = "Wiktionary French → English",
            description = "French → English from the English Wiktionary via wty: 495,000 entries including conjugated and " +
                "plural forms (mangeait → manger, chevaux → cheval), with examples and etymology. The main French " +
                "dictionary. Recommended.",
            url = "$WTY/dict/fr/en/wty-fr-en.zip?download=true",
            approximateSizeMb = 11.2,
            indexUrl = "$WTY/index/wty-fr-en-index.json?download=true",
            language = "fr",
            recommended = true,
            installedTitle = "wty-fr-en",
        ),
        RecommendedDictionary(
            id = "wty-fr-en-ipa",
            name = "Wiktionary French IPA",
            description = "IPA pronunciation for French words from the English Wiktionary via wty, shown in the popup and " +
                "written to the card's IPA field.",
            url = "$WTY/dict/fr/en/wty-fr-en-ipa.zip?download=true",
            approximateSizeMb = 1.9,
            indexUrl = "$WTY/index/wty-fr-en-ipa-index.json?download=true",
            language = "fr",
            recommended = true,
            installedTitle = "wty-fr-en-ipa",
        ),
        RecommendedDictionary(
            id = "wty-fr-fr",
            name = "Wiktionary French",
            description = "French → French from the French Wiktionary via wty: definitions, examples and conjugated forms. Much " +
                "bigger than the English-side dictionary; use both or pick one.",
            url = "$WTY/dict/fr/fr/wty-fr-fr.zip?download=true",
            approximateSizeMb = 76.6,
            indexUrl = "$WTY/index/wty-fr-fr-index.json?download=true",
            language = "fr",
            installedTitle = "wty-fr-fr",
        ),
        RecommendedDictionary(
            id = "wty-fr-fr-ipa",
            name = "Wiktionary French IPA (French Wiktionary)",
            description = "Additional IPA pronunciations from the French Wiktionary via wty, complementing the English " +
                "Wiktionary IPA dictionary.",
            url = "$WTY/dict/fr/fr/wty-fr-fr-ipa.zip?download=true",
            approximateSizeMb = 19.2,
            indexUrl = "$WTY/index/wty-fr-fr-ipa-index.json?download=true",
            language = "fr",
            installedTitle = "wty-fr-fr-ipa",
        ),
        RecommendedDictionary(
            id = "wty-fr-pt",
            name = "Wiktionary French → Portuguese",
            description = "French → Portuguese glosses from the Portuguese Wiktionary via wty. A small glossary. " +
                PAIR_FR_EN,
            url = "$WTY/dict/fr/pt/wty-fr-pt.zip?download=true",
            approximateSizeMb = 0.3,
            indexUrl = "$WTY/index/wty-fr-pt-index.json?download=true",
            language = "fr",
            installedTitle = "wty-fr-pt",
        ),
        RecommendedDictionary(
            id = "wty-fr-es",
            name = "Wiktionary French → Spanish",
            description = "French → Spanish glosses from the Spanish Wiktionary via wty. A small glossary. " +
                PAIR_FR_EN,
            url = "$WTY/dict/fr/es/wty-fr-es.zip?download=true",
            approximateSizeMb = 0.5,
            indexUrl = "$WTY/index/wty-fr-es-index.json?download=true",
            language = "fr",
            installedTitle = "wty-fr-es",
        ),
        RecommendedDictionary(
            id = "wty-fr-de",
            name = "Wiktionary French → German",
            description = "French → German glosses from the German Wiktionary via wty. A small glossary. " +
                PAIR_FR_EN,
            url = "$WTY/dict/fr/de/wty-fr-de.zip?download=true",
            approximateSizeMb = 0.9,
            indexUrl = "$WTY/index/wty-fr-de-index.json?download=true",
            language = "fr",
            installedTitle = "wty-fr-de",
        ),
        RecommendedDictionary(
            id = "wty-fr-it",
            name = "Wiktionary French → Italian",
            description = "French → Italian glosses from the Italian Wiktionary via wty. A small glossary. " +
                PAIR_FR_EN,
            url = "$WTY/dict/fr/it/wty-fr-it.zip?download=true",
            approximateSizeMb = 0.6,
            indexUrl = "$WTY/index/wty-fr-it-index.json?download=true",
            language = "fr",
            installedTitle = "wty-fr-it",
        ),
        RecommendedDictionary(
            id = "wty-fr-ru",
            name = "Wiktionary French → Russian",
            description = "French → Russian glosses from the Russian Wiktionary via wty. A moderate glossary. " +
                PAIR_FR_EN,
            url = "$WTY/dict/fr/ru/wty-fr-ru.zip?download=true",
            approximateSizeMb = 1.7,
            indexUrl = "$WTY/index/wty-fr-ru-index.json?download=true",
            language = "fr",
            installedTitle = "wty-fr-ru",
        ),
        RecommendedDictionary(
            id = "wty-fr-zh",
            name = "Wiktionary French → Chinese",
            description = "French → Chinese glosses from the Chinese Wiktionary via wty. The largest French translation " +
                "glossary here. " +
                PAIR_FR_EN,
            url = "$WTY/dict/fr/zh/wty-fr-zh.zip?download=true",
            approximateSizeMb = 3.0,
            indexUrl = "$WTY/index/wty-fr-zh-index.json?download=true",
            language = "fr",
            installedTitle = "wty-fr-zh",
        ),
        RecommendedDictionary(
            id = "wty-fr-ja",
            name = "Wiktionary French → Japanese",
            description = "French → Japanese glosses from the Japanese Wiktionary via wty. A small glossary. " +
                PAIR_FR_EN,
            url = "$WTY/dict/fr/ja/wty-fr-ja.zip?download=true",
            approximateSizeMb = 0.9,
            indexUrl = "$WTY/index/wty-fr-ja-index.json?download=true",
            language = "fr",
            installedTitle = "wty-fr-ja",
        ),
        RecommendedDictionary(
            id = "wty-fr-ko",
            name = "Wiktionary French → Korean",
            description = "French → Korean glosses from the Korean Wiktionary via wty. A small glossary. " +
                PAIR_FR_EN,
            url = "$WTY/dict/fr/ko/wty-fr-ko.zip?download=true",
            approximateSizeMb = 0.3,
            indexUrl = "$WTY/index/wty-fr-ko-index.json?download=true",
            language = "fr",
            installedTitle = "wty-fr-ko",
        ),
    )

    /** The dictionaries offered for study language [code], recommended ones first. */
    fun forLanguage(code: String): List<RecommendedDictionary> =
        ALL.filter { it.language == code }.sortedByDescending { it.recommended }

    const val PITCH_ID = "kanjium"
    const val KANJIUM_TITLE = "Kanjium Pitch Accents"

    /** True when a dictionary contains proper names (people, places, works) rather than standard vocabulary. */
    fun isNameDictionary(title: String): Boolean {
        val t = title.lowercase()
        return t.contains("jmnedict") || t.contains("name dictionary") || t.contains("japanese names")
    }
}

/** Streams dictionary downloads to disk with progress reporting. */
class DictDownloader {
    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(180, TimeUnit.SECONDS)
        .build()

    suspend fun download(
        url: String,
        destination: File,
        onProgress: (downloaded: Long, total: Long?) -> Unit = { _, _ -> },
    ): File = withContext(Dispatchers.IO) {
        fetch(url, destination, htmlAsPage = false, onProgress)
        destination
    }

    /** A public Google Drive folder's name and rows (see [DriveLinks]). */
    data class DriveFolder(val id: String, val title: String?, val entries: List<DriveLinks.Entry>)

    suspend fun listDriveFolder(folderId: String): DriveFolder = withContext(Dispatchers.IO) {
        val request = Request.Builder().url(DriveLinks.folderListUrl(folderId)).header("User-Agent", BROWSER_UA).build()
        val html = try {
            client.newCall(request).execute().use { response ->
                if (response.code == 404) throw YomitanImporter.ImportException("Drive folder not found. Check the link.")
                if (!response.isSuccessful) throw YomitanImporter.ImportException("Google Drive answered HTTP ${response.code}")
                response.body?.string().orEmpty()
            }
        } catch (e: YomitanImporter.ImportException) {
            throw e
        } catch (e: Exception) {
            throw YomitanImporter.ImportException("Could not reach Google Drive: ${e.message}", e)
        }
        val entries = DriveLinks.parseFolder(html) ?: throw YomitanImporter.ImportException(NOT_PUBLIC)
        DriveFolder(folderId, DriveLinks.folderTitle(html), entries)
    }

    /**
     * Downloads a publicly shared Drive file. Returns its file name from Drive, if sent.
     * Big files get a "can't scan for viruses" page first; its form is followed once.
     */
    suspend fun downloadDrive(
        fileId: String,
        destination: File,
        onProgress: (downloaded: Long, total: Long?) -> Unit = { _, _ -> },
    ): String? = withContext(Dispatchers.IO) {
        var url = DriveLinks.downloadUrl(fileId)
        repeat(2) {
            when (val fetched = fetch(url, destination, htmlAsPage = true, onProgress)) {
                is Fetched.Saved -> return@withContext fetched.fileName
                is Fetched.Page -> url = DriveLinks.confirmFormUrl(fetched.html)
                    ?: throw YomitanImporter.ImportException(NOT_PUBLIC)
            }
        }
        throw YomitanImporter.ImportException(NOT_PUBLIC)
    }

    private sealed interface Fetched {
        data class Saved(val fileName: String?) : Fetched
        data class Page(val html: String) : Fetched
    }

    private fun fetch(
        url: String,
        destination: File,
        htmlAsPage: Boolean,
        onProgress: (downloaded: Long, total: Long?) -> Unit,
    ): Fetched {
        val agent = if (htmlAsPage) BROWSER_UA else "DroidSentenceMiner"
        val request = Request.Builder().url(url).header("User-Agent", agent).build()
        try {
            client.newCall(request).execute().use { response ->
                if (response.code == 404 && htmlAsPage) {
                    throw YomitanImporter.ImportException("Drive file not found. Check the link.")
                }
                if (!response.isSuccessful) {
                    throw YomitanImporter.ImportException("Download failed: HTTP ${response.code}")
                }
                val body = response.body ?: throw YomitanImporter.ImportException("Empty download")
                if (htmlAsPage && body.contentType()?.subtype == "html") return Fetched.Page(body.string())
                val total = body.contentLength().takeIf { it > 0 }
                var downloaded = 0L
                body.byteStream().use { input ->
                    destination.outputStream().use { output ->
                        val buffer = ByteArray(64 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read < 0) break
                            output.write(buffer, 0, read)
                            downloaded += read
                            onProgress(downloaded, total)
                        }
                    }
                }
                return Fetched.Saved(DriveLinks.fileName(response.header("Content-Disposition")))
            }
        } catch (e: CancellationException) {
            destination.delete()
            throw e
        } catch (e: YomitanImporter.ImportException) {
            destination.delete()
            throw e
        } catch (e: Exception) {
            destination.delete()
            throw YomitanImporter.ImportException("Download failed: ${e.message}", e)
        }
    }

    /** Where to download [dictionary] from: its latest release's `downloadUrl` when it has one, else [RecommendedDictionary.url]. */
    suspend fun latestUrl(dictionary: RecommendedDictionary): String =
        dictionary.indexUrl?.let { fetchIndex(it)?.downloadUrl } ?: dictionary.url

    /** Fetches a remote Yomitan `index.json` (e.g. `https://jitendex.org/static/yomitan.json`). */
    suspend fun fetchIndex(url: String): DictionaryIndex? = withContext(Dispatchers.IO) {
        val request = Request.Builder().url(url).header("User-Agent", "DroidSentenceMiner").build()
        runCatching {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use null
                val text = response.body?.string() ?: return@use null
                YomitanIndexParser.parse(text)
            }
        }.getOrNull()
    }

    /**
     * Checks installed dictionaries for updates using either their `index.json` `indexUrl`
     * (Yomitan's update protocol) or the known `indexUrl` on [RecommendedDictionaries].
     */
    suspend fun checkUpdates(dictionaries: List<DictionaryEntity>): Map<Long, DictionaryUpdate> = withContext(Dispatchers.IO) {
        val result = LinkedHashMap<Long, DictionaryUpdate>()
        for (dict in dictionaries) {
            val localIndex = DictArchive.index(dict)
            val matchedRec = RecommendedDictionaries.ALL.firstOrNull { it.indexUrl != null && it.matches(dict.title) }
            val indexUrl = localIndex?.indexUrl ?: matchedRec?.indexUrl ?: continue
            val remote = fetchIndex(indexUrl) ?: continue
            val downloadUrl = remote.downloadUrl ?: localIndex?.downloadUrl ?: matchedRec?.url ?: continue
            if (isNewerRevision(dict.revision, remote.revision)) {
                result[dict.id] = DictionaryUpdate(
                    dictId = dict.id,
                    installedTitle = dict.title,
                    installedRevision = dict.revision,
                    latestTitle = remote.title,
                    latestRevision = remote.revision,
                    downloadUrl = downloadUrl,
                )
            }
        }
        result
    }

    companion object {
        // Drive serves its plain HTML pages (folder embeds, download confirms) to browsers.
        private const val BROWSER_UA = "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0 Mobile Safari/537.36"
        private const val NOT_PUBLIC = "This Drive item isn't shared publicly. Set sharing to \"Anyone with the link\", " +
            "or use Browse my Drive to pick it from your own account."

        /**
         * True when [remote] is newer than [installed]. Compares dot/dash-separated numeric
         * segments when both revisions are numeric (e.g. `2026.10.03.0` vs `2026.10.25.0`),
         * falling back to string inequality so any changed revision is offered as an update.
         */
        fun isNewerRevision(installed: String, remote: String): Boolean {
            val a = installed.trim()
            val b = remote.trim()
            if (a.isEmpty() || b.isEmpty() || a == b) return false
            val partsA = a.split('.', '-', '_').map { it.toLongOrNull() }
            val partsB = b.split('.', '-', '_').map { it.toLongOrNull() }
            if (partsA.all { it != null } && partsB.all { it != null }) {
                val max = maxOf(partsA.size, partsB.size)
                for (i in 0 until max) {
                    val va = partsA.getOrNull(i) ?: 0L
                    val vb = partsB.getOrNull(i) ?: 0L
                    if (vb != va) return vb > va
                }
                return false
            }
            return true
        }
    }
}
