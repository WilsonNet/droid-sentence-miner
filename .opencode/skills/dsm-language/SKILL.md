---
name: dsm-language
description: Add or improve a study-language module in Droid Sentence Miner (lang/<code>/ — scanning, deinflection, OCR normalization, recommended dictionaries, downloadable language pack with OCR models). Use when adding a new language, improving English (or any non-Japanese) support, building/publishing a language pack, or when generic code needs language-specific behavior.
metadata:
  audience: developers
  project: droid-sentence-miner
---

# Language modules

Japanese is the project's focus; other languages are modules anyone can improve. A module is
plain Kotlin in the APK (a few KB); everything heavy (dictionaries, OCR models) is downloaded only
when a user studies that language. Architecture table: `docs/architecture.md` → *Languages*.

## Rules (enforced by review and the architecture tests)

- Generic packages (`dict`, `ocr`, `capture`, `textlog`, `book`, `overlay`, `anki`, `ui`) never
  import `lang.ja.*` / `lang.en.*` or hard-code a script check. Ask `Languages.current`
  (`isTargetChar`, `isLookupable`, `candidateLengths`, `deinflect`, `ruleMask`/`termMatches`,
  `normalizeOcr`, `joinRows`, `isRubyChar`, `textScore`, `looksLikeText`, `pack`).
  Need a new behavior? Add a method with a default to `LanguageModule`, override it per language.
- A language package only imports `lang.*` (its own) and generic utilities — never another
  language's package.
- `ArchitectureTest` (unit tests) and detekt's `ForbiddenImport` enforce these rules in PR CI.
- Downloadable data goes in a language pack (or a recommended dictionary), never in `assets/`.
- Japanese behavior must not change when you touch shared code: run `JapaneseDeinflectorTest`,
  `OcrPostProcessorTest`, `PageLayoutTest` and a device lookup (`/lookup_bench`) in Japanese.

## Adding a language (e.g. Spanish)

1. `app/src/main/java/.../lang/es/SpanishLanguage.kt`: `object SpanishLanguage : LanguageModule`.
   Compose it from `lang/kit/` (see `FrenchLanguage`): `SpacedScanner(maxWords = …)` for
   `candidateLengths`, `SuffixRules.group(pos = PosMask.VERB, reason = …, spec = "suffix>repl …")`
   tables + `CaseForms` + `CandidateSet` for `deinflect`, `PosMask.parse/matches` for
   `ruleMask/termMatches`, `LatinText` for score/normalize, `RowJoiner` for `joinRows`. Write
   only what the language really adds (elision, separable prefixes…); if two languages need the
   same new piece, put it in `lang/kit/`, never import another language. Pick engine steps with
   `lookupFeatures` (default `LookupFeature.WIKTIONARY` suits wty dictionaries; Japanese uses
   `SKIP_GRAMMAR_NOISE` + `KANJI_INFO`); a new engine behavior = a `LookupFeature` value + its
   `LookupStep` in `dict/LookupSteps.kt`; a behavior with a trade-off becomes a `LookupOption`
   (title + description) in `lookupOptions`, which Settings renders only for that language
   (German: separable verbs via `clauseForms`, compounds via `compoundSplits`). Language-specific
   Settings text lives in `ui/screens/LanguageSettings.kt`, not in `SettingsScreen`. Look at Yomitan's `ext/js/language/<code>/` transforms
   for rule ideas.
2. Register it in `Languages.ALL` (`lang/Language.kt`) and add a one-line blurb in
   `ui/screens/LanguageScreens.kt` → `blurb()`.
3. Dictionaries: append `RecommendedDictionary(language = "es", …)` to
   `RecommendedDictionaries.ALL`. Wiktionary via wty has most languages:
   `https://huggingface.co/datasets/daxida/wty-release/resolve/main/latest/dict/<src>/<target>/wty-<src>-<target>.zip?download=true`
   (+ `index/wty-<src>-<target>-index.json?download=true` as `indexUrl`, `installedTitle = "wty-<src>-<target>"`).
   Check sizes with `curl -sIL`; inspect `rules`/tags of `term_bank_1.json` before writing deinflection.
