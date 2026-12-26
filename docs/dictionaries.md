# Dictionaries

[← README](../README.md) · [Features](features.md) · [Usage](usage.md) · [Architecture](architecture.md) · [Building](building.md) · [Validation](validation.md) · [Dictionaries](dictionaries.md) · [Roadmap](roadmap.md)

The one-tap dictionaries in *Settings → Dictionaries*, per study language. Only the study
language's list is shown, recommended ones first; anything else Yomitan-compatible can be
imported from a file or a Google Drive link. The source of truth is
`RecommendedDictionaries.ALL` (`app/src/main/java/.../dict/RecommendedDictionaries.kt`) — update
this page when you change it.

Sizes are the download (zip); the installed database is larger. "Updates" means the app checks the
dictionary's `index.json` and offers newer revisions in place (priority and on/off kept).

## Which one do I want?

| You study… | Install first | Add if you like |
| --- | --- | --- |
| Japanese | **Jitendex** (Japanese → English) + **Kanjium pitch accents** | Supaidex for learner-friendly monolingual definitions (pair it with Jitendex; AI-generated, can be imprecise), JMnedict for names, Pixiv Light for anime/game terms, KANJIDIC for kanji, JPDBv2㋕ / Jiten / BCCWJ for word frequency |
| English | **Wiktionary English** + **Wiktionary English IPA** | a small English → *your language* glossary |
| German | **Wiktionary German → English** + **Wiktionary German IPA** | Wiktionary German (monolingual, bigger), a German → *your language* glossary |
| French | **Wiktionary French → English** + **Wiktionary French IPA** | Wiktionary French (monolingual, much bigger), a French → *your language* glossary |
| Korean | **Korean Basic Dictionary → English** + **Korean Pronunciation** + **Korean subtitle frequency** | Korean Basic Dictionary (the easiest monolingual), Wiktionary Korean → English for slang and names, the web frequency list |

