# Features

[← README](../README.md) · [Features](features.md) · [Usage](usage.md) · [Architecture](architecture.md) · [Building](building.md) · [Validation](validation.md) · [Dictionaries](dictionaries.md) · [Roadmap](roadmap.md)

Everything the app does, in detail. The short version is in the [README](../README.md).

- **Study language** — Japanese (the main focus), English, German, French or Korean, picked on first launch and in
  *Settings → Language*. Lookups, OCR clean-up, recommended dictionaries and the Dictionaries page
  follow it; only that language downloads dictionaries and models (other languages' dictionaries
  stay installed, hidden and unused). A lookup that finds nothing names the language it searched,
  and offers to switch when the word is in another study language's script (`lang/LanguageGuess`;
  the popup then re-selects the word with the new language). English: whole words and phrases up to five words
  (*look up*, *ice cream*, *give up on*), suffix deinflection with parts of speech (plural, past,
  -ing, comparative/superlative, -ly, possessive; phrasal verbs inflect their first word), case
  folding, IPA under the headword and as the card's *Reading* (Wiktionary IPA dictionary), word
  audio from Wiktionary recordings on Wikimedia Commons, then Lingua Libre's (each language only
  queries its own word-audio sources), and an optional 23 MB OCR pack
  (PaddleOCR) that reads English game and subtitle text with a third of ML Kit's word errors.
  Until the pack is installed English is read by the bundled ML Kit model.
  German: the same word/phrase scanning (≤ 4 words, hyphenated compounds like *E-Mail*), every
  surface tried as written (nouns are capitalized), lower-cased and Capitalized (ALL-CAPS game
  text); Wiktionary's dictionaries list most inflected forms themselves (*ging → gehen*, *Häuser →
  Haus*) and a fallback deinflector covers regular conjugation, participles (also separable:
  *aufgemacht → aufmachen*), zu-infinitives (*anzufangen*), adjective declension and degrees, noun
  endings. Line-end hyphens are joined (*Wör- terbuch*), „quotes“ read as `,,` are restored. Word
  audio: Wiktionary's `De-<word>.ogg` recordings (standard first, then Austrian/Swiss), then Lingua
  Libre (also files recorded with the article, *das Mädchen*). The optional OCR pack is the English
  one (its recognizer reads äöüß).
  French: the same word/phrase scanning (*pomme de terre*, *est-ce que*); elided articles and
  pronouns are stripped (*l'homme → homme*, *qu'il*, *j'aime*, ' or ’); Wiktionary lists conjugated
  and plural forms, and the popup replaces such "form of" entries with the lemma's entry plus the
  inflection (*suis → être*, *mangeait → manger* — `DictionaryDeinflections`, also for German and
  English Wiktionary); a fallback deinflector covers regular -er/-ir/-re conjugation, participles,
  plurals and adjective agreement. OCR clean-up: « » read as `<<`/`>>`, NBSP, *l' homme*, line-end
  hyphens kept before inverted pronouns (*dit-il*). Word audio: the files on the word's French
  Wiktionary page (`Fr-chat.ogg`, Lingua Libre speakers), then a Lingua Libre search. Gender field:
  un/une. OCR pack: the English one (reads every French letter, œ, « »).
  Korean: every length of a spaced phrase is tried, then whole following phrases, so compounds, idioms (*눈이 높다*) and nouns with
  particles all open; Yomitan's ending rules plus particles, the copula, honorifics, contractions and
  irregular stems are undone and named in the popup; a word's Hangul and Hanja rows are one entry with
  the Hanja in the headword; ambiguous forms are ordered by word frequency. Pronunciation is shown in
  Hangul for the dictionary form and for the form in the text (`KoreanPronunciation`: linking,
  nasalization, tensing, aspiration, palatalization, ㄹ rules). Word audio: KoreanClass101, then
  Wiktionary, then Lingua Libre. The 21 MB OCR pack is required, since ML Kit's bundled model has no
  Hangul.
  German lookup options (*Settings → German lookups*, on by default): separable verbs joined when
  the clause ends in their particle (*Ich stehe früh auf* → aufstehen; *auf dem Tisch* is left
  alone) and unknown compounds split into known parts (*Fensterputzmittel* → Fenster + Putzmittel).
- **Settings per language** — Settings only show what the study language uses: its lookup options,
  ML Kit options only while ML Kit reads it, its word-audio sources, and (manga reader) the
  Japanese-only on-device manga models.
  Dictionaries per language: [docs/dictionaries.md](dictionaries.md).