4. OCR: the bundled ML Kit (Japanese model) reads Latin script. For better accuracy add a pack:
   PP-OCRv6 recognizers read 50 languages. Add an entry to `PACKS` in
   `tools/lang-packs/build_pack.py` (pinned Hugging Face revisions:
   `curl -s https://huggingface.co/api/models/PaddlePaddle/<repo> | jq .sha`), build, then set
   `override val pack = LanguagePack(...)` with the printed SHA-256 and size.
5. Benchmark before claiming accuracy: `dsm-ocr-eval` → *Latin-script / English OCR*.
6. Word audio: set `wordAudioSources` (and `linguaLibrePrefix` = `LL-<Wikidata Q-id> (<ISO 639-3>)`
   for Lingua Libre). Only listed sources are queried; add a `WordAudioSource` + a branch in
   `WordAudio.urls` for a new provider.
7. Anki: set `hasIpaReading` / `hasPitchAccent` / `hasNounGender` (+ `nounArticle`) so cards get
   the right fields; add the dictionaries to `docs/dictionaries.md`.
8. Unit tests in `app/src/test/.../lang/` (see `GermanLanguageTest`); `LanguagePropertiesTest`
   checks every registered module's invariants automatically. Lint: `dsm-lint`. Docs pass (`dsm-docs`).

## Public Library for a language

Every study language can have a Public Library: a curated, graded shelf of public-domain books in
that language, downloaded and converted to EPUB in one tap (Books tab). The goal is that a learner
in any language can read real native books from their first week. Steps for a new language:

1. **Profile** — `lang/<code>/<Name>Library.kt`: `val X_LIBRARY = LibraryProfile(sources = …,
   bands = listOf(5 labels: CEFR or the language's own scale), isVerticalTitle, pacePerMinute,
   homeLastDeathYear)` and `override val library = X_LIBRARY` in the module. `null` (default)
   hides the library.
2. **Sources** — reuse `library/sources/ProjectGutenberg` and `Wikisource` (both take the language
   code). A language-specific source (like `lang/ja/AozoraBunko`) implements `LibrarySource`
   (`search`, `fetchEpub`, `pageOf`) and converts its texts with `library/EpubWriter`. Measure the
   download on the device; anything over 10 s needs a cache or a better endpoint.
3. **Seed** — `tools/library/seed/<code>.json` (format and rules in `tools/library/README.md`).
   Originals only, the language's masters first, women authors at every level, every level filled,
   summaries in the language and in English.
4. **Build** — `tools/library/build_catalog.py --lang <code> --report`; it needs a frequency list
   for coverage (wordfreq covers 40+ languages) or, for logographic scripts, a character list with
   levels. Add the language's sentence ends to the splitter.
5. **Review** — spawn a cheap-model agent per language with the metrics and level descriptions; it
   proposes level moves, you apply the ones you agree with.
6. **Test** — `LibraryCatalogTest` checks every language: parses, levels filled, unique keys,
   public domain. On the device: `/library?lang=<code>` (counts), `/library?lang=<code>&get=<id>&wait=1`
   (download + import time), then open the book and look up a word.

## Publishing a language pack

```bash
python3 -m venv /tmp/v && /tmp/v/bin/pip install pyyaml
/tmp/v/bin/python tools/lang-packs/build_pack.py en out/      # prints path, sha256, size
gh release create lang-en-1 out/dsm-lang-en-1.zip --latest=false \
  --title "Language pack: English OCR v1" --notes "Not an app release. ..."
```

`--latest=false` is mandatory: the in-app updater (`AppUpdater`) reads `releases/latest`, and a
pack must never become "latest". The tag must not start with `v` (that triggers the APK release
workflow). Bump `version` in both `PACKS` and the module's `pack` for a new build; installed packs
older than `pack.version` show *Download* again.