Wiktionary dictionaries come from [wty](https://github.com/yomidevs/wiktionary-to-yomitan)
(kaikki.org extracts, CC BY-SA), rebuilt regularly; names are `wty-<word language>-<gloss
language>`. A "→ X" dictionary is built from **X's** Wiktionary, so its size depends on how much
that Wiktionary covers the word language — the German → Portuguese one is tiny, German → French
is big.

## Japanese

| Dictionary | What it is | Size | Updates |
| --- | --- | --- | --- |
| Jitendex ★ | Japanese → English, the best free Yomitan dictionary: rich formatting, examples, colored tags. | 37 MB | yes |
| Supaidex | Japanese → Japanese for learners: a free and open-source (FOSS) monolingual dictionary, AI-generated from Jitendex — 211,900 entries rewritten in simple Japanese with examples, tags, forms, cross-references and attribution. A rich way to read definitions in Japanese; pair it with Jitendex since AI definitions can be imprecise. Downloaded directly from the Supaidex site. | 37.5 MB | — |
| JMdict English | The classic EDRDG JMdict → English. Plainer than Jitendex (which is built from it). | 16 MB | — |
| KANJIDIC English | Kanji readings, meanings, stroke counts and grades, shown when you tap a kanji in a looked-up word. | 0.7 MB | — |
| Kanjium pitch accents | Pitch accent for 124,000 words, drawn as the card's pitch graph (Anime Cards *Graph*). Imported from Kanjium's `accents.txt`, not a Yomitan zip. | 3.2 MB | — |
| Pixiv Light | Japanese → Japanese: summaries of 700,000+ Pixiv encyclopedia articles — anime, games, characters, slang. | 54 MB | yes |
| JPDBv2㋕ | Frequency: how common a word is across jpdb.io's corpus (anime, dramas, novels, games); ㋕ = the word's frequency when written in kana. The usual pick for a FreqSort field. | 5.7 MB | — |
| Jiten | Frequency across every work on jiten.moe (anime, visual novels, novels). | 7.8 MB | yes |
| BCCWJ | Frequency in written Japanese (books, magazines, newspapers, the web), NINJAL's balanced corpus; short and long word units. | 17.8 MB | — |
| JMnedict | Names: people, places, companies, works. Installed below vocabulary dictionaries so names never shadow words. | 11 MB | yes |

## English

| Dictionary | What it is | Size | Updates |
| --- | --- | --- | --- |
| Wiktionary English ★ (`wty-en-en`) | English → English: 1.6 M entries, idioms, phrasal verbs, examples, inflected forms (*went* → past of *go*). | 110 MB | yes |
| Wiktionary English IPA ★ (`wty-en-en-ipa`) | IPA (UK and US) under the headword and in the card's IPA field. | 2.8 MB | yes |
| Wiktionary English → Portuguese / Spanish / German / French / Italian / Russian / Chinese / Japanese / Korean (`wty-en-<xx>`) | English words glossed in that language, from that language's Wiktionary. Small; pair with Wiktionary English. | 1–7 MB | yes |

## German

| Dictionary | What it is | Size | Updates |
| --- | --- | --- | --- |
| Wiktionary German → English ★ (`wty-de-en`) | German words glossed in English: 600,000 entries, most of them inflected forms pointing at their lemma (*ging* → *gehen*, *Häuser* → *Haus*) — the German deinflector relies on these. Nouns carry gender tags, which fill the card's *Gender* field (der/die/das). | 17 MB | yes |
| Wiktionary German IPA ★ (`wty-de-en-ipa`) | IPA for German words (English Wiktionary), under the headword and in the card's IPA field. | 1.5 MB | yes |
| Wiktionary German (`wty-de-de`) | German → German from the German Wiktionary: definitions, examples, inflected forms. Bigger and more complete than the English one; use either or both. | 55 MB | yes |
| Wiktionary German IPA, German Wiktionary (`wty-de-de-ipa`) | More IPA transcriptions. | 13 MB | yes |
| Wiktionary German → Portuguese / Spanish / French / Italian / Russian / Chinese / Japanese / Korean (`wty-de-<xx>`) | German words glossed in that language. French (17 MB), Chinese and Russian (5 MB) are useful on their own; the others are under 1 MB. | 0.2–17 MB | yes |

Measured on a Xiaomi Pad 7 (2026-11-09): `wty-de-en` imported 602,286 entries; a tap on
*gemacht* takes 54 ms warm (lookup 5 ms, popup HTML 43 ms) with 13 dictionaries installed.

## French

| Dictionary | What it is | Size | Updates |
| --- | --- | --- | --- |
| Wiktionary French → English ★ (`wty-fr-en`) | French words glossed in English: 495,000 entries, 395,000 of them conjugated/plural forms pointing at their lemma (*mangeait* → *manger*, *suis* → *être*). Lookups open the lemma's entry with that inflection. Nouns carry gender tags, which fill the card's *Gender* field (un/une). | 11 MB | yes |
| Wiktionary French IPA ★ (`wty-fr-en-ipa`) | IPA for French words (English Wiktionary), under the headword and in the card's IPA field. | 1.9 MB | yes |
| Wiktionary French (`wty-fr-fr`) | French → French from the French Wiktionary: definitions, examples, conjugated forms. Much bigger than the English one; use either or both. | 77 MB | yes |
| Wiktionary French IPA, French Wiktionary (`wty-fr-fr-ipa`) | More IPA transcriptions. | 19 MB | yes |
| Wiktionary French → Portuguese / Spanish / German / Italian / Russian / Chinese / Japanese / Korean (`wty-fr-<xx>`) | French words glossed in that language. Chinese (3 MB) and Russian (1.7 MB) are the biggest; the others are under 1 MB. | 0.3–3 MB | yes |

## Korean

The National Institute of Korean Language's dictionaries, packaged by
[yomitan-ko-dic](https://github.com/Lyroxide/yomitan-ko-dic) (CC BY-SA 2.0 KR), and Wiktionary. "Updates"
is no for the packaged ones: their zips have no `indexUrl`.

| Dictionary | What it is | Size | Updates |
| --- | --- | --- | --- |
| Korean Basic Dictionary → English ★ (`KRDICT EN`) | 한국어기초사전 with English translations: 50,000 words, particles, endings, idioms, Hanja, examples, difficulty stars. | 18 MB | no |
| Korean Pronunciation ★ | 690,000 words in Hangul respelling (국물 [궁물]), with long vowels. | 6.6 MB | no |
| Korean subtitle frequency ★ (`Frequency (subtitles)`, [Kkul](https://github.com/saisan456/Kkul), CC BY-SA 4.0) | Rank of the 18,000 most common words in film and TV subtitles. Orders ambiguous forms. | 0.2 MB | no |
| Korean web frequency (`CC100-Korean`) | Rank of 219,000 words on the web. | 1.9 MB | no |
| Korean Basic Dictionary, monolingual (`KRDICT`) | The learner's dictionary in simple Korean. The best first monolingual one. | 16 MB | no |
| Standard Korean Dictionary (`STDICT`) | 표준국어대사전: the reference dictionary, over 400,000 words. | 52 MB | no |
| Urimalsaem (`OPENDICT`) | 우리말샘: over a million words with slang, dialect and technical terms. Takes minutes to import. | 155 MB | no |
| Korean Basic Dictionary → Japanese / Chinese / Spanish / French / Vietnamese / Indonesian / Thai / Russian / Mongolian / Arabic | The learner's dictionary with those translations. | ~19 MB | no |
| Wiktionary Korean → English (`wty-ko-en`) | Slang, names, etymology and single Hanja. | 7.6 MB | yes |
| Wiktionary Korean IPA (`wty-ko-en-ipa`) | Phonetic IPA for 35,000 words, beside the Hangul respelling. | 0.7 MB | yes |
| Wiktionary Korean (`wty-ko-ko`) | Korean → Korean from the Korean Wiktionary. | 5.3 MB | yes |

## Adding a dictionary to this list

Append a `RecommendedDictionary(language = "<code>", …)` to `RecommendedDictionaries.ALL` (for
wty: `$WTY/dict/<src>/<target>/wty-<src>-<target>.zip?download=true`, `indexUrl`
`$WTY/index/wty-<src>-<target>-index.json?download=true`, `installedTitle = "wty-<src>-<target>"`),
check the size with `curl -sIL`, and add a row here. Recipe: `.opencode/skills/dsm-language/SKILL.md`.