- **Anki cards per language** — deck, note type and tags are kept per study
  language (Japanese keeps its existing settings). Each language gets its own note type, created
  on the first card: *Droid Sentence Miner* (Japanese: Reading, Pitch graph), *Droid Sentence
  Miner (English)* (IPA instead of Reading, no pitch graph), *Droid Sentence Miner (German)*
  (Gender — the noun's article der/die/das from Wiktionary's gender tags — and IPA), *Droid
  Sentence Miner (French)* (Gender un/une, IPA), in decks *Droid Sentence Miner::English* /
  *::German* / *::French* / *::Korean* (Hanja, and the Hangul pronunciation in IPA). Other note types match the new contents by name
  (*IPA*/*Pronunciation*, *Gender*/*Article*; a *Reading* field takes the IPA).
- **Leaving contents out** — set a field to *Nothing* in *Settings → Anki → Fields* (the mapping
  is per note type): a content no field receives isn't fetched at all (no word-audio request, no
  sentence-clip encode, no screenshot). For simple cards, map only the word, sentence and
  glossary.
- **What's new** — after an update a one-time dialog shows the new version's changelog (every
  release since the last one you saw, up to five); *Got it* dismisses it until the next update.
  Fresh installs don't see it.
- **Interactive Home setup guide** — Home shows a live setup checklist (dictionaries, dedicated
  high-precision OCR model download — `meikiocr` 31 MB for Japanese or the `PaddleOCR` pack for
  spaced languages — Anki connection, and overlay permission) with one-tap actions and download
  progress, collapsing to the bottom once complete.