Testing a pack before it is published (debug build):

```bash
unzip out/dsm-lang-en-1.zip -d /tmp/pack_en
adb push /tmp/pack_en /data/local/tmp/lang_en
adb shell "run-as io.github.wilsonnet.droidsentenceminer.debug sh -c 'mkdir -p files/lang; rm -rf files/lang/en; cp -r /data/local/tmp/lang_en files/lang/en'"
curl -s localhost:9099/lang_pack            # installedVersion, engine name
curl -s "localhost:9099/ocr?engine=paddle&file=/data/user/0/io.github.wilsonnet.droidsentenceminer.debug/files/x.png"
```

## Debug API

- `/language` → current + available; `?set=en` switches (waits until applied); `?setup=1` shows
  the first-run screen again without touching data.
- `/lang_pack` → pack status and last PaddleOCR timings; `?install=1` downloads (blocking),
  `?remove=1` deletes.
- `/dicts` rows have `language`. `/word_audio?term=` tests the language's word-audio sources.

## German (`lang/de`, 2026-11-09) — worked example of a second spaced language

- Split for lint: `GermanLanguage` (overrides only, 11 functions max), `GermanScanner`
  (scan/OCR helpers), `GermanDeinflector` (rules as `"suffix>replacement"` strings per POS group).
- wty-de-en lists inflected forms (non-lemma entries) — check a dictionary's term bank for that
  before writing big rule tables; German only needed a fallback.
- Language-specific Anki fields come from module flags (`hasIpaReading`, `hasPitchAccent`,
  `hasNounGender`, `nounArticle`) → `CardFields.forLanguage`; a new language gets its own note
  type (`DsmPrefs.defaultModel`) and subdeck automatically.
- Word audio knobs: `wiktionaryRegions` (Commons `De-at-…` region ranking, "" = no region) and
  `linguaLibreArticles` (Lingua Libre files recorded with the article).
