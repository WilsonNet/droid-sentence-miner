package io.github.wilsonnet.droidsentenceminer.dict

private const val KO_DIC = "https://github.com/Lyroxide/yomitan-ko-dic/releases/download"
private const val NIKL = "$KO_DIC/2.0.0"
private const val WTY_KO = "https://huggingface.co/datasets/daxida/wty-release/resolve/main/latest"
private const val KRDICT_MB = 18.8

/**
 * One-tap Korean dictionaries: the National Institute of Korean Language's (한국어기초사전, 표준국어대사전,
 * 우리말샘; CC BY-SA 2.0 KR) as packaged by Lyroxide/yomitan-ko-dic, and Wiktionary via wty (CC BY-SA).
 */
internal object KoreanDictionaries {
    // The Basic Dictionary's other translations: code, language.
    private val TRANSLATIONS =
        listOf(
            "ja" to "Japanese", "zh" to "Chinese", "es" to "Spanish", "fr" to "French", "vi" to "Vietnamese",
            "id" to "Indonesian", "th" to "Thai", "ru" to "Russian", "mn" to "Mongolian", "ar" to "Arabic",
        )

    /** Bilingual, monolingual, pronunciation and frequency dictionaries. */
    val ALL: List<RecommendedDictionary> =
        listOf(
            RecommendedDictionary(
                id = "krdict-en",
                name = "Korean Basic Dictionary → English",
                description =
                "The National Institute's learner's dictionary with English translations: 50,000 words, particles, endings and " +
                    "idioms, Hanja, examples and three difficulty stars. The main Korean dictionary. Recommended.",
                url = "$NIKL/KO-EN.KRDICT.261203.zip",
                approximateSizeMb = 18.4,
                language = "ko",
                recommended = true,
                installedTitle = "KRDICT EN",
            ),
            RecommendedDictionary(
                id = "ko-pronunciation",
                name = "Korean Pronunciation",
                description =
                "How 690,000 words are said, in Hangul like Korean dictionaries (국물 [궁물]), with long vowels. " +
                    "Shown in the popup and written to the card's IPA field.",
                url = "$NIKL/IPA.Korean.Pronunciation.261203.zip",
                approximateSizeMb = 6.6,
                language = "ko",
                recommended = true,
                installedTitle = "Korean Pronunciation",
            ),
            RecommendedDictionary(
                id = "ko-freq-subtitles",
                name = "Korean subtitle frequency",
                description =
                "The 18,000 most common words of film and TV subtitles, by rank: the likeliest reading of an ambiguous form " +
                    "(나는: I / flying) comes first. CC BY-SA 4.0.",
                url = "https://github.com/saisan456/Kkul/releases/download/dictionaries-2026-12/Frequency-Subtitles.zip",
                approximateSizeMb = 0.2,
                language = "ko",
                recommended = true,
                installedTitle = "Frequency (subtitles)",
            ),
            RecommendedDictionary(
                id = "ko-freq-cc100",
                name = "Korean web frequency (CC100)",
                description = "Ranks 219,000 words by how common they are on the web: covers rarer words than the subtitle list.",
                url = "$KO_DIC/1.0.0/Frequency.CC100.Korean.zip",
                approximateSizeMb = 1.9,
                language = "ko",
                installedTitle = "CC100-Korean",
            ),
            RecommendedDictionary(
                id = "krdict-ko",
                name = "Korean Basic Dictionary (monolingual)",
                description =
                "한국어기초사전: the learner's dictionary in Korean only, defined in simple words with many examples. " +
                    "The best first monolingual dictionary.",
                url = "$NIKL/Monolingual.KRDICT.261203.zip",
                approximateSizeMb = 16.3,
                language = "ko",
                installedTitle = "KRDICT",
            ),
            RecommendedDictionary(
                id = "stdict-ko",
                name = "Standard Korean Dictionary (monolingual)",
                description = "표준국어대사전: the reference dictionary of standard Korean, over 400,000 words. For advanced learners.",
                url = "$NIKL/Monolingual.STDICT.261203.zip",
                approximateSizeMb = 51.5,
                language = "ko",
                installedTitle = "STDICT",
            ),
            RecommendedDictionary(
                id = "opendict-ko",
                name = "Urimalsaem open dictionary (monolingual)",
                description =
                "우리말샘: over a million words including new words, slang, dialect and technical terms. " +
                    "Very big: it takes several minutes to import.",
                url = "$NIKL/Monolingual.OPENDICT.261203.zip",
                approximateSizeMb = 155.0,
                language = "ko",
                installedTitle = "OPENDICT",
            ),
            wiktionary(
                pair = "ko-en",
                name = "Wiktionary Korean → English",
                description = "Korean → English from Wiktionary: slang, names, etymology and single Hanja with their meaning and sound.",
                sizeMb = 7.6,
            ),
            wiktionary(
                pair = "ko-en-ipa",
                name = "Wiktionary Korean IPA",
                description = "Phonetic IPA for 35,000 words ([ku̞ŋmuɭ]), beside the Hangul respelling.",
                sizeMb = 0.7,
            ),
            wiktionary(
                pair = "ko-ko",
                name = "Wiktionary Korean",
                description = "Korean → Korean definitions from the Korean Wiktionary.",
                sizeMb = 5.3,
            ),
        ) +
            TRANSLATIONS.map { (code, target) -> translation(code = code, target = target) }

    private fun translation(code: String, target: String): RecommendedDictionary {
        val dictionary =
            RecommendedDictionary(
                id = "krdict-$code",
                name = "Korean Basic Dictionary → $target",
                description = "The National Institute's learner's dictionary with $target translations.",
                url = "$NIKL/KO-${code.uppercase()}.KRDICT.261203.zip",
                approximateSizeMb = KRDICT_MB,
                language = "ko",
                installedTitle = "KRDICT ${code.uppercase()}",
            )
        return dictionary
    }

    // wty titles are their ids; "ko-en-ipa" lives in the ko/en folder.
    private fun wiktionary(pair: String, name: String, description: String, sizeMb: Double): RecommendedDictionary {
        val folder = pair.removeSuffix("-ipa").replace(oldChar = '-', newChar = '/')
        return RecommendedDictionary(
            id = "wty-$pair",
            name = name,
            description = description,
            url = "$WTY_KO/dict/$folder/wty-$pair.zip?download=true",
            approximateSizeMb = sizeMb,
            indexUrl = "$WTY_KO/index/wty-$pair-index.json?download=true",
            language = "ko",
            installedTitle = "wty-$pair",
        )
    }
}
