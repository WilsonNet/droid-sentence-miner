# Changelog

User-visible changes per release. Format follows [Keep a Changelog](https://keepachangelog.com/);
versions are the `v*` tags that publish a signed APK on
[GitHub Releases](https://github.com/WilsonNet/droid-sentence-miner/releases).

## [Unreleased]

### Added
- **Remote control** for [asbplayer](https://github.com/killergerbah/asbplayer), the first module of a new
  section in *More*. Netflix (or any streaming site asbplayer supports) plays on the computer; the phone or
  tablet works like the video player without its picture: the current line large on top, every line under
  it, and the seek bar and controls at the bottom, in reach of the thumb. Tap a word for its definition,
  tap a time to play from there, step between lines, and add the card to Anki on this device with the audio and picture
  asbplayer records on the computer. Needs asbplayer 1.25; play/pause and hiding the subtitles on the
  computer need our build of it for now.

- **Videos on your computer**: play your own video files in the computer's browser and use the phone or tablet
  as the remote. Open *More → Videos on your computer*, type the address it shows into Chrome or Edge, and drop a
  video or a whole folder on the page. Nothing to install on the computer, and the videos stay there.
  - The current line large on top, all lines below it, tap a word for its definition; cards get the line's audio
    cut from the file and its picture.
  - Subtitles from the video's folder, from Jimaku, from this device, or dropped on the page, with the video
    player's sync tools: to the audio, to another subtitle, or by hand. Synced lines are kept for each video.
  - The study language's audio track is picked by itself; switch it from either side.
  - This device's volume keys, and a button in the top bar, set the volume on the computer.
  - The page lists the folder's episodes, lets you browse its subfolders, and remembers in that browser what you watched and where you
    stopped.

### Changed
- The Sync panel shows its timing tools once the video has subtitles, and a sync goes on while you look at another tab.
- The *Settings* tab is now **More**: remote control on top, all the settings right below.

## [0.22.0] — 2026-12-26

### Added
- **Korean** as a study language. Pick it on first launch or in *Settings → Language*.
  - **Lookups that undo Korean grammar**: tap any word and its particles, verb endings, honorifics and
    contractions come off, irregular verbs included (*추워서* → 춥다, *학교에서는* → 학교). The popup names
    each ending it removed. The likeliest reading of an ambiguous form comes first (*나는* → I, not flying).
  - **Pronunciation in Hangul**, as Korean dictionaries write it: 국물 [궁물], also for the form in the
    text (받을까요 [바들까요]). **Hanja** beside the headword and on cards.
  - **One-tap dictionaries**: the National Institute's learner's dictionary with English or ten other
    languages, three monolingual dictionaries, pronunciations, two frequency lists and Wiktionary.
  - **Word audio** by native speakers from KoreanClass101, then Wiktionary and Lingua Libre.
  - **Korean OCR models** (21 MB) for games, videos, comics and page photos.
  - **Public library**: 148 Korean classics by 28 authors, in five levels with a TOPIK hint.
- **Webtoons and manhwa** in the comic reader: tall strips in a `.cbz` are cut where the art is calm and
  scroll as one seamless page. Webtoons keep their own reading mode, apart from paged comics.

### Fixed
- Anki fields with non-Latin names can be matched by name (한자 receives the Hanja).

## [0.21.0] — 2026-12-22

### Added
- **Kanji pages**: with KANJIDIC installed, the kanji of a looked-up word are underlined in the
  popup. Tap one to see its meanings, on and kun readings, stroke count, school grade and newspaper
  frequency; ← goes back to the word. Any Yomitan kanji dictionary works, and *Settings →
  Dictionaries* now labels them ([#6](https://github.com/WilsonNet/droid-sentence-miner/issues/6)).
- **Hear the word**: a speaker beside the reading in the lookup popup plays its pronunciation, one
  for each reading when there are several. Your local audio collection comes first, then the online
  sources. When a reading has several recordings (two pitches, several speakers), they appear as a
  line of chips to pick from.

### Changed
- **Settings → Dictionaries** is easier to read on a phone. Your dictionaries come first as compact
  rows: drag to reorder, switch on or off, tap a name for its description, version, *Move to top*
  and *Delete* (which now asks first). *Update all* installs every new version at once. Below them
  are only the recommended dictionaries you don't have, with their full descriptions in larger type.
  A tablet held sideways shows both side by side.
- **Public library** has more than 130 books in every language: Japanese 141 (was 55), English
  135 (was 65), German 138 (was 33), French 150 (was 51). The easy levels grew the most. Starter
  and Easy now hold 51 Japanese, 53 English, 36 German and 29 French books: picture books, folk
  tales, fables, school readers and children's classics. New masters include Shimazaki Tōson,
  Tanizaki, Izumi Kyōka and Kōda Rohan, Henry James, Lessing, Rilke, Gerhart Hauptmann,
  Gottfried Keller and Racine. Catalogs update from the website, so older app versions get them
  too.
- When a lookup finds nothing, the popup now says which study language it searched ("Nothing in
  your German dictionaries"). If the word is written in another language's script (Japanese
  subtitles with German set by mistake), it offers *Switch to Japanese*, and the popup then picks
  the word again and looks it up in the new language.

### Fixed
- With German set as the study language, tapping Japanese text (a video subtitle) selected the
  whole run of kana and kanji as one word. A word no dictionary lists now only grows over letters
  of the study language's own script.

## [0.20.0] — 2026-12-17

### Added
- **Public library** in the Books tab: free classics written in your study language, picked by
  hand and sorted in five levels, from your first native book to the great masterpieces. Tap
  *Get* and the book is downloaded, turned into an ebook and added to your library in a few
  seconds. Only originals, never translations.
  - Japanese: 55 books from Aozora Bunko (vertical text, furigana, old kanji fixed). English: 65,
    German: 33, French: 51, from Project Gutenberg and Wikisource.
  - Levels show a JLPT or CEFR hint (N4 to N1+, A2 to C2). Each book says why it sits at its
    level: sentence length, how many words are common ones (kanji load for Japanese), length and
    reading time.
  - A pick of the day, author pages with each author's works from easiest to hardest, women
    authors in every language, and summaries in the language and in English.
  - Search covers the curated books and the whole of Aozora Bunko, Gutenberg or Wikisource.
  - Catalogs update from the website without an app update.

## [0.19.0] — 2026-12-17

### Added
- **Ebook reader** for DRM-free EPUB and HTMLZ books, modelled on ttsu reader. Books are imported
  from files or Google Drive (several at once) and kept in a library with covers, progress and a
  *Continue reading* card.
  - Vertical (tategaki) or horizontal text: the book's own direction, or forced either way.
  - Page turning or continuous scrolling. Drag a page and it follows your finger, the next one
    sliding in beside it, also in vertical text, where pages lie right to left. Let go past a fifth
    of the page or flick to turn; anything less springs back. A touch on a sliding page catches
    it. A long press then a drag turns the page too (it no longer selects text). Pulling past the
    first or last page gives a little and springs back. Tapping the page edge or the volume keys
    slides the page as well.
  - **Pinch to change the text size**, in pages or scrolling: the page grows or shrinks under
    your fingers with the size it will land on shown at the top (a light tick per step), and on
    release the book is laid out at that size, still at the same place.
  - Books open in about a second (a 300,000-character novel took about 6 s).
  - Looking up a word is quicker: the popup is ready about 0.3 s after the finger lifts, where it
    took about a second. The word under the finger is found while it is still on the page, and
    only the text around it is searched instead of the whole paragraph.
  - Four page themes (Paper, Sepia, Dusk, Night), Mincho or Gothic, and text size (12–44),
    line spacing and margin sliders. Furigana can be shown, faint (revealed on tap) or hidden.
  - Tap any word to look it up in the same popup as everywhere else. *+ Anki* mines it with its
    sentence (furigana left out) and the book's cover as the picture.
  - Position is counted in characters, as in ttsu, so it survives font and layout changes. The
    bars show percent, characters and pages, with a slider to jump anywhere.
  - Contents sheet with the table of contents, a bookmark, and reading statistics: time read,
    characters read and characters per hour. The library shows today's reading time and characters.

### Changed
- **Navigation, phones:** Home · Video · Read · **Snap** · Texts · Settings. *Read* holds Books
  and Manga behind a switch at the top and opens the one used last. *Snap* is a camera button,
  not a tab: one tap opens the camera, and the photo opens as a paper page to look words up and
  mine them, so it works with one hand on a train.
- **Navigation, tablets:** the rail keeps Manga and Books as separate destinations, with *Snap* at
  the top of the rail.
- The manga library's import button says *Drive* (with the cloud icon): "Google Drive" was cut
  to "Google …" on small phones and with large text.
- The Book tab is now the ebook library. Photographing a paper page (the old Book mode) is the
  *Snap* button, and *Books* takes you back to the library.

## [0.18.0] — 2026-12-15

### Added
- **Supaidex** is now a one-tap dictionary under *Settings → Dictionaries* (Japanese): a
  free, open-source monolingual Japanese dictionary made for learners, AI-generated from
  Jitendex (211,900 entries, 37.5 MB), downloaded from the Supaidex site. Its description
  explains that it is AI-generated and recommends pairing it with Jitendex or another
  dictionary because AI definitions can be imprecise. The *Add more dictionaries* list now
  shows each dictionary's description and size, not just its name, and every dictionary's
  description was rewritten from its source documentation (EDRDG, Jitendex, wty,
  MarvNC/Pixiv, Jiten, Kuuube/JPDB & BCCWJ, Kanjium, EDRDG KANJIDIC2) instead of generic
  one-liners. Dictionary descriptions are capped at two lines with an ellipsis so rows stay
  compact on tablets.

### Changed
- **Interactive setup guide on Home.** Replaced the static *Getting started* box with an
  interactive *Setup guide* that tracks dictionaries, OCR model download, Anki connection and
  overlay permission, with one-tap actions and a dedicated **Download game OCR model** step
  (`meikiocr`, 31 MB for Japanese; `PaddleOCR` language pack for English/German/French) explaining
  the precision improvement over the built-in reader. Once all steps finish, it collapses into a
  compact *Setup complete* card at the bottom.

## [0.17.2] — 2026-12-13

### Fixed
- **Most common reading and word shown first in lookups.** Lookup results now group by headword
  and rank headwords by shortest deinflection chain, your highest-priority frequency dictionary
  (e.g., JPDBv2㋕), dictionary popularity/archaism tags (such as Jitendex's `★` and
  `priority form`), secondary frequency dictionaries, exact form match, and per-dictionary
  scores — matching Yomitan so monolingual dictionaries listed first (e.g. 広辞苑) no longer put
  obscure 50-音 readings ahead of the common word (一人 → ひとり, 風 → かぜ, ある → 有る),
  while still keeping your dictionary priority order inside each entry for `{glossary-first}`.
- **Kana lookups show frequency and pitch metadata.** Looking up a word in kana (such as とる or
  じゃきょうと) now fetches frequency and pitch rows keyed by the matched kanji headword (取る,
  邪教徒) and matches katakana/hiragana readings equivalently.

## [0.17.1] — 2026-12-13

### Added
- **Local audio** (*Settings → Advanced*). Point the app at a
  [local-audio-yomichan](https://github.com/yomidevs/local-audio-yomichan) collection (its
  `user_files` folder: `entries.db` next to one `<source>_files` folder per source) and cards take
  the word's pronunciation from it first, offline, in about 30–70 ms instead of 1–8 s from the web.
  Sources are whatever the collection holds, in the order its index was built (a `config.json` in
  the folder can rename or move them), so collections for any language work; each study language
  has its own folder. The folder is read where it is (only its index is copied), so one copy serves
  the Anki add-on, GoldenDict-ng and other apps. *Serve to Yomitan on this device* answers the
  add-on's `http://127.0.0.1:5050/?term={term}&reading={reading}` URL, so Yomitan in a mobile
  browser plays the same files. *Try a word* plays what a card would get. No recordings are
  included with the app.

## [0.16.1] — 2026-12-12

### Fixed
- **Words written in katakana for effect are found** ([#5](https://github.com/WilsonNet/droid-sentence-miner/issues/5)).
  Games and manga often write native words in katakana (ハナシ, カワイイ, スゴイ): tapping ハナシ
  selected only ハ. Like Yomitan, katakana is now also looked up as hiragana (ハナシ → 話, ハナシテ →
  話す, ー read as its vowel), and hiragana as katakana (てれび → テレビ).

## [0.16.0] — 2026-12-12

### Added
- **Pick which frequency lists go on cards.** *Settings → Anki → Frequency → On cards* lists your
  frequency dictionaries. Untick the ones you don't want: the card's Frequency, FreqSort and the
  added list use only the ticked ones, while the lookup popup keeps showing every list. With all
  ticked (the default), dictionaries you install later are included too.

### Fixed
- *Settings → Dictionaries* showed **JMdict English** and **KANJIDIC English** as not installed
  after installing them (their dictionaries are titled *JMdict [date]* and *KANJIDIC [date]*).

## [0.15.0] — 2026-12-12

### Added
- **Word frequency, like Yomitan** ([#4](https://github.com/WilsonNet/droid-sentence-miner/issues/4)).
  Install a frequency dictionary and the lookup popup shows how common each word is, one chip per
  dictionary under the pitch graph (*JPDBv2㋕ 184, 13390㋕*). Three free lists that Yomitan
  recommends are now one-tap installs in *Settings → Dictionaries*: **JPDBv2㋕** (anime, dramas,
  novels, games), **Jiten** (jiten.moe, updated regularly) and **BCCWJ** (written Japanese).
  Any other Yomitan frequency dictionary works too. A row that has its own reading counts only for
  that reading, as in Yomitan (方 read ほう and 方 read かた get different numbers).
- **Frequency on cards.** Note types with a **Frequency** field get Yomitan's `{frequencies}` list,
  and a **FreqSort** field gets `{frequency-harmonic-rank}`, the number to sort new cards by. This
  is what Lapis and other recent decks use. *Settings → Anki → Fields* can also send them to fields
  with other names (*Frequency list*, *Frequency sort rank*).
- **Also add the frequency list to another field.** *Settings → Anki → Frequency* puts the list
  before or after the glossary, sentence, reading or source, for note types without a frequency
  field. It is off by default.
- Lapis cards: the glossary now goes to **MainDefinition** and the reading to **ExpressionReading**.

### Changed
- In the *All dictionaries* glossary modes, the card's glossary no longer begins with a line of
  frequencies. To keep a frequency list in the glossary, turn it on in *Settings → Anki → Frequency*.

## [0.14.0] — 2026-12-10

### Added
- **PDF comics in the Manga tab.** *From files* and *Google Drive* now take `.pdf` comics as well
  as `.cbz`. Each page is drawn from the PDF on the device and works like a `.cbz` page: tap words,
  OCR (Google Lens, on-device), *Prepare OCR*, panel crops for Anki. Password-protected PDFs are
  refused with a message.

### Fixed
- **French, English and German comics: short words in bubbles are no longer dropped.** The OCR
  cleanup threw away every small text box, so a bubble lost lines like « ÇA NE », « DE » or « MAIS ».
  Now only stray single letters are dropped.
- **French, English and German comics open left to right.** Until you pick a direction in *Reader
  settings*, the reader follows the study language: left to right for spaced languages, right to
  left (manga) for Japanese.

## [0.13.1] — 2026-12-08

### Fixed
- **Shared sentences: every word can be looked up** ([#3](https://github.com/WilsonNet/droid-sentence-miner/issues/3)).
  When you shared a sentence, only the first few words had buttons, and the last button could be
  squeezed until its letters stacked. Now the dialog shows the whole sentence, and you tap any word
  in it to look it up. The card still gets the full sentence.
- Sharing a longer version of a sentence you shared before no longer reuses the older, shorter text.

## [0.13.0] — 2026-12-08

### Added
- **Video player with subs2srs-style mining.** A new *Video* tab plays your episodes with mpv
  (the same engine as mpv-android: hardware decoding, every container and codec, styled
  subtitles). The app draws the Japanese subtitle line itself, so you can tap any word to look it
  up. *+ Anki* makes a card with the line as the sentence, the line's audio cut straight from the
  file and the paused frame as the picture. It also has asbplayer/mpvacious tools:
  - a scrolling list of every line; tap one to jump to it
  - *Auto-pause* at the end of each line
  - replay / previous / next line from a small subtitle dock above the seek bar (on a phone it
    shares one row with play/pause), and on a keyboard (A / D / R, ← →, Space)
  - a subtitles on/off switch in the same dock (or V) for listening without text: switch it on
    to mine a word, then off again. Stepping lines keeps hidden subtitles hidden
  - adjustable padding for the card audio
  - picture-in-picture
- **Subtitle sync, four ways.**
  - *Sync to audio* matches the lines to the episode's speech. It finds the global offset,
    framerate mismatches (25 vs 23.976 fps) and the jumps left by commercial breaks or a cut
    opening, in about 3 seconds for a 24-minute episode.
  - *Sync to another subtitle* uses a correctly timed file (for example the English track) as the
    reference.
  - *±100 ms / ±1 s* steps.
  - *Previous / Current / Next line to now* moves one line to the current moment, optionally only
    from that line on, to fix the part after a commercial break.
  - Synced timings are saved with the episode, and every automatic sync can be undone.
- **Video library.** Episodes are grouped by series, with thumbnails, a "Continue watching" row,
  progress bars, watched marks and the subtitle status of each episode.
  - *Add videos* opens the system picker. Pick from the device, or from Google Drive through the
    Drive app in the picker's side menu: Drive videos are copied to the tablet with a progress bar.
  - Subtitles picked together with the videos pair with them by file name.
- **Jimaku subtitles (bring your own key).** *Find subtitles on Jimaku* searches jimaku.cc by
  series and episode (anime and live action) and downloads `.srt`/`.ass` files, unpacking `.zip`
  archives. The key is stored encrypted under *Settings → Jimaku*.
- **"Open with" for video files.** Any app can open a video in the player.
- TV-caption half-width katakana (ﾄﾞﾓﾝ) is shown and mined as normal katakana, and speaker labels
  like (竜也) are left off the card's sentence.

## [0.12.0] — 2026-11-27

### Added
- **Manga text re-lettered like print.** The *Paper* overlay (was *Light*) now letters each bubble
  in the face manga is printed in, Mincho kana with Gothic kanji, on a patch that takes the
  bubble's own paper tone. A white bubble stays white, an old scan keeps its yellow, and a black
  flashback bubble gets light letters. Vertical text uses proper vertical forms: ー, …, small
  kana, brackets, and `!!`/`!?` side by side in one cell. Turn AI upscaling on for the art without
  it blurring the text. *Ink* (was *Dark*) gives dark patches for night reading. Taps and
  highlights land on the re-lettered characters.
- **Text sheet.** The top bar's text button (was the eye icon, which only cycled styles) opens
  everything about the page's text in one place. *Edit boxes* and *Re-read page* sit at the top.
  Below them: the style tiles (Clear, Paper, Ink, Off); *Manga*/*Gothic* typeface;
  *Regular*/*Bold*/*Heavy* weight; size (70–160 % of the page's own lettering); *Paper texture*
  (uneven ink in the letters); and *Hide sound effects*. The sheet opens half-way over a faint
  scrim, so the page above it shows each change live. *Tap to turn pages* moved to *Reader settings
  → Layout*.
- **Sound effects stay part of the art.** On-device manga OCR no longer puts boxes on drawn sound
  effects (ドドド, ガシャ): lines outside every detected bubble or narration region that have no
  kanji are marked as sound effects and hidden. On the test pages this cut stray boxes from 28 to 5
  with no dialogue lost. On 12 unseen pages it hid 42 blocks, none of which mokuro read as dialogue.
  *Hide sound effects* (default on) shows them again. In *Edit text boxes* they get an amber dashed
  outline, and a *Sound effect* switch in the box editor hides or restores any box. Re-read a page
  (⋮ → *Re-read this page*) to apply this to pages read before.

### Fixed
- On small phones the bottom tabs no longer cut their names ("Setting"): when the six names
  don't fit the width or a large font size, only the selected tab shows its name. A phone held
  sideways now gets the bottom tabs instead of a side rail that hid *Settings* off screen.
- Typing in a Settings field (API key, AnkiConnect URL…) no longer pushes the page's top bar under
  the status bar: the page now shrinks above the keyboard instead of sliding up.

## [0.11.0] — 2026-11-20

### Added
- **AI explanations (optional, off until you turn them on).** Turn them on from the new *AI
  explanations* card on Home, which then shows the setup that's left. An ✦ button in the lookup popup asks for a grammar breakdown of the
  sentence, focused on the word you tapped (its form, the patterns around it, a natural
  translation). Two ways: **AI app** opens Gemini with the prompt already typed (Claude, ChatGPT
  and others through the share sheet, prompt also copied) — free, nothing to set up; **API key**
  streams the answer into the popup from Google Gemini (free tier), Groq, Cerebras, Mistral,
  OpenRouter, OpenAI, Anthropic, DeepSeek, xAI, OpenCode Go, Ollama Cloud, Ollama on your computer, or any
  OpenAI-, Anthropic- or Gemini-compatible endpoint. Keys are stored encrypted. Free keys without a
  credit card: Google Gemini (AI Studio) and OpenRouter's free models — both ready as soon as the key
  is pasted.
- **Editable prompts**: *Grammar*, *Translate* and *Word nuance* built in, add your own, with
  `{word}`, `{sentence}`, `{lemma}`, `{reading}`, `{definition}` and `{language}` placeholders.
  Edited built-ins can always go back with *Restore original*.
- **AI answers on cards**: an answer you opened goes after (or before) the glossary, or into its own
  field (*Grammar* / *AI Explanation*, or any field set to *AI explanation* in *Settings → Anki →
  Fields*). Mining never calls the AI by itself.
- **Opt-in, one switch**: while AI is off (the default) there is no AI button anywhere and nothing is
  sent; the same switch is on Home and in *Settings → AI explanations*.
- **AI errors that say what to do**: no connection, refused key, model needs credits, free-tier limit,
  provider busy or slow each get their own message with only the buttons that help (*Try again*,
  *Open AI settings*), and *Ask Gemini* always works. *Send a test* in settings uses the same messages.
- **Models that move on**: model lists come live from the provider, defaults are aliases
  (`gemini-flash-lite-latest`, `openrouter/free`), and a retired model is replaced by the best one the
  provider still lists — the popup says so and keeps going.

## [0.10.0] — 2026-11-20

### Added
- **French.** Pick it as your study language: lookups of words and phrases (*pomme de terre*,
  *est-ce que*), elided words (*l'homme*, *qu'il*, *j'aime* — with ' or ’), conjugations
  (*mangeait → manger*, *suis → être*, *finissaient → finir*, *commençait → commencer*), plurals and
  agreement (*chevaux → cheval*, *heureuse → heureux*), IPA, the noun's gender on the card (un/une),
  word audio from the French Wiktionary's own recordings (Lingua Libre speakers, `Fr-…ogg`), and OCR
  clean-up for « guillemets », NBSP before punctuation, detached apostrophes (*l' homme*) and words
  hyphenated across lines (*dit- il* stays *dit-il*).
- **French dictionaries in one tap**: Wiktionary French → English (495,000 entries, with conjugated
  forms) and French IPA (recommended), Wiktionary French (monolingual, 77 MB) and its IPA, and small
  French → Portuguese / Spanish / German / Italian / Russian / Chinese / Japanese / Korean glossaries.
- **French pronominal verbs and ALL-CAPS text**: *s'appelle* opens *s'appeler* first (then
  *appeler*), and *m'appelle*/*t'appelles* also try the *s'…* headword; stem-changing verbs resolve
  (*lève → lever*, *répète → répéter*, *appelle → appeler*); unaccented capitals get their accents
  back (*ETE → été*, *ECOLE → école*, *ETAIT → être*).
- **French OCR**: the optional OCR pack (the English one: PaddleOCR, its recognizer reads every French
  letter, œ and « ») reads French subtitles with 2.1 % character / 2.9 % word errors vs the built-in
  reader's 3.6 % / 14.3 % (80 TEDx caption frames, Xiaomi Pad 7).

- **German: separable verbs and compounds** (*Settings → German lookups*, both on, each can be
  switched off): tapping *stehe* in "Ich stehe früh auf" also shows *aufstehen* (the particle must
  end the clause, so "Ich stehe auf dem Tisch" stays *stehen*); a compound no dictionary lists
  (*Fensterputzmittel*) shows its parts (*Fenster* + *Putzmittel*).

### Changed
- **Settings only show what your study language uses**: a lookups card for languages that have
  options (German), the ML Kit two-pass switch only while ML Kit reads your language, word-audio
  text naming your language's sources, the custom audio URL's `{reading}` only for Japanese, and
  the manga reader's on-device *Manga OCR* models (Japanese-only) hidden for other languages
  (a stored choice falls back to *Auto*).
- **Composable lookup engine**: languages are built from a shared toolkit (`lang/kit`: scanner,
  suffix-rule tables, part-of-speech masks, case forms, OCR text helpers) and pick the engine's
  optional steps (`LookupFeature`: form-of entries, homograph separation, grammar-noise skip,
  kanji info). English, German and French now share one scanner and rule engine; lookups are
  unchanged (re-checked on device in all four languages).
- **Inflected-form entries open their lemma** (French, German, English Wiktionary dictionaries): an
  entry that only says "imperfect of *manger*" is replaced by *manger*'s own entry with that
  inflection, like Yomitan — so irregular forms (*suis → être*, *ging → gehen*) get the real
  definition, and the card is for the dictionary form. Chains are followed two levels with every
  step shown (*allées* → plural feminine of *allé* → past participle of *aller*).

### Fixed
- **Sharing an unknown word** (text selection → *Droid Sentence Miner* → *Look up*) looked up its
  first 12 characters, a Japanese fallback; spaced languages now look up the whole first word.
- **Homographs with the same headword were merged** (English, German, French): Wiktionary
  dictionaries number every entry 0, so *suis* (être / suivre) showed only one of them.
- **IPA with combining marks** (French nasals *ɔ̃*, *ɑ̃*) drew the tilde beside the letter on
  HyperOS: the popup's IPA line now uses a serif font that has both.

## [0.9.1] — 2026-11-16

### Fixed
- **No more white halos around lines with AI upscaling**: the AI page was shrunk to the screen with
  a filter that could ring, and the network brightened pixels beside dark strokes. Both are clamped
  now (sharpness is kept: SSIM 0.819 vs 0.712 for a plain stretch on the test pages).

## [0.9.0] — 2026-11-16

### Added
- **On-device manga OCR** (*Reader settings → Manga OCR engine → Download manga OCR models*, 34 MB):
  PP-OCRv6_manga (a PaddleOCR line detector + recognizer trained on manga, vertical and horizontal
  text) plus a speech-bubble detector that groups each bubble's columns. Offline, ~0.4–1 s per page
  on a Xiaomi Pad 7, and on a hand-checked set of 99 bubbles (One Piece, Berserk) it reads 84–88
  bubbles exactly — Google Lens read 65, ML Kit 21, a desktop mokuro run 89. *Auto* uses it once
  downloaded; taps land on the right character (per-glyph boxes).
- **Crisper manga pages** (*Reader settings → Image*, on by default): a page filter that turns grey
  or yellowed paper white and ink solid black, resizes the page to your screen with a sharp Lanczos
  filter instead of a soft stretch, and sharpens line art with AMD's contrast-adaptive sharpening
  (CAS). *Off* / *Soft* / *Crisp* / *Strong*. Black-and-white pages are kept as one grey channel, a
  quarter of the memory. ~0.15 s per page on a Xiaomi Pad 7, prepared ahead while you read.
- **AI upscaling** (*Reader settings → Image*, on by default): low-resolution pages (drawn at 1.2×
  their size or more) go through Anime4K's Restore + 2× CNNs (MIT, 74 KB, bundled — no download)
  before the filter. On blurred, half-size test pages it recovers twice the edge sharpness of the
  old stretch (SSIM 0.82 vs 0.71); about 0.8 s for a black-and-white page on the Pad 7, prepared
  for the next pages so turning a page is instant. The page shows the quick filter first if the AI
  copy isn't ready. OCR always reads the original page.

### Changed
- **Google Lens pages are grouped by the bubble detector** when the models are downloaded: 71 of 99
  bubbles exact instead of 65 (thin kana columns next to kanji were dropped as furigana, and
  bubbles split in two).
- *Prepare OCR for all pages* redoes pages read by another engine than the selected one (mokuro
  and hand-edited pages are kept), so switching engines and preparing the volume upgrades it.
  A 227-page volume takes under 2 minutes on-device.
- The reader's engine choice is a list (*Auto*, *Manga OCR*, *Google Lens*, *ML Kit*) with one line
  on each; the page label shows *Manga OCR* / *Lens* / *ML Kit* / *Mokuro*.
- **Tidier on phones** (checked at Galaxy S24 size, 360 dp wide):
  - Reader top bar: back, title, text-overlay toggle and a ⋮ menu (*Re-read this page*, *Edit text
    boxes*, *Reader settings*), so the volume title and page label fit on one line each.
  - Reader settings: segmented buttons for layout, page order, text boxes and tap zones instead of
    wrapping chips; whole rows toggle their switch; grouped as Layout, Text & taps, OCR, Anki &
    loading.
  - Manga shelf shows two volumes per row, the import buttons stay on one line, and the cover badge
    only appears for *Mokuro* or a running full-volume OCR.
  - The Texts tab has a title like the other tabs; its *Auto OCR text areas* button is visible
    again; Home's test buttons no longer wrap; settings switches keep a gap from their text and the
    auto OCR interval slider lost its row of tick dots.
  - The colour theme sets every Material role, so buttons, chips, cards and sheets are green-grey
    instead of Material's default lilac.

## [0.8.0] — 2026-11-16

### Added
- **Manga `.cbz` reader** (inspired by Manatan and Mokuro Reader): read `.cbz` manga volumes from
  local storage (*From files*) or *Google Drive* (*Browse my Drive* or public Drive links/folders),
  displayed on a cover shelf with reading progress and `Mokuro` / `Auto OCR` badges.
- **`.mokuro` support, Manatan-grade Lens OCR & offline fallback:** attaches paired `.mokuro` JSON files
  (side-by-side at import, embedded inside the `.cbz`, or attached later from the shelf menu) for
  instant Manatan/Mokuro-style text boxes. Without `.mokuro`, *Auto* mode uses Google Lens (the same
  backend as Manatan) with automatic offline fallback to upscaled ML Kit (Japanese) or the downloaded
  PaddleOCR pack (English/German), filtered and clustered into vertical speech bubbles
  (`MangaOcrGrouping`: page-number/noise/furigana removal and Union-Find column merging). Supports
  per-reader *Auto / Google Lens / On-device* engine switching, background *Prepare OCR for all pages*
  with live shelf progress (`OCR X/Y`), Single-page, Double-page spread (with cover offset), and
  Vertical-scroll reading modes, RTL/LTR direction, Transparent / Readable (Light) / Readable (Dark) /
  Hidden overlays, tap/drag lookup, and inline text-box editing (edit or delete misreads).
- **Interactive panel cropper on *+ Anki*:** when mining from the manga reader (`Crop panel on Add
  to Anki`, on by default), a full-screen cropper opens with *Panel*, *Bubble*, and *Full page*
  presets and corner/edge handles or outside redraw so your Anki card gets only the exact panel or
  speech bubble you want instead of the whole page.

### Changed
- **Home screen floating overlay controls & getting started instructions:** Replaced the confusing "Scan now" button on the home screen with in-app floating bubble mode selection (*Quick lookup* vs *Scan region*). When the overlay is running, the button now reads *Stop floating bubble*. Added prominent tips clarifying that the user should switch to their game or app before tapping the bubble, and that holding (long-pressing) the floating bubble opens the full menu (Auto OCR, text areas, live text window, and audio options).

### Fixed
- **Manga reader accidental page turns on word lookup:** consuming pointer-up events on text-box taps, expanding hit-slop/nearest-glyph bubble fallback, and narrowing tap zones prevent tapping a word inside a speech bubble from turning the page.

## [0.7.0] — 2026-11-09

### Added
- **German.** Pick it as your study language: lookups of words and phrases (hyphenated compounds
  like *E-Mail*, capitalized nouns, ALL-CAPS game text), inflections (*ging → gehen*, *gemacht →
  machen*, *aufgemacht → aufmachen*, *anzufangen → anfangen*, *schnelleren → schnell*), IPA, word
  audio from Wiktionary and Lingua Libre recordings, and OCR clean-up for „quotes“ and words
  hyphenated across lines.
- **German dictionaries in one tap**: Wiktionary German → English (600,000 entries, with inflected
  forms) and German IPA (recommended), Wiktionary German (monolingual) and its IPA, and small
  German → Portuguese / Spanish / French / Italian / Russian / Chinese / Japanese / Korean
  glossaries. Which is which: [docs/dictionaries.md](docs/dictionaries.md).
- **Anki per language.** Deck, note type and tags are kept per study language
  (Japanese keeps your current settings). English and German get their own note types and decks
  (*Droid Sentence Miner (English)* in *Droid Sentence Miner::English*, same for German): an
  *IPA* field instead of Reading, no pitch graph, and for German a *Gender* field with the noun's
  article (der/die/das).
- **Leave contents out with *Nothing*.** In *Settings → Anki → Fields*, a field set to *Nothing*
  now also means that content isn't fetched at all (no word audio download, no sentence clip, no
  screenshot) — handy for simple word + sentence + glossary cards.
- **What's new**: after an update, a one-time dialog shows what changed since the version you had.

### Fixed
- The English OCR models download (*Settings → Language*) failed with "HTTP 404": the pack was never
  published. It is now, and German uses the same pack.
- An Anki note type with a *Sentence Audio* field got the sentence clip even with sentence audio
  turned off.
- Small one-tap dictionaries show "<1 MB" instead of "~0 MB".
- Word audio prefers the recording spelled exactly like the word (*De-Haus* before *De-haus*).

## [0.6.0] — 2026-11-08

### Added
- **Study language: Japanese or English.** A first-run screen asks what you are learning
  (Japanese stays the main focus and is preselected); switch any time in *Settings → Language*.
  Only the chosen language downloads anything: its dictionaries and, optionally, its OCR models.
  Dictionaries of the other language stay installed but are hidden and unused.
- **English support** (requested in #1): lookups of whole words and phrases (*look up*,
  *ice cream*, up to five words), inflections (*running → run*, *happiest → happy*, *wolves →
  wolf*, *looked up → look up*), case folding, IPA pronunciation in the popup and as the card's
  reading, and word audio from Wiktionary and Lingua Libre recordings on Wikimedia Commons (each
  language only queries its own sources: Japanese cards still use JapanesePod101 and Jisho).
- **English dictionaries in one tap**: Wiktionary English (wty-en-en, 1.6 M entries), Wiktionary
  English IPA, and small English → Portuguese / Spanish / German / French / Italian / Russian /
  Chinese / Japanese / Korean glossaries (all Wiktionary via kaikki/wty, updatable).
- **English OCR pack** (*Settings → Language*, 23 MB, optional): PaddleOCR PP-OCRv5 detector +
  PP-OCRv6 recognizer. On game/subtitle-style English it makes about a third of the word errors of
  the built-in reader (WER 3.5 % vs 12.2 %) and runs 2.5× faster on a Xiaomi Pad 7.

### Changed
- OCR clean-up, line joining, the Book tab and the Home/Dictionaries pages follow the study
  language (English keeps spaces and Latin punctuation; Japanese behaves exactly as before).

## [0.5.1] — 2026-10-31

### Changed
- *Settings → Cards → Glossary* lists the default, *First dictionary only*, first.

## [0.5.0] — 2026-10-31

### Added
- **In-app updates.** When a newer release is out on GitHub, Home shows *Update available* with an
  *Update* button: it downloads the APK and opens Android's installer (allow installs from Droid
  Sentence Miner once). Dictionaries, settings and history are kept. *Settings → About* has
  *Check for updates* and a switch to turn the automatic check off.
- **Edit a card before adding it.** Next to *+ Anki* in the lookup popup (and on each headword's
  button) a ✎ opens the card editor: trim the sentence (type, or tap one of its sentences to keep
  just that one — handy for long visual-novel lines) and the sentence audio (waveform, play, one two-handle slider), or drop the audio.
  Works over games and videos too; the keyboard opens there for the sentence.
- **Pick the dictionary for the card in the popup.** Each dictionary's name in the lookup popup is a
  button: the one going on the card shows *✓ On card*, the others *Use on card*. Tap one to put only
  its definitions on that word's card (per headword); tap it again to go back to the setting.
- **Pixiv Light** (MarvNC's Pixiv encyclopedia summaries: anime, games, characters, slang) in the
  one-tap dictionaries. Installs fetch the latest release, and it updates like Jitendex.

### Changed
- **Cards no longer repeat the dictionary name over every definition.** The glossary setting is now
  three-way, like Yomitan's markers: *First dictionary only* (`{glossary-first}`, the new default:
  the dictionary at the top of *Settings → Dictionaries*), *All dictionaries, unnamed*
  (`{glossary-no-dictionary}`) and *All dictionaries, named* (`{glossary}`, the old behavior).
- The audio editor uses one range slider instead of two, with the play button and kept range under
  the waveform.
- The card editor starts with its audio handles on the voice (a line left on screen while you read
  runs on as room noise or, through the microphone, as the game's music: 17.8 s clips came out as
  ~4.5 s), and turns sentence audio off for a silent clip, such as an unvoiced heroine line.
- Mining no longer waits for word audio after the sentence clip: both are fetched at once, and
  word-audio sources get 8 s in total (a word with no audio anywhere held the card for 15+ s).

- **Pitch accent in the lookup popup**: the same graphs the card gets, under each headword.
- **Share sheet**: share text from any app to Droid Sentence Miner to look it up (a short shared
  sentence is scanned for words, not looked up whole), or share a page photo to read it in Book mode.

### Fixed
- Tapping a noun followed by で selected the particle too and looked it up as a "te-form"
  (学校で, 本当ですか, 元気でいて, 象徴ではある): stems can no longer match nouns or entries of
  monolingual dictionaries; inflected verbs and adjectives still do.
- Sentence audio added through AnkiDroid was stored as `….m4a_<n>.mp3`; it is now `…_<n>.m4a`.
- Starting auto OCR over a landscape game with the tablet held upright: the screen-sharing consent
  closed by itself within a second (the dialog rotated the screen), so capture never started.
- Every mined card left its sentence clip file in the app's cache; they are deleted now (and old
  ones on the next card).
- The card editor dims the game behind it, and its audio suggestion no longer stretches to a sound
  long after the line.
- *Trim silence* cut quiet microphone clips down to their loudest syllables (an 8.6 s line kept
  3.8 s): clips are now normalized before they are trimmed.
- A silent clip's waveform was drawn full height, like a loud one.
- In the card editor, a line the game wraps over two rows was split into two "sentences" and
  edited cards kept the wrap as a line break.

## [0.4.0] — 2026-10-29

### Added
- **Install dictionaries from files or Google Drive.** *From files* picks several `.zip`s at once.
  *Google Drive* opens your own Drive through Android's file picker (sign-in stays in the Drive
  app), or takes a shared file/folder link: a public folder is listed, you tick the zips and they
  install one after another. Recent folders are remembered.
- **Dictionary images like Yomitan**: sizes, aspect ratio, em units, monochrome/pixelated,
  collapsed images and captions (Pixiv icons, 広辞苑 photos, 三省堂 symbols). Images load lazily
  from the zip, big ones are downscaled, and mined cards get them as Anki media.
- JMnedict (names) in the recommended dictionaries; drag-and-drop dictionary priority with
  `#1`, `#2` badges. Name dictionaries start at the bottom.
- Project website with docs (`site/`, GitHub Pages).

### Changed
- **Much faster lookups with many dictionaries**: a tap on a new line is 2–3× faster and a second
  tap on the same line 20–40× faster (8 dictionaries, 2.1 M rows; numbers in
  [docs/validation.md](docs/validation.md)).
- Imports run on an app-wide queue: leaving the page or rotating no longer cancels them, and
  recommended installs and updates share the queue. Reading a picked file shows its progress.
- Definitions have more padding, and each dictionary's section is set off by a divider.
- The Dictionaries page scrolls as one list.

### Fixed
- Big monolingual dictionaries (広辞苑, 大辞林) crashed the app while importing (out of memory):
  banks are now streamed.
- A cancelled import or update could leave a dictionary with 0 terms (seen with JMnedict).
- Leftover zips from interrupted imports and downloads are cleaned up.
- Long lines no longer risk exceeding SQLite's 999-argument limit on Android 10 and older.

## [0.3.0] — 2026-10-26

### Added
- Automatic update checks and one-tap updates for Jitendex and any Yomitan dictionary with an
  `indexUrl`, keeping priority and enabled state.
- Yomitan structured-content data attributes, tag colors and Jitendex CSS in the popup and on cards.
- Calibrated speaker-correction EQ for the microphone fallback (*Calibrate* in Settings).
- Max height for card pictures (default 462 px, aspect ratio kept).

### Changed
- meikiocr uses about half the CPU per read; static screens no longer cost CPU or memory churn.

### Fixed
- Screen-sharing consent no longer pulls the app in front of your game.

## [0.2.0] — 2026-10-24

### Added
- **Quick lookup** bubble mode: box a word, the definition pops up next to it.
- Screenshots through an accessibility service, so quick lookups don't ask for screen sharing
  every session.
- One *+ Anki* button per headword, like Yomitan.
- *Settings → Anki → Fields* to map note type fields; deck and note type dropdowns.
- Live text window: tap a word for the in-place popup; the Live button starts/stops auto OCR.
- Mic fallback compressor; louder normalized clips (−14 dBFS with a soft limiter).

### Changed
- meikiocr 2–2.7× faster with shorter detector and any-width recognizer cuts.
- Debug builds are labelled "Droid Sentence Miner (Dev)".

### Fixed
- The bubble stays on screen across rotations; capture reads the screen size when it starts.

## [0.1.0] — 2026-10-22

First release.

- Popup OCR with Yomitan dictionaries and Anki mining (AnkiDroid API or AnkiConnect).
- Auto OCR with text areas, consensus text and the *Texts* log; replay-buffer sentence audio.
- Game-trained meikiocr as the default engine (ML Kit as fallback).
- Screen dictionary: tap the real on-screen text in any app.
- Live text window with history, resize, compact and fullscreen modes.
- Book mode for photos of printed pages and manga, with an overlay reader.
- Word audio and pitch accent graphs like Yomitan; one-click Kanjium pitch dictionary.
- Microphone fallback for apps that block audio capture; typewriter-text handling for visual novels.
- Tablet/landscape layout with a navigation rail.

[Unreleased]: https://github.com/WilsonNet/droid-sentence-miner/compare/v0.22.0...HEAD
[0.22.0]: https://github.com/WilsonNet/droid-sentence-miner/compare/v0.21.0...v0.22.0
[0.21.0]: https://github.com/WilsonNet/droid-sentence-miner/compare/v0.20.0...v0.21.0
[0.20.0]: https://github.com/WilsonNet/droid-sentence-miner/compare/v0.19.0...v0.20.0
[0.19.0]: https://github.com/WilsonNet/droid-sentence-miner/compare/v0.18.0...v0.19.0
[0.18.0]: https://github.com/WilsonNet/droid-sentence-miner/compare/v0.17.2...v0.18.0
[0.17.2]: https://github.com/WilsonNet/droid-sentence-miner/compare/v0.17.1...v0.17.2
[0.17.1]: https://github.com/WilsonNet/droid-sentence-miner/compare/v0.16.1...v0.17.1
[0.16.1]: https://github.com/WilsonNet/droid-sentence-miner/compare/v0.16.0...v0.16.1
[0.16.0]: https://github.com/WilsonNet/droid-sentence-miner/compare/v0.15.0...v0.16.0
[0.15.0]: https://github.com/WilsonNet/droid-sentence-miner/compare/v0.14.0...v0.15.0
[0.14.0]: https://github.com/WilsonNet/droid-sentence-miner/compare/v0.13.1...v0.14.0
[0.13.1]: https://github.com/WilsonNet/droid-sentence-miner/compare/v0.13.0...v0.13.1
[0.13.0]: https://github.com/WilsonNet/droid-sentence-miner/compare/v0.12.0...v0.13.0
[0.12.0]: https://github.com/WilsonNet/droid-sentence-miner/compare/v0.11.0...v0.12.0
[0.11.0]: https://github.com/WilsonNet/droid-sentence-miner/compare/v0.10.0...v0.11.0
[0.10.0]: https://github.com/WilsonNet/droid-sentence-miner/compare/v0.9.1...v0.10.0
[0.9.1]: https://github.com/WilsonNet/droid-sentence-miner/compare/v0.9.0...v0.9.1
[0.9.0]: https://github.com/WilsonNet/droid-sentence-miner/compare/v0.8.0...v0.9.0
[0.8.0]: https://github.com/WilsonNet/droid-sentence-miner/compare/v0.7.0...v0.8.0
[0.7.0]: https://github.com/WilsonNet/droid-sentence-miner/compare/v0.6.0...v0.7.0
[0.6.0]: https://github.com/WilsonNet/droid-sentence-miner/compare/v0.5.1...v0.6.0
[0.5.1]: https://github.com/WilsonNet/droid-sentence-miner/compare/v0.5.0...v0.5.1
[0.5.0]: https://github.com/WilsonNet/droid-sentence-miner/compare/v0.4.0...v0.5.0
[0.4.0]: https://github.com/WilsonNet/droid-sentence-miner/compare/v0.3.0...v0.4.0
[0.3.0]: https://github.com/WilsonNet/droid-sentence-miner/compare/v0.2.0...v0.3.0
[0.2.0]: https://github.com/WilsonNet/droid-sentence-miner/compare/v0.1.0...v0.2.0
[0.1.0]: https://github.com/WilsonNet/droid-sentence-miner/releases/tag/v0.1.0