- The pack can reuse another language's zip when the recognizer's charset covers it (PP-OCRv6
  small rec: äöüß yes, „ no). `lang-en-1` was only published with 0.7.0 (it 404'd in 0.6.0) — see AGENTS.md.
- OCR benchmark (2026-11-20, 73 TEDxStuttgart caption frames `9CZBIaaiPRI`): ML Kit 2.8 % CER /
  7.0 % WER / 60 % exact, pack 1.8 / 2.1 / 77 %.
- Device results: all test forms resolve (gemacht, aufgemacht, anzufangen, schnelleren,
  Lehrerinnen, HUND → Hund); tap → popup 54 ms warm; Wiktionary audio found for Hund, Mädchen,
  Wörterbuch, schön, Entschuldigung; 3 rendered umlaut lines read exactly by ML Kit and PaddleOCR
  (PaddleOCR drops „).

## French (`lang/fr`, 2026-11-20) — third spaced language

- Same split as German: `FrenchLanguage` (overrides), `FrenchScanner` (scan/OCR helpers),
  `FrenchDeinflector` (elision stripped first: l'/d'/j'/qu'/jusqu'…, then `"suffix>replacement"`
  rules for -er/-ir/-re, participles, plurals, agreement). Phrase rules only inflect the first word.
- wty-fr-en: 495 k rows, 395 k `non-lemma` pointers (`[["manger", ["imperfect…"]]]`), every row
  `sequence 0`. Two generic fixes came out of it: `DictionaryDeinflections` (lookup follows a
  pointer to the lemma's entry and keeps the inflection, Yomitan's behavior — fixes *suis → être*
  where no suffix rule gets there, and German *ging*, too), and `rankTerms`' distinct key now
  includes the glossary (sequence-0 homographs collapsed into one row).
- Word audio: Commons regex search for `Fr-<word>.ogg` returns junk, and the Lingua Libre search
  ranks phrases (*appeler un chat un chat*) above the bare word. `WordAudioSource.WIKTIONARY_PAGE`
  reads the file list of the word's page on `<code>.wiktionary.org` (`prop=images`) — dozens of
  exact `LL-Q150 (fra)-<speaker>-chat.wav` + `Fr-chat.ogg`. Speakers may contain `-`
  (`Jérémy-Günther-Heinz Jähnick`): those rank after single-token speakers. Titles mix ' and ’.
- `FrenchForms`: pronominal candidates (*me lève* → *se lever*; wty has only ~200 "se …"/"s'…"
  lemmas, most reflexives are senses of the bare verb), -er stem changes (*lève → lever*), and
  accent variants for unaccented ALL-CAPS words (≤ 3 accents, ≤ 48 variants, no rules applied —
  wty lists the inflected forms). `DictionaryDeinflections` orders a headword's pointers by shared
  prefix with the lemma (s'appeler before appeler) and `TermLookup` follows chains 2 deep.
- OCR: pack = English zip (PP-OCRv6 small has every French letter, œ, « »). Desktop on 80 TEDx
  caption frames (`Cpa1i82J23s`, manual French subs): v6 tiny 2.8 % CER / 7.8 % WER, **small
  2.2 / 3.7**, medium 2.0 / 2.8 (3.5× rec time), latin_PP-OCRv5_mobile 2.5 / 6.6. Device (Pad 7):
  ML Kit 3.6 / 14.3 / 40 % exact (drops apostrophes: *lintérieur*), pack 2.1 / 2.9 / 81 %.
- Manga: spaced languages skip the Japanese manga models; offline the reader runs the pack
  (`/manga_ocr?engine=reader&mode=mlkit`). Pepper&Carrot ep. 6 in French (CC-BY,
  `peppercarrot.com/0_sources/ep06_The-Potion-Contest/low-res/fr_…E06P01.jpg`): pack reads *dû*,
  *Où*, *?!* that ML Kit gets wrong (*do*, *OŬ*, *P*).
- Live (Pad 7, 2026-11-20): YouTube TEDx with French captions, pack: 33/35 lines exact, clips NCC
  0.90–0.99 vs the video audio; tap → popup 61 ms warm; ML Kit 182 ms vs pack 218 ms per frame.
  Check a card's language fields with `/card_fields?word=` (`/preview_card` doesn't show IPA/Gender).

## Korean (`lang/ko`, 2026-12-26) — spaced, but words carry their grammar

- Rules work on jamo (`HangulJamo.split`), so one rule covers every final consonant. `KoreanRules` holds
  Yomitan's endings as compact tables plus speech forms; `KoreanParticles` checks the sound a particle
  follows (은 after a consonant, 는 after a vowel) or 사과 becomes 사 + 과.
- Ranking needs frequency (`FREQUENCY_FIRST`): with exact-match first, 나는 opened "flying" and rare nouns
  hid common verbs. KRDICT has a Hangul row and a Hanja row per word: merge by sequence, not by text.
- Wiktionary's form-of rows are noise for Korean (dialect, North Korean spellings): follow them only when
  nothing else matched (`FORM_OF_FALLBACK`).
- ML Kit's bundled model has no Hangul and PP-OCRv6 multilingual neither: the pack has a Korean
  fine-tune and the module sets `isPackRequired`, which changes every "ML Kit until installed" text, book
  mode and the manga offline engine.
- Korean dictionaries give pronunciation in Hangul, not IPA; `KoreanPronunciation` covers inflected forms
  no dictionary lists.
- `korean-deinflection.tsv` is Yomitan's own test table. ktlint and detekt disagree on raw-string tables:
  suppress `MultilineRawStringIndentation`.

## Known numbers (Xiaomi Pad 7, 2026-11-08)

English OCR (80 game/subtitle-style frames): ML Kit CER 6.0 % / WER 12.2 % / 420 ms; PaddleOCR
pack 3.7 % / 3.5 % / 165 ms. YouTube TED captions: 20/20 lines exact. Wiktionary English import
5 min (1.63 M entries); English tap → popup 68 ms warm.