- **Auto OCR mode** — draw boxes over the game's text areas once (dialogue box, name box,
  subtitles; kept separately for portrait and landscape) and keep playing. The areas are read
  every ~400 ms; each new line is logged with the moment it appeared, the moment it went away and
  a screenshot. Repeated reads must agree before a line counts, and the stored text is the
  consensus of all reads of that line, so fades, typewriter text and OCR noise over moving video
  don't create junk; background signage is filtered out. Visual novel text that types itself out
  a few characters at a time is followed to the end of the line (each frame is compared with the
  last one OCR'd, cell by cell), so lines aren't cut mid-sentence.
- **Screen dictionary (tap the real text, in any app)** — while auto OCR runs, each read is laid
  as an invisible text layer exactly over the subtitles/dialogue on screen (meikiocr's and ML Kit's
  per-character positions). Tap a character in a YouTube hardsub or a game's text box and the word
  covering it lights up with its definition right next to it; hold and drag to select characters.
  The layer is one invisible window per line, fitted to it, so touches elsewhere (a game's
  buttons, the empty part of a text box) still reach the app. Videos are fast, so a
  lookup pauses playback (media key: YouTube and most players) and resumes it when the popup closes;
  if you pause yourself, the layer stays and you can tap word after word. Mining links the
  log line, so the card gets the sentence, screenshot and voice clip.
- **Already in Anki** — like Yomitan, the popup checks your note type for the word: if it already
  has a note the button shows ✓ *In Anki* instead of making a duplicate. A card keeps being added
  if you close the popup right after tapping *Anki*.
- **Tablets and landscape** — tabs move to a side rail and screens sit in a centered column.
- **Live text window** — a floating feed of the lines over the game, updated in real time. Tap
  a word in it and the definition pops up right next to it (same popup as the on-screen text
  layer; mining uses that line's audio and screenshot); hold a line to open it in the full panel. Scroll back through the history (new
  lines only pull it down while you're at the bottom; *Latest* jumps back), drag the corner grip
  to resize, shrink it to a one-line ticker (⌃⌄), or open it fullscreen with big text to read
  back (auto OCR pauses there, since it would cover the game). Size and position are remembered
  per orientation (a big portrait window would cover a landscape video), and so is the mode;
  fullscreen always reopens as the normal window.
- **App focus** — share "A single app" (Android 14+) and pick the game: only it is read, and
  auto OCR pauses while you are in other apps or in Droid Sentence Miner itself.
- **Manga `.cbz` / `.pdf` reader (Manatan / Mokuro style)** — *Manga* (under *Read* on phones) opens a dedicated shelf of
  `.cbz` volumes and `.pdf` comics (pages rendered on the device with `PdfRenderer`) with cover thumbnails, reading progress, and *Mokuro* / *Auto OCR* badges.
  Import from local files (*From files*) or *Google Drive* (*Browse my Drive* or public Drive
  file/folder links); `.mokuro` JSON files selected alongside (same stem), embedded in the `.cbz`,
  or attached later give instant Manatan/Mokuro-style overlays. Raw `.cbz` volumes are read by the
  on-device *Manga OCR* (download once in *Reader settings*, 34 MB: PP-OCRv6_manga lines grouped
  into bubbles by a speech-bubble detector; offline, ~0.4–1 s/page, about as accurate as a desktop
  mokuro run) — until it is downloaded *Auto* uses Google Lens (like Manatan) with offline fallback
  to upscaled ML Kit (Japanese) or the downloaded PaddleOCR pack (English/German/French/Korean). Furigana, noise
  and edge page numbers are filtered out; Lens pages are grouped by the same bubble detector when it
  is installed (else Manatan's Union-Find merge, `MangaOcrGrouping`). Reader settings let you pick
  *Auto* / *Manga OCR* / *Google Lens* / *ML Kit*, download or remove the models, toggle
  *Read ahead*, or batch pre-OCR an entire volume (*Prepare OCR for all pages*, also in the
  shelf menu with live `OCR X/Y` progress; pages read by another engine are redone, hand edits and
  mokuro pages kept). Desktop `mokuro volume.cbz` writes a `volume.mokuro` that imports alongside the
  `.cbz` — still the most accurate option (89 vs 84–88 of 99 bubbles). Inside the reader: Single-page, Double-page spread (with
  *Cover page offset*), and Vertical-scroll modes (tall webtoon images
  are cut into strips at calm rows, `PageStrips`, and scroll seamlessly by default); RTL / LTR direction; *Clear*, *Paper*,
  *Ink*, and *Off* text overlays, picked in the *Text* sheet (top bar text button: style tiles,
  lettering, sound effects, *Edit boxes*, *Re-read page*; it opens half-way, so the page shows each
  change live) with optional box outlines (Clear);
  pinch-to-zoom and pan; narrowed edge / L-shape / off tap zones with nearest-glyph bubble
  fallback so tapping words never turns pages; tap any character to look up or hold-and-drag to
  select; and an inline *Edit text boxes* mode (top bar ⋮ menu, next to *Re-read this page* and *Reader settings*) to fix or delete any box.
- **Re-lettered text (Paper / Ink)** — *Text* sheet: Paper re-letters each
  bubble the way manga is printed (Shippori Mincho B1 kana, bundled as a 0.2 MB kana-only subset
  per weight, with the system Gothic for kanji) on a patch in the bubble's own paper tone, sampled
  around the text. White bubbles stay white (pure white when the page filter whitens paper), and
  dark bubbles get light letters. Ink uses dark patches. Vertical text uses the fonts' `vert` forms
  and sets `!!`/`!?`/two digits in one cell. The text fits the bubble and is never larger than the
  page's own lettering, times the *Size* setting (70–160 %; the patch grows when needed).
  *Typeface* (Manga/Gothic), *Weight* (Regular/Bold/Heavy) and *Paper texture* (ink grain) apply
  to the page as you change them. Taps and highlights use the re-lettered glyph positions,
  so AI upscaling can sharpen the art without the text having to survive it.
- **Sound effects hidden** — the on-device engine marks blocks whose lines lie outside every text
  region of the bubble detector and contain no kanji as sound effects (`MangaSoundEffects`, stored
  as `sfx` on the block). The reader hides them while *Hide sound effects* is on (default). *Edit
  text boxes* shows them with amber dashed outlines, and the box editor's *Sound effect* chip
  hides or restores any box. mokuro needs no such filter: its detector rarely proposes stylized
  lettering.
- **Crisp pages and AI upscaling** — *Reader settings → Image*: the *Page filter* (*Off* / *Soft* /
  *Crisp*, the default / *Strong*) whitens paper, deepens ink, resizes each page to the exact screen
  size with Lanczos (anti-ringing, so black lines on white get no halo) and sharpens with AMD CAS;
  yellowed and sepia black-and-white scans come out pure grey. *AI upscaling* (default on) runs
  Anime4K's Restore + 2× CNNs on pages drawn at 1.2× their size or more (low-resolution scans, phones
  holding big pages don't need it). Filtered pages are prepared for the next two pages while you read;
  OCR, box positions and Anki panel crops always use the original page.
- **Panel cropper before *+ Anki*** — when *Crop panel on Add to Anki* is enabled (default on in
  reader settings), tapping *+ Anki* in the manga lookup popup (or the card editor) opens a
  full-screen interactive cropper with *Panel*, *Bubble*, and *Full page* quick presets, corner/edge
  resize handles, inside move, and outside redraw so the Anki card's picture contains only the
  panel or bubble you want rather than the whole page.
- **Video player (subs2srs / mpvacious / asbplayer style)** — the *Video* tab's library opens
  episodes in a full-screen player built on libmpv (mpv-android's engine,
  `dev.jdtech.mpv:libmpv`):
  - **Playback:** MediaCodec zero-copy decoding with FFmpeg fallback, every container, and exact
    seeks to line starts. Rotation keeps playing without a reload, and it has picture-in-picture.
  - **Subtitles:** the study subtitle is drawn by the app (outlined text), so every character is
    tappable. A tap opens the usual lookup popup and pauses playback, which resumes on close.
    Half-width katakana from TV captions is shown as normal katakana. Without an external file,
    an embedded text track's current line (mpv `sub-text`) is shown instead.
  - **Mining:** the popup's *+ Anki* adds the line (speaker labels and narration brackets removed)
    as the sentence, the line's audio cut from the file (padding set in *Settings*, default
    −150 / +350 ms), and the paused frame (PixelCopy of the video surface, no subtitles or
    controls) as the picture.
  - **Controls:** play/pause in the centre; a subtitle dock above the seek bar with replay line,
    previous / next line and subtitles on/off (on a stage under 480 dp tall — any phone — the dock
    and play/pause share one row under the top bar, clear of the subtitle). *Auto-pause* at the
    end of each line, ±5 s double-tap seek, and keyboard shortcuts (Space/K, ← →, Shift+← → or A/D
    for lines, R/S replay, V subtitles on/off, P auto-pause, Z/X offset).
  - **Subtitles on/off:** hides the study line and mpv's own track, for listening practice; it
    is remembered. Line navigation never turns them back on, so you can step back and re-listen.
  - **Lines panel:** every line in a list beside the video in landscape (it slides in; on a wide
    screen the picture moves over to make room), or under it in portrait. It opens on the current
    line, which is highlighted and followed; tap a line to seek to it.
- **Subtitle sync** — the player's *Sync* tab:
  - **Sync to audio:** a speech-activity signal from the episode (decoded by a headless mpv, about
    2.5 s for 24 minutes on the Pad 7) is matched to the lines. FFT cross-correlation finds the
    global offset and a framerate ratio; an alass-style split pass gives each block of lines its
    own offset, for commercial breaks and cut openings.
  - **Sync to another subtitle:** a correctly timed file is the reference.
  - **Manual:** ±100 ms / ±1 s steps, and *Previous / Current / Next line to now*, optionally
    *only from that line on*.
  - Results show the offsets of each part and can be undone. Edited timings are saved as the
    episode's `.synced.srt`.
- **Remote control (asbplayer)** — *More* → *Remote control*. asbplayer on the computer connects to this
  device over the local network and sends the subtitle lines of the video it plays (Netflix and the other
  sites it supports). It is laid out like the video player: the current line large on top, the line
  list under it (beside it in landscape) following the video, the seek bar and the dock (replay / previous /
  play-pause / next line, subtitles on the computer's screen) at the bottom, under the thumb. A tap on a
  word opens the usual popup and pauses the video, a tap on a time plays from there. Cards go to this
  device's Anki, with audio and picture recorded by asbplayer, the audio brought to the usual loudness. Setup: [usage](usage.md#remote-control-netflix-on-the-computer-lines-on-the-tablet).
- **Remote control (videos on the computer)** — *More* → *Videos on your computer*. The app serves a player page
  to the computer's browser; video files opened there (a file, several, or a folder) play on the computer and are
  controlled here, in the same layout as above with three tabs: *Lines*, *Subtitles* (load, Jimaku, sync to audio
  or another subtitle, offset, line to now) and *Episodes*. The volume
  keys and a top-bar button set the computer's volume; ⋮ has the audio track and *Pause while looking up*. Cards get the line's audio, cut from the file without recording, and its picture. The page works
  alone too: keyboard shortcuts, full screen, next episode by itself, a folder browser with what was watched, and *Continue
  watching*, kept per browser. Setup: [usage](usage.md#videos-on-the-computer-lines-on-the-tablet).
- **Video library** — series shelf, *Continue watching*, episode lists with thumbnails, progress,
  watched marks and subtitle status (none / Japanese subs / synced). *Add videos* uses the system
  picker:
  - Device files are linked in place.
  - Cloud files (Google Drive through the Drive app) are copied into app storage with byte
    progress, so seeking is instant.
  - Subtitles picked together with the videos pair with them by stem, including tags like `.ja`
    and `.jpn`.
  - Per episode: attach a subtitle file, *Find subtitles on Jimaku*, mark watched, or remove.
- **Jimaku** — bring-your-own-key subtitle search on jimaku.cc:
  - Searches by series name and episode number parsed from the file name. Anime is tried first,
    then live action.
  - Results are filtered to the episode, and `.zip` archives are unpacked.
  - The key is stored encrypted, under *Settings → Jimaku* or inline in the sheet.
- **Public library** — under *Books*, a curated shelf of public-domain books written in the
  study language (originals only), in five levels with a JLPT/CEFR/TOPIK hint: Starter (picture books,
  fables) → Easy → Intermediate → Advanced → Expert. Japanese 141 books (Aozora Bunko), English 135
  (Project Gutenberg), German 138 and French 150 (Gutenberg + Wikisource), Korean 148 (Wikisource). *Get* downloads the book,
  converts it to EPUB (Aozora XHTML with ruby, gaiji and chapters; Wikisource pages and subpages)
  and imports it into the ebook library: 0.1–3 s for most books on the Xiaomi Pad 7, ~7 s for a
  seven-chapter Wikisource novel. Pick of the day, author pages (bio, works easiest first, masters
  first, women authors in every language), a book sheet with summaries in the language and in
  English plus the measured reasons for its level (sentence length, common-word coverage or kanji
  load, length and reading time), and a search over the curated books and the whole source.
  Japan's own copyright term (life + 50 for authors who died by 1967) keeps 3 Aozora authors who
  died after 1955; their sheet says where the book may still be protected. Catalogs are bundled and
  refreshed daily from the website.
- **Ebook reader (EPUB, HTMLZ)** — the *Books* library (under *Read* on phones) imports DRM-free
  EPUB 2/3 and calibre HTMLZ books from files or Google Drive, with covers, progress and a
  *Continue reading* card. Modelled on ttsu reader:
  - The whole book is one document, and the position is counted in characters (furigana left
    out), so it survives font and layout changes.
  - Vertical (tategaki) or horizontal text: the book's own direction or forced. Pages or
    continuous scrolling. A dragged page follows the finger with the next one beside it (tategaki
    pages lie right to left, so they turn the same way); release past 18 % of the page or flick
    (> 0.35 px/ms) to turn, else it springs back; touching a sliding page catches it; a long press
    then a drag also turns (no text selection); the first/last page gives a little and springs
    back. Tapping the page edge and the volume keys slide too. The middle of both screen edges is
    excluded from the Back gesture, so a tategaki swipe from the left edge turns the page.
  - Pinch changes the text size (12–44): the page scales live under the fingers with a badge
    showing the size it lands on (haptic tick per step), then the book is laid out again at that
    size, keeping the reading position.
  - Tap lookups search only the tapped character's neighbourhood (`TapWindow`: the longest term
    length either side, not past the sentence start) and start on finger-down (`dsm.press`), so the
    word is known about when the finger lifts.
  - Paper, Sepia, Dusk and Night themes; Mincho or Gothic; size 12–44, line spacing and margins.
    Furigana shown, faint (tap reveals it) or hidden.
  - Tap a word: the usual lookup popup opens at the word, which is highlighted. *+ Anki* mines it
    with its sentence (furigana left out) and the cover as the picture.
  - Bars in the page's own colours: chapter, percent, characters, pages, and a slider to jump
    (right to left for tategaki). The contents sheet has the table of contents, a bookmark, and
    reading statistics (time, characters, characters per hour). Today's reading is on the library.
- **Book mode (paper books, manga)** — *Snap* in the navigation (phones: the camera button in the
  bar; tablets: the top of the rail) takes a photo with Samsung Camera on Galaxy phones (any camera
  app elsewhere), and the paper-page screen can also pick one from the gallery, reads the page with ML Kit — vertical (tategaki, columns right to left)
  and horizontal print — and outlines each paragraph on the photo. Tap a paragraph, tap a word,
  and mine it: the card gets the word's sentence (cut at 。！？, keeping closing quotes) and the
  paragraph cropped from the photo as its picture. Hold and drag over the text to force your own
  selection (hold alone = one character, e.g. a single kanji). The definition pops up right at the
  word (below it, or above when there is no room), instantly and without a scrim, so tapping the
  next word just moves it. Tap Japanese inside a definition to look that up too (← goes back). Ruby lines, page numbers and sentences split
  across blocks are handled; ✎ fixes a misread before mining.
- **Overlay dictionary mode (read on the photo)** — Mokuro-style: after a photo the page opens
  full screen with the OCR text laid invisibly over the printed characters (ML Kit's per-character
  boxes). Tap any character on the photo, in a speech bubble or a column of print, and the word
  starting there lights up with its definition popping up beside it; hold and drag to select
  characters yourself; pinch to zoom, drag to pan.
- **One add button per reading, like Yomitan** — when a lookup finds several headwords (呼び and
  呼ぶ, 取り and 取る, different readings of one kanji), the popup lists each with its own
  *+ Anki* button and in-Anki state; the card gets only that headword's reading, glossary,
  pitch and frequency. The header button adds the first one.
- **Kanji pages** — like Yomitan, the kanji of a headword that a kanji dictionary knows (KANJIDIC, or
  any Yomitan dictionary with kanji entries) are underlined; a tap opens the kanji's entry in the
  same popup: meanings, on/kun readings (a tap on one looks it up), strokes, school grade, old JLPT
  level, newspaper frequency, and the codes and book numbers folded below. ← returns to the word.
  Without a kanji dictionary nothing is underlined. The dictionary list labels kanji dictionaries.
- **Hear the word** — the speaker beside each reading plays its pronunciation: the local audio
  collection first (also when it is switched off for cards), then the *word audio* sources below.
  A reading with several recordings in the collection (熊: ク＼マ and クマ＼) lists them as chips
  after the first tap; cards still take the first one.
  It says so when there is no recording, and the sound stays out of recorded sentence audio
  (Android 10+).
- **Mining feedback** — the popup's Anki button spins while the card is built, turns green
  (*Added*) when it's in, and a toast confirms it (or says why not) even if the popup was closed.
- **Card editor** — the ✎ joined to every *+ Anki* button opens a dialog to fine-tune the card
  first: the sentence (a text field with the mined word in bold, plus one chip per sentence of a
  multi-sentence line to keep only that one; a 「」 split across sentences loses its unmatched half) and the sentence audio (waveform, playback, a
  two-handle range slider that starts on the detected voice, or a switch to leave the audio off;
  silent clips of unvoiced lines start off). *Add to Anki* mines it like the
  plain button, so the popup's state follows. Over other apps it is its own focusable overlay
  window (the keyboard works there); in the app a dialog.
- **Pick what goes on the card** — every dictionary header in the popup is a button: *✓ On card*
  on the dictionary whose definitions go into the glossary (by default the top one), *Use on card*
  (faded) on the others. Tapping one puts only that dictionary on that headword's card; tapping it
  again returns to the setting.
- **AI explanations** — the popup's ✦ button (next to *+ Anki*, in every popup: over apps, manga,
  books, Texts, shared text) asks for a grammar breakdown of the sentence focused on the tapped word.
  *AI app* mode hands the prompt to an installed app in one tap (Gemini fills its message box;
  Claude, ChatGPT, Perplexity, Copilot, DeepSeek, Grok, Le Chat get it via the share sheet and the
  clipboard). *API key* mode swaps the definition for the streamed answer (skeleton while waiting,
  Markdown when it arrives, prompt chips, ↻, *Ask Gemini* hand-off, the model in the footer):
  OpenAI-compatible, Anthropic Messages and Gemini protocols cover Google Gemini, Groq, Cerebras,
  Mistral, OpenRouter, OpenAI, Anthropic, DeepSeek, xAI, OpenCode Go, Ollama and custom endpoints;
  the model list is read from the provider. Prompts are editable (built-ins restorable), and an
  answer you opened goes after/before the glossary or into its own field on the next card. Opt-in:
  off until switched on from Home's *AI explanations* card (which then shows the setup left) or
  Settings; off means no AI button anywhere.
- **Texts page** (GSM's texthooker) — every recognized line, newest first. Tap a line, tap a word,
  and mine it: the card gets that line's sentence, its screenshot and its voice clip.
- **Replay buffer sentence audio** — the last 5 minutes (configurable 1–10) of game audio are kept
  in memory. Any line still inside the buffer can be mined with audio cut from when it appeared to
  when it was replaced (± configurable offsets). Preview or fine-tune it in the waveform editor
  before mining; optional (experimental) silence trimming is in Settings.
- **Floating popup overlay** — a draggable bubble that stays on screen. Tap it, drag a box over a
  word and its definition pops up right next to it (*Quick lookup*, the default); other words in
  the box can be tapped too. Long-press opens the menu, where *Bubble tap* switches to *Scan
  region* (the region editor with Scan / Full screen / Live and the results panel); the Home
  screen offers the same two modes and starts/stops the bubble. The
  notification stays available as a shortcut.
- **Japanese OCR trained on games** — on-device [meikiocr](https://github.com/rtr46/meikiocr)
  (ONNX Runtime), a detector + recognizer trained on Japanese video-game text: 3–19× fewer
  character errors than ML Kit on stylized, outlined game/subtitle fonts (small kana, dakuten).
  One-time 31 MB model download; ML Kit (with a GameSentenceMiner-style two-pass pipeline) is
  built in as the fallback/alternative engine.
- **Yomitan dictionaries & drag-and-drop priority** — import any Yomitan/Yomichan format 3 `.zip`
  (Jitendex, JMdict, JMnedict, KANJIDIC, frequency dictionaries) or install recommended dictionaries
  (Jitendex, Supaidex learner-monolingual dictionary, JMdict, KANJIDIC, Kanjium pitch accents, Pixiv Light encyclopedia, JMnedict names) with one tap. Dictionaries can
  be reordered by dragging (or *Move to top*), just like in Yomitan, to control
  definition ranking and `{glossary-first}` mining. Proper-name dictionaries (JMnedict) automatically
  start at the bottom of the list so they never shadow standard vocabulary.
  Term, kanji, tag, term-meta and kanji-meta banks are all parsed, including structured-content
  glossaries and dictionary images (rendered like Yomitan: preferred size, aspect ratio, em units,
  pixelated/monochrome/collapsed images, captions; stored as Anki media on cards). Updatable dictionaries (Jitendex, JMnedict, or any Yomitan dictionary
  with an `indexUrl` in `index.json`) are checked for newer revisions automatically and can be
  updated in place with one tap (or *Update all*), preserving custom priority order and enabled state.
  The page lists the installed dictionaries first and the recommended ones still missing after
  them; from 840 dp of width the two sit side by side.
- **Install from files or Google Drive** — *From files* picks one or several `.zip`s at once from
  the device (Downloads, SD card, any document provider). *Google Drive* opens a sheet with two
  ways in: *Browse my Drive* (Android's file picker, where the Google Drive app is a source, so
  private files work and the Drive app handles sign-in), or paste a share link to a file or a
  public folder: DSM lists the folder's `.zip`s (subfolders included), you tick the ones you want
  and they install one after another. Recently opened folders are remembered. No Google API or
  in-app login is involved. The install queue runs app-wide (leaving the page or rotating doesn't
  stop it), recommended installs and updates join the same queue, and banks are streamed, so big
  monolingual dictionaries (広辞苑, 大辞林, Pixiv) import without running out of memory.
- **Deinflection & word scanning** — a full Japanese deconjugator drives longest-match scanning of
  scanned text and tap-to-look-up, with the same rules Yomitan uses. Katakana is also looked up as
  hiragana (ハナシ → 話) and hiragana as katakana (てれび → テレビ), as Yomitan does. Results group by
  headword and rank by deinflection depth, your highest-priority frequency dictionary, popularity
  tags (e.g. Jitendex `★` / `priority form`), and per-dictionary scores so the most common reading
  and word appear first while preserving your dictionary order inside each entry.
- **Anki mining** — two backends:
  - **AnkiDroid API** (no network needed; cards, images and audio via the official API), and
  - **AnkiConnect** (desktop Anki with the AnkiConnect add-on; card + media upload over HTTP).
  Cards include Expression, Reading, Meaning (rendered glossary), Sentence, Image (captured
  screenshot, scaled to a max height — 462 px by default, aspect ratio kept, 0 = original — set in
  Settings → Anki), Audio (sentence voice line), **Word audio** and Source. Existing note types are
  filled by field name the way Yomitan/GSM fill them — e.g. Anime Cards: Word, Reading, Glossary,
  Context Sentence (Sentence stays empty so it stays a word card), Word Audio, Audio, Picture.
  **Settings → Anki → Fields** shows what goes into each field of the chosen note type and lets you
  pick the content per field (Word, Reading, Glossary, Sentence, Screenshot, Sentence/Word audio,
  Pitch graph, Source, AI explanation, Frequency list, Frequency sort rank or nothing); the mapping is
  saved per note type, *Reset to automatic* drops it.
- **Word frequency like Yomitan** — any Yomitan frequency dictionary (one-tap: JPDBv2㋕, Jiten,
  BCCWJ) shows in the lookup popup as one chip per dictionary under the pitch graph (dictionary name,
  then its values; a trailing mark such as JPDB's ㋕ is set apart). Rows with their own reading only
  count for that reading. Cards fill a **Frequency** field with Yomitan's `{frequencies}` list
  (`<ul><li>JPDBv2㋕: 184</li>…`) and a **FreqSort** field with `{frequency-harmonic-rank}` (harmonic
  mean of each rank-based dictionary's first value, 9999999 when none), as Lapis expects.
  *Settings → Anki → Frequency* can also put the list before or after the glossary, sentence,
  reading or source (off by default). Its *On cards* checklist picks which frequency dictionaries
  feed the card (all by default, later installs included); the popup always shows every one.
- **Word audio like Yomitan** — the word's pronunciation is fetched from the same sources Yomitan
  uses for Japanese, in the same order: JapanesePod101 (placeholder clip rejected by hash),
  JapanesePod101 dictionary search, Jisho; plus an optional custom URL (`{term}`/`{reading}`,
  e.g. a remote audio server) tried before them; local audio (below) before everything.
- **Local audio** — *Settings → Advanced → Local audio* reads a
  [local-audio-yomichan](https://github.com/yomidevs/local-audio-yomichan) collection in place:
  the user picks its `user_files` folder (or the add-on folder above it) with the system folder
  picker; only `entries.db` is copied into app storage, the audio stays in the shared folder so the
  Anki add-on, GoldenDict-ng and other apps use the same copy. Nothing about the sources is built
  in: they are the `source` values of `entries.db`, in the order the add-on indexed them (its
  priority order), each read from `<source>_files` unless the folder's `config.json` gives another
  path or a display name. One folder per study language. Cards try it before every online source,
  first readable file wins (languages with IPA readings match by the word alone). *Serve to Yomitan
  on this device* answers the add-on's HTTP API on `127.0.0.1:5050` (loopback only, read-only,
  while the app runs). *Try a word* plays the first recording. No audio ships with the app.
- **In-app updates** — release builds check GitHub Releases when the app opens (switch in
  *Settings → About*); *Update* on Home downloads the APK and opens Android's installer.
- **Glossary like Yomitan's markers** — *Settings → Cards → Glossary*: only the first dictionary
  (`{glossary-first}`, default), all dictionaries without their names (`{glossary-no-dictionary}`),
  or all under their names (`{glossary}`). The popup can override it per card.
- **Pitch accent graph** — shown in the lookup popup under each headword, and on the card: the same SVG Yomitan's `{pitch-accent-graphs}` writes (byte-identical to
  the user's existing Yomitan cards), filled into a pitch/graph field such as Anime Cards' *Graph*.
  Uses any installed Yomitan pitch dictionary, or the free Kanjium pitch accents (124k words,
  one-click install from *Settings → Dictionaries* or the Home setup card).
- **Sentence audio** (Android 10+) — captures playback audio through the existing MediaProjection
  session (the Android equivalent of GSM's loopback capture) into the replay buffer, with a
  waveform **audio editor** to trim the exact line before mining. Every clip is **normalized** to
  the same loudness (on by default, *Settings → Sentence audio*).
- **Microphone fallback** — some apps block audio capture and Android hands over pure silence
  (DroidDeck, which runs Steam games, targets Android 9; Netflix). Turn on *Microphone fallback*
  (Settings or the bubble menu; off until you allow it) and DSM records the microphone whenever
  device audio is silent while something is playing, and switches back as soon as device audio
  returns. The mic goes through an FX chain built for a speaker heard through a microphone (each
  stage on by default, can be turned off): Android's voice **noise suppression**, a **speaker
  correction EQ** — a 120 Hz rumble filter plus a 19-band curve measured on your device by
  *Calibrate* (6 s of pink noise played and recorded back), which restores the missing low mids
  and tames the harsh 4–8 kHz resonance of tablet/phone speakers — then a **compressor** that
  squeezes loud peaks so normalization can lift thin, quiet dialogue. Works with the speaker on;
  picks up room noise; records nothing with headphones.
- **Mining history** — recent cards with a status showing whether they made it into Anki.
- **Share sheet** — text shared to the app (`ACTION_SEND`) opens the same lookup as a selection;
  a shared image opens in Book mode (`SharePhotoActivity` copies it into the cache first).
- **Text selection lookup** (Samsung One UI hides it until DSM is switched on in the menu's *Manage apps*
  list) — other apps can send selected text via `ACTION_PROCESS_TEXT`, including
  Samsung's text selection on screenshots/images and Circle to Search. A selected word is matched to
  the newest logged line containing it, so the card still gets the full sentence, screenshot and
  audio; a selected sentence is logged as a new line. A shared sentence opens a dialog with the whole
  sentence: tap any word in it to look that word up (multi-word expressions such as *pas mal* are
  picked as one). An earlier share is only reused when it holds the new text exactly. Handy for text auto OCR can't read (vertical
  or handwritten-style), using Google's cloud OCR by hand.
