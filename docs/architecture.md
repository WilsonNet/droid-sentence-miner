# Architecture

[← README](../README.md) · [Features](features.md) · [Usage](usage.md) · [Architecture](architecture.md) · [Building](building.md) · [Validation](validation.md) · [Dictionaries](dictionaries.md) · [Roadmap](roadmap.md)

## Pipeline

```
MediaProjection ──► ScreenCaptureManager ──► AutoOcrController ──► TextLineTracker ──► TextLog (Room)
                        │   (new frames only)    (fast OCR → stable?     (start/end times,    │
                        │                         → two-pass re-read)      screenshot)       │
                        │                                                                    ▼
                        └──► AudioCaptureManager ──► AudioRingBuffer ──► ClipWindow + VoiceTrimmer
                                (AudioPlaybackCapture)   (last N min)         (line's voice clip)
                                                                                    │
                                                                                    ▼
   OCR text ──► TermLookup.scan() ──► LanguageModule.deinflect ──► Room DB (Yomitan dictionaries)
                        │                                        │
                        ▼                                        ▼
                 Overlay popup (Compose + WebView)        Glossary parser/Renderer
                        │
                        ▼
                 CardMiner ──► AnkiDroid API or AnkiConnect
```

- **OCR**: meikiocr by default — a D-FINE text-line detector (960×544) finds lines, and a
  recognizer that treats recognition as *character detection* reads each 960×32 line; characters
  are de-duplicated by overlap and read left to right (`MeikiOcr`, `MeikiDecoder`). Wide, short
  crops (a subtitle band) run a shorter cut of the same detector (960×160…448) and short lines a
  narrower recognizer input, so the zero padding isn't computed: 2–2.7× faster, same accuracy.
  The cuts are tiny graphs shipped in the APK that read their weights from the downloaded models
  (`tools/meiki-variants`). With ML Kit
  instead: pass 1 recognizes the region, pass 2 re-reads each line upscaled and keeps the better
  reading. Either way rows are merged, furigana and off-size background text are dropped, and auto
  OCR stores the consensus of all reads of a line.
- **Book photos** (`book/`): always ML Kit (meikiocr only reads horizontal game text). ML Kit's
  blocks are kept as paragraphs; `PageLayout` decides vertical vs horizontal from line shapes,
  orders columns right→left (lines top→bottom when horizontal), drops thin kana-only ruby lines
  and non-Japanese blocks, and joins a block that ends mid-sentence with the adjacent one.
- **Ebook reader** (`ebook/`, `assets/ebook/reader.{js,css}`, `ui/screens/Ebook*.kt`, `BookTab.kt`):
  `EbookLibrary` unzips an EPUB/HTMLZ into `files/ebooks/<uuid>/book/` (zip-slip guarded), parses it
  with `EpubPackage` (container.xml → OPF; HTMLZ `metadata.opf` + `index.html`) and `EpubToc` (EPUB 3
  nav read with a tolerant tokenizer, else NCX), saves a 480 px cover, and stores rows, progress and
  per-day reading in `ebooks.db` (`EbookDao`, `ReadingDayDao`; separate from `dict.db`). The page
  is one WebView (`EbookPage`) loaded from `https://ebook.invalid/` and answered by
  `EbookWeb.intercept` (`book/…` from the folder, `reader/…` from assets). `reader.js` fetches every
  spine document into one `#book`, counts characters without `rt`/`rp` (ttsu's position model),
  and lays pages out as one horizontal strip of screen-sized pages: CSS columns for horizontal text,
  and for vertical-rl one column per row with `column-wrap: wrap` + `column-height`, so rows (pages)
  wrap right to left. A drag scrolls the strip (`scrollLeft`, negative for tategaki) under the
  finger and a rAF cubic ease settles it; the edge pull is a `translateX` on `body`. Pinch is
  native (`EbookPinch` on the WebView, `PinchSize`): the view is scaled as a preview, the new size
  goes through `dsmApply`, which relays out synchronously and calls `dsm.relaid()`. A finger-down
  on text sends `dsm.press(line, index)`; `EbookTapWords` starts `TermLookup.wordAtTap` on the
  `TapWindow` around it (wordAt's answer, scanning only positions up to the tap) and the tap
  awaits that same job. Taps
  send the line text, index and character rect over the `dsm` bridge; Kotlin runs
  `TermLookup.wordAt`, highlights the word with the CSS Custom Highlight API and opens
  `WordLookupPopup`. Settings are JSON in SharedPreferences `ebook_reader`.
- **Public library** (`library/`, `lang/<code>/*Library.kt`, `lang/ja/Aozora*.kt`,
  `ui/screens/PublicLibrary*.kt`, `tools/library/`): a language opts in with
  `LanguageModule.library` (`LibraryProfile`: sources, five level bands, vertical titles, reading
  pace, home copyright year). `CatalogStore` serves the newer of the bundled
  `assets/library/<lang>.json` and a cached copy of the site's, refreshed daily by `revision`.
  A `LibrarySource` searches its site and returns EPUB bytes: Gutenberg downloads its EPUB,
  Wikisource and Aozora render pages into `EpubWriter` (Wikisource via the parse API and
  `WikisourceHtml`; Aozora from the official CSV index, cp932 XHTML, gaiji from
  `assets/library/jisx0213.tsv`). `LibraryDownloads` runs on `appScope` and imports with
  `EbookLibrary.importFile(sourceKey = "<source>:<id>")` (`ebooks.db` v2), which is how the
  library knows a book is owned. The catalogs are generated by `tools/library/build_catalog.py`
  from hand-written seeds.
- **Navigation** (`AppNavigation.kt`): phones get five destinations (Read = Books + Manga behind
  `ReadSwitch`) plus the Snap action in the bar; the tablet rail keeps Manga and Books separate,
  with Snap in its header. Snap launches `TakePagePhoto` and hands the photo over through
  `AppContainer.sharedBookPhoto`, like a shared image.
- **Manga `.cbz` / `.pdf` reader** (`manga/`, `ui/screens/Manga*.kt`, `ui/components/PanelCropper.kt`,
  `ocr/ChromeLensOcr.kt`): volumes copy into `files/manga/` (`<uuid>.cbz` or `<uuid>.pdf`). A PDF
  is sniffed by its `%PDF-` header and handed to `PdfPages` inside `CbzArchive`, so every caller
  (reader, pre-OCR, covers) is unchanged: entries are synthetic `pdf-page-0001…`, pages render with
  `PdfRenderer` on white, long side ≤ 2400 px, one document kept open behind a lock. Volumes store metadata, progress, and cached
  page OCR (`manga_volumes`, `page_ocr`) in `manga.db`. If a paired or embedded `.mokuro` file exists
  (`MokuroParser`, `DriveLinks.stem`), its text blocks and per-character/line geometry load directly
  (`hasMokuro = true`). Otherwise `MangaOcrEngine` (respecting `Languages.current` and pref
  `manga_ocr_mode`: *Auto* / *Manga OCR* / *Google Lens* / *ML Kit*) reads the page:
  - *Manga OCR* (`MangaLocalOcr`, models from `MangaOcrModels` in `files/models/manga`, pinned HF
    commits + SHA-256): `BubbleDetector` (ogkalu comic-text-and-bubble-detector v4-s int8, RT-DETR,
    640² RGB input, `images` + `orig_target_sizes` → labels/boxes/scores) finds text regions;
    `MangaPaddleOcr` (PP-OCRv6_manga FP32: DB detector at long side 960, thresh 0.15/0.25, unclip
    1.4; CTC recognizer at height 48 with vertical crops rotated 90° CCW) reads lines with per-glyph
    boxes from the CTC timesteps; `MangaRegionGrouping` drops furigana (kana-only, ≤0.68× the
    thickness of an adjacent kanji line), cuts lines whose glyphs cross into another region
    (`MangaRegionAssignment`), assigns each line to the region holding most of it (smallest on a
    tie), orders columns right→left by cross-axis overlap and leaves lines outside every region to
    `MangaOcrGrouping`. `buildOrderedBlocks` keeps that order.
  - *Google Lens*: posts a JPEG up to 1500 px to Lens's `crupload` protobuf API (`ChromeLensOcr`,
    `LensProtoWire`, `LensProtoGeometry`); its lines go through `MangaRegionGrouping` when the
    detector is downloaded, else `MangaOcrGrouping` (Manatan's `merge.rs`: edge page-number/noise/SFX
    filter, ghost deduplication, furigana removal, Union-Find tiered bubble clustering).
  - *Auto*: Manga OCR when downloaded, else Lens, falling back offline to upscaled ML Kit (vertical
    languages) or the study language's OCR pack (`PaddleOcr` for Latin languages). `MangaPreOcrQueue` runs 2-concurrent background volume
  pre-OCR into `manga.db`. Pages are drawn by `FilteredPageImage` through `MangaPageEnhancer`
  (display copies only; OCR and crops use the decoded page): `PagePipeline` = `PageLevels` (paper /
  ink peaks → tone curve, monochrome test incl. yellowed scans) → optional AI 2× (`ocr/PageUpscaler`,
  Anime4K Restore-M + Upscale-CNN-x2-M chained in `assets/anime4k/restore_x2_M.onnx`, built by
  `tools/manga-eval/anime4k_onnx.py`, 256 px tiles) → `PageResampler` (Lanczos-3, kernel widened when
  shrinking, anti-ringing clamp when growing) → `PageSharpen` (AMD CAS). Mono results are `ALPHA_8`
  ink drawn black over a white rect; results are cached by sampled-pixel fingerprint + filter + size
  + AI, and the reader prefetches the next pages. `PanelCropperDialog` crops the bitmap in memory via `PanelCropMath` before
  passing it to the card builder / Anki card flow.
- **Matching**: the study language's module expands the OCR text into dictionary-form candidates
  (Japanese: every substring and its hiragana spelling through `JapaneseDeinflector`, Yomitan/Jiten rules,
  plus its katakana spelling as written — `JapaneseKana`; English, German,
  French: whole words and phrases through `lang/kit` scanners, suffix rules and Wiktionary form-of
  entries), a single batched SQL query resolves them, and longest-match-wins
  builds the clickable word list. Lookups query `term_meta` for both deinflected surfaces and matched
  headword expressions, and `TermRanker` groups hits by headword and ranks them by deinflection
  depth, primary frequency dictionary, tag popularity tiers (`popular`/`frequent`/`archaism`),
  secondary frequency dictionaries, exact-match flags, and per-dictionary scores. Grammar-only
  single-kana matches are filtered as noise.
- **Storage**: `dict.db` (Room, destructive migration) with `terms`, `kanji`, `tags`, `term_meta`,
  `kanji_meta`, `dictionaries` and `mined_cards` tables; indices on expression/reading for fast
  lookup. User data lives in separate databases so a dictionary schema change never wipes it:
  `textlog.db` (lines), `ebooks.db`, `manga.db`, `video.db`.
- **Overlay**: a foreground service draws the bubble, capture selector and a Compose result panel;
  MediaProjection consent is handled by a transparent activity that forwards the result to the
  service (with the Android 14/15 foreground-service-type ordering).

## Languages (`lang/`)

Everything language-specific sits behind `LanguageModule` (`lang/Language.kt`); `Languages.current`
is the study language (pref `language`, set by the first-run screen). Generic code — scanning,
OCR post-processing, line tracking, Book layout, filters — only asks the module:

| Hook | Japanese (`lang/ja`) | English (`lang/en`) | German (`lang/de`) | French (`lang/fr`) | Korean (`lang/ko`) |
| --- | --- | --- | --- | --- | --- |
| `candidateLengths` | every substring length | whole words and phrases (≤ 5 words, stop at punctuation) | words/phrases ≤ 4 words (`GermanScanner`) | words/phrases ≤ 4 words, *l'homme* is one word (`FrenchScanner`) | every length from the start of a spaced phrase, then up to 4 whole phrases for idioms; from inside one, only its rest (`KoreanScanner`) |
| `deinflect` / `ruleMask` / `termMatches` | Yomitan/Jiten rules (`JapaneseDeinflector`) | suffix rules + POS bits (`n`/`v`/`adj`/`adv`), case folding | fallback rules (`GermanDeinflector`; wty lists inflected forms), case forms | elision stripped (l'/qu'/j'…), fallback -er/-ir/-re, plural, agreement rules (`FrenchDeinflector`), case forms | Yomitan's endings on jamo (`KoreanRules`), particles and copula by final sound (`KoreanParticles`), POS bits (`KoreanTags`) |
| `normalizeOcr` / `joinRows` | NFKC, full-width punctuation, no spaces | NFKC, keep spaces/punctuation, join rows with a space | + `,,` → „, line-end hyphen joins words (not before *und*/capitals) | NBSP → space, `<<`/`>>` → « », *l' homme* → *l'homme*; line-end hyphen kept before *il*/*être*/capitals | NFKC, keep spaces, join rows with a space |
| `isTargetChar`, `textScore`, `looksLikeText` | kana/kanji | Latin letters | Latin letters | Latin letters | Hangul |
| `isRubyChar` | kana (furigana filter) | none | none | none | none |
| `pack` | — (meikiocr models via `MeikiModels`) | PaddleOCR models (`LanguagePacks`) | the English pack's zip, installed as `de` | the English pack's zip, installed as `fr` | PP-OCRv5 detector + Korean PP-OCRv6 recognizer; `isPackRequired` (ML Kit has no Hangul) |
| `wordAudioSources`, `wiktionaryRegions`, `linguaLibreArticles` | JapanesePod101, Jisho | Wiktionary (us, uk), Lingua Libre | Wiktionary (no region, at, ch), Lingua Libre (+ der/die/das) | the French Wiktionary page's files (`WiktionaryPageAudio`), Lingua Libre | KoreanClass101, Wiktionary, Lingua Libre |
| `hasIpaReading`, `hasPitchAccent`, `hasNounGender`, `nounArticle` | kana Reading, pitch graph | IPA field | IPA + Gender field (der/die/das) | IPA + Gender field (un/une) | Hangul respelling in the IPA field (`respell`), Hanja field (`hasHanja`) |

**Korean ranking and headwords.** `LookupFeature.HANJA_HEADWORDS` (`HanjaHeadwords`) merges a
dictionary's Hangul and Hanja rows by sequence and shares spellings between dictionaries;
`FREQUENCY_FIRST` makes `TermRanker` order by log10(rank) plus a cost for undone endings, because a rare
exact word would otherwise beat the common inflected one; `FORM_OF_FALLBACK` follows Wiktionary's
"form of" entries only when nothing else matched.

**Webtoons** (`manga/PageStrips`): an image over three times taller than wide becomes strips of about two
widths, cut at the calmest row nearby, named `image#strip=top-bottom` and decoded with
`BitmapRegionDecoder`. OCR, caching and the reader treat a strip as a page. For Korean (`hasSquareLetters`)
`MangaOcrGrouping` also caps the gap between rows of one bubble (`ROW_GAP`, tighter for PaddleOCR's tall
boxes), so a chat of stacked bubbles stays apart.

**Composable lookup.** Two layers a language picks from instead of re-implementing:

- *Language toolkit* (`lang/kit/`, shared by every module, not a language itself):
  `SpacedScanner` (word/phrase candidates for spaced scripts, optional trailing apostrophe),
  `SuffixRules` (`"suffix>replacement"` tables per part of speech, per-rule minimum stem),
  `PosMask` (wty's `n`/`v`/`adj`/`adv` rules as bits + matching), `CaseForms` (sentence-start,
  lower-case, Capitalized spellings), `CandidateSet`, `LatinText` (OCR score, spacing clean-up)
  and `RowJoiner` (what a line-end hyphen means: join / keep / keep + space). English, German and
  French are built from these; their own files only hold what is really theirs (German
  participles and zu-infinitives, French elision, pronominal verbs and ALL-CAPS accents).
- *Engine features* (`lang/LookupFeature`, chosen in `LanguageModule.lookupFeatures`,
  implemented in `dict/LookupSteps` and `TermLookup`): `FORM_OF_ENTRIES` (wty pointer entries →
  the lemma's entry, 2 levels), `SEPARATE_HOMOGRAPHS` (sequence-0 rows kept apart by glossary),
  `SKIP_GRAMMAR_NOISE` (single-kana particles skipped while scanning), `KANJI_INFO`,
  `SEPARABLE_VERBS` (`LanguageModule.clauseForms`: German clause-final particle → *aufstehen*,
  uses the popup's sentence — `TermLookup.lookup(word, sentence = …)`), `SPLIT_COMPOUNDS`
  (`LanguageModule.compoundSplits`, only when the word has no entry; a tap on an unknown word then
  selects the whole run of the study language's script, `dict/UnknownWord` — not every letter:
  kana are letters, and with German set a Japanese subtitle tap took the whole line). Languages can expose features as user switches
  (`LanguageModule.lookupOptions` → `LookupOption`; *Settings → <language> lookups*, shown only for
  the study language; off-switches in `LookupOptionPrefs`, applied via
  `Languages.activeLookupFeatures()`). Default =
  `LookupFeature.WIKTIONARY` (the first two); Japanese picks the last two. Post-lookup features
  are `LookupStep`s fed an exact lookup of other words, so a new one (compound splitting,
  separable verbs) is a new enum value + step, opted into per language.

**Anki fields per language** (`anki/AnkiModels.kt` → `CardFields.forLanguage`, `CardTemplates`):
the module's flags decide the card contents (Japanese = the historic `CardFields.ORDER`); the
contents no field receives in the note type's custom mapping (*Nothing*) are dropped
(`CardContents.forMapping`, `CardMiner.cardFields`), and
`AnkiCard.fields` carries the result to the bridges, which create our note type with exactly those
fields and templates and map only those onto other note types. Deck, note type, tags and contents
prefs are per language: Japanese keeps the original keys, others use `<key>_<code>`
(`DsmPrefs.perLanguage`).

Dictionaries carry their language in `DictionaryEntity.sourceLanguage` (Yomitan `index.json`
`sourceLanguage`; sniffed from the first term bank when missing; `null` = Japanese, which every
dictionary imported before languages existed is). `TermLookup` only reads the study language's
dictionaries, and caches are keyed by language.

**Language packs** keep the APK lean: heavy per-language data is a zip on this repo's GitHub
Releases (tag `lang-<code>-<version>`, not `v*`, published with `--latest=false` so the in-app
updater keeps seeing the app), built by `tools/lang-packs/build_pack.py` from pinned upstream
files and verified by SHA-256 on download (`LanguagePacks.install` → `files/lang/<code>/`). The
English pack holds PaddleOCR ONNX models run by `ocr/PaddleOcr.kt` (DB detector + CTC recognizer,
pure parts in `PaddleDecoder`); PP-OCRv6 recognizers read 50 languages, so other languages can
reuse the engine with their own pack. Code per language is plain Kotlin of a few KB; Android
cannot safely load downloaded code in a sideloaded APK, so modules ship in the APK and only data is
downloaded. Adding a language: `.opencode/skills/dsm-language/SKILL.md`.

## Video player (`video/`)

```
VideoLibraryScreen ──► VideoPlayerActivity ──► VideoSession ──► MpvPlayer (libmpv, SurfaceView)
 (video.db, import      (configChanges,         │  SubtitleTimeline (cues in media time)
  queue, thumbnails)     PiP, keys)             │  activeCue ◄── mpv time-pos (every frame, off the UI)
                                                ├─► VideoSubtitleOverlay ──► WordLookupPopup ──► VideoCardMiner
                                                │     (Compose text, tap → wordAt)                  (AudioDecoder.extractClip
                                                │                                                    + PixelCopy frame → CardMiner.mine)
                                                └─► Sync panel ──► SpeechDetector (MpvAudioDecoder: headless mpv,
                                                                    ao=pcm → FIFO → ModulationVad, 100 Hz)
                                                                  └► SubtitleSync.toAudio / toReference → applySynced
                                                                     → VideoProgress.saveSubtitles (.synced.srt)
```

- `video/player/`:
  - **`MpvPlayer`** wraps `dev.jdtech.mpv.MPVLib`. Options are in `MpvOptions`: `vo=gpu`,
    `gpu-context=android`, `hwdec=mediacodec,mediacodec-copy`, a 64 MiB demuxer cache, `hr-seek`,
    and a cached `fonts.conf`.
  - **Position:** `PlayerState.positionMs` is published at 4 Hz. Every frame's position goes to
    `onPosition` only, which `VideoSession` turns into `activeCue`/`lastStartedCue` flows. These
    emit on line changes, so the UI does not recompose per frame.
  - **`VideoPlayerScreen`** keeps the stage (and its `SurfaceView`) in one composition slot for
    every orientation and panel: moving it between layouts rebuilt the surface, and mpv restarted
    the hardware decoder on each panel toggle. The side panel slides over the stage
    (`graphicsLayer`), the overlays shrink in the layout phase (`endInset`), and on wide screens
    mpv moves the picture with `video-margin-ratio-right` (`MpvPlayer.setVideoMarginRight`, also
    used by the frame crop) instead of resizing the surface.
  - **`VideoSession`** holds line navigation, the subtitles on/off switch (`toggleSubtitles`), auto-pause (a 16 ms poll only while playing), manual
    sync, the clip/frame for cards and `applySynced`.
  - **`VideoProgress`** saves the resume position into the library row (or per URI for "Open
    with" files) and the edited timings, debounced.
- `video/subs/`:
  - **`SubtitleParser`** reads SRT/ASS/VTT, and **`SubtitleFiles.decode`** detects BOM, UTF-16,
    Shift_JIS and EUC-JP.
  - **`SubtitleText`** has `forDisplay` (NFKC of half-width katakana) and `forCard` (no speaker
    labels, narration brackets or music lines; rows joined by the study language).
  - **`SrtWriter`** writes the synced file.
- `video/sync/` is pure Kotlin and unit-tested. The method and its measurements are in
  `tools/sub-sync-eval/README.md`.
  - **`ModulationVad`:** speech activity at 100 Hz.
  - **`SubtitleSync`:** a zero-mean FFT cross-correlation over ±120 s and the framerate ratios
    {1, 24/23.976, 25/23.976, 25/24 and their inverses}. Then an alass-style DP over blocks of
    lines (split where a gap is longer than ~2 s), maximizing speech overlap minus a split
    penalty.
  - **`SubtitleTiming`:** the manual operations.
- `video/media/`:
  - **`MpvAudioDecoder`** decodes the whole file for sync through a second, headless libmpv
    (`ao=pcm` into a FIFO, `untimed`, 16 kHz mono s16).
  - **`AudioDecoder`** (MediaCodec) cuts the short sentence clips for cards and is the fallback
    decoder.
- `video/library/`:
  - `video.db` is a separate Room DB.
  - **`VideoImportQueue`** links device files in place and copies cloud files (Drive) into
    `getExternalFilesDir("videos")`, pairing subtitles by stem.
  - **`EpisodeName`** parses series and episode from the file name.
- `video/jimaku/`: **`JimakuClient`** (raw key in `Authorization`, User-Agent set), **`JimakuFiles`**
  (zip extraction, episode filter) and **`JimakuPrefs`** (key encrypted with `AiKeyStore`).

## Remote control (`remote/`)

asbplayer's external API is JSON-RPC 2.0 over a WebSocket in which **asbplayer is the client**, so the app
is the server: `WebSocketServer` (RFC 6455 on plain sockets, `WebSocketFrames`) on port 8766, path
`/ws/<token>`. Any other path is refused, which keeps web pages and other devices out. `AsbplayerLink`
matches answers to requests and answers asbplayer's text `PING`.

`AsbplayerRemote` polls `get-playback-state` every 700 ms and runs a clock between polls, so the current
line changes on time. Lines are fetched again only when the subtitles' revision or tracks change. Commands
are found with `rpc.discover`, asked again when another browser takes over (the newest connection is used).
`shortcut` runs an asbplayer shortcut by name and exists only in our `dsm-remote` branch
([PR #1672](https://github.com/asbplayer/asbplayer/pull/1672)); play/pause and the subtitles button are hidden
without it. Its shortcuts only toggle, so `setPaused` reads the video's state first and sends `togglePlay`
only when it differs, one call at a time. The server outlives the screen
by ten minutes, because asbplayer takes up to ten seconds to reconnect.

The screen shares its parts with the video player (`ui/components/`): `TappableLine` (tap → word and its
bounds), `SubtitleLineRow` (time + text), and `LineDock`, `PlayPauseButton` and `PlayerSeekBar` in
`PlayerControls.kt`. asbplayer doesn't tell the video's length, so the seek bar ends with the last line.

`AsbplayerCardMiner` seeks to the line, sends `mine-subtitle` with `postMineAction: 0` (kept in asbplayer's
history, not sent to its Anki), reads audio and picture back from `get-mining-history` and builds the
card with `CardMiner`. The recording goes through `AsbClipAudio` first (decode, `AudioPcm.normalize`, AAC), like
the app's own clips, unless *Normalize volume* is off. `AsbName` takes the video's name from the subtitle
track's file name, because Netflix's tab title is only "Netflix".

### Videos on the computer (`remote/player/`, `web-player/`)

Here the app owns the subtitles and the page owns playback. `PlayerLink` runs the same `WebSocketServer` on port 8767 with
`HttpPages` for plain requests: `GET /<token>` is the page, `/<token>/ws` the socket, `POST /<token>/answer?id=`
brings a file the app asked for (a clip, a picture, an episode's audio) and `POST /<token>/subtitle` a subtitle file.
Messages are `PlayerCommand` (app → page, `cmd`) and `PlayerReport` (page → app, `event`), mirrored in
`web-player/src/link.ts`. The newest page wins. The idle timeout is 150 s, because a hidden tab's timers run once a minute.

- **Page** (`web-player/`, TypeScript, built by `pnpm build` into one file, `assets/player/index.html`, which is committed).
  Browsers can't switch audio tracks, so mediabunny demuxes the file and feeds Media Source Extensions with the chosen
  track; nothing is re-encoded. Plain http is not a secure context: no File System Access, WebCodecs or AudioWorklet, which is also
  why a folder can't be reopened by itself. `history.ts` keeps what was watched in `localStorage`, `browser.ts` draws the folders.
- **Subtitles** (`PlayerSubtitles`) implement `SubtitleWorkbench`, the interface the Sync panel works on; the local player's is
  `VideoWorkbench`. `SubtitleShelf` keeps the synced lines per video file name in `files/player-subtitles`.
- **Sync to audio** asks the page for the whole audio track (cut, not recorded) and runs `SpeechDetector` here.
- **Cards** use `VideoCardMiner` with the clip and picture from the page.
- The screens share `LineStageLayout`, `StageLine` and `LineTranscript` (`ui/components/`) with the asbplayer remote.

## Local audio (`localaudio/`)

- **Read in place, index copied.** `LocalAudioLibrary` keeps a SAF tree grant on the picked folder
  (`user_files`, or the add-on folder above it). SQLite needs a real file, so only `entries.db` is
  copied to `noBackupFilesDir/local-audio/` (re-copied when its size/date change, `LocalAudioTree.copy`);
  the audio is opened through `DocumentsContract`.
- **No listing of big folders.** `ExternalStorageProvider` document ids are paths
  (`primary:local-audio/<source>_files`), so a file id is `<folder id>/<file>` (`LocalAudioTree.fileId`);
  other providers are walked level by level.
- **No built-in sources.** `LocalAudioIndex.sources` reads the `source` values from `entries.db`
  ordered by their first row id (the add-on indexes sources one at a time in its priority order);
  `LocalAudioSources.resolve` gives each the add-on's `<id>_files` folder unless the folder's
  `config.json` names a path/display template. Folder and copied index are per study language
  (`LocalAudioPrefs.folder`, `no_backup/local-audio/<code>/`).
- **Same query as the add-on** (`LocalAudioSources.query`, unit-tested): `expression = ? AND
  (reading IS NULL OR reading = ?)`, ordered by source priority then reading.
- **Cards** — `CardMiner.fetchWordAudio` asks `LocalAudio.clipFor` before `WordAudio` (online). The
  clip keeps its extension; AnkiDroid stores Ogg Opus as `.oga` (named from the MIME type).
- **Server** — `LocalAudioServer`: `ServerSocket` on `127.0.0.1:5050`, the add-on's routes
  (`/?term=&reading=&sources=` → `audioSourceList` JSON, `/<source>/<file>` → bytes,
  `safeRelativePath` refuses `..`). Started by `LocalAudio.start()` from `DsmApp.onCreate` while
  a folder is set and its switch is on.

## AI explanations (`ai/`)

- **Providers are data, protocols are code.** `AiProvider` rows (`AiProviders.ALL`) name a base URL,
  key page, protocol and quirks (`modelsUrl`, `hasSessionHeader`, `extraBody`); `AiProtocol` is one of
  OpenAI Chat Completions, Anthropic Messages, Gemini `streamGenerateContent`. `AiWire` builds URLs,
  headers and bodies, `AiStream` parses SSE events, model lists and error bodies (both pure, unit
  tested); `AiClient` (OkHttp) streams `AiDelta`s. A new provider is usually one row.
- **Settings** (`AiPrefs`, DataStore): master switch, mode (app / API), provider, per-provider key
  (AES-GCM with an Android Keystore key, `AiKeyStore`), model and base URL, prompt edits (built-in
  id → template) and custom prompts (JSON), default prompt, card placement.
- **Prompts** (`AiPrompts`, `AiPromptRenderer`): built-ins keep their `original`, so an edit is
  restorable; placeholders are filled from `AiService.lookupContext` (word, sentence, lemma, reading,
  first definition as plain text, study language).
- **Popup** (`ui/components/AiAnswerPanel.kt`, `AiPopupState.kt`): `AiHeaderButton` + `AiOrDefinition`
  wrap the existing lookup card/dialog; answers are cached per prompt for the popup's lifetime.
- **Models are never a fixed list**: `AiClient.models` reads the provider's list (Gemini's filtered by
  `AiStream.NOT_CHAT`, OpenRouter's `:free` first); presets only hold a default (an alias where one
  exists) and `modelHints`. When a request fails because the model is gone (`AiModels.isModelGone`:
  404/410, or 400 naming the model), `AiService.replacementModel` picks the best live model by hints,
  saves it, and `AiPopupState.ask` retries once with a notice.
- **Errors** (`AiFailure`): every failure becomes a kind (offline, timeout, key refused, credits,
  rate limit, busy, model gone, empty answer, other) with title + advice + the provider's message;
  `AiErrorBlock` shows only the actions that kind allows. A body without SSE events is parsed whole
  (`AiStream.parseWhole`); no text at all is an error, not an empty success.
- **App hand-off** (`AiApps`): `ACTION_SEND` text/plain to a known AI app's package (manifest
  `<queries>`), new task, clipboard copy for apps not known to prefill.
- **Cards** (`AiCardNotes`): a finished popup answer is kept per expression for 30 min;
  `CardMiner.mine` applies it after `buildCard` — Markdown → HTML (`AiMarkdown.toHtml`) appended
  or prepended to the glossary, or `AnkiCard.aiExplanation` → `CardFields.AI_EXPLANATION`, which is
  never part of our own note types (AnkiDroid's API can't add fields to an existing one).

## Dictionary compatibility

Yomitan/Yomichan format 3 (and legacy format 2) zips are supported:

| Bank | Usage |
| --- | --- |
| `index.json` | title, revision, languages, frequency mode |
| `term_bank_N.json` | `[expression, reading, definitionTags, rules, score, glossary, sequence, termTags]` |
| `kanji_bank_N.json` | `[character, onyomi, kunyomi, tags, meanings, stats]` |
| `tag_bank_N.json` | tag metadata shown as chips |
| `term_meta_bank_N.json` / `kanji_meta_bank_N.json` | frequency and pitch metadata |
| `styles.css` + images | applied in the popup WebView (images served lazily from the zip, >1600 px downscaled); images stored as Anki media on cards |

Glossaries may be strings, arrays, image definitions, deinflection entries or structured content
(div/span/ul/table/ruby...), all parsed and rendered.

## Compatibility notes

- **AnkiConnect** is plain HTTP; the app ships a network security config that permits cleartext so
  LAN/emulator URLs work. Only user-configured AnkiConnect traffic is affected.
- **AnkiDroid API**: current AnkiDroid releases take `addNote(modelId, deckId, ...)`. If a note type
  was just created through the API and the backend refuses it, the app retries with the built-in
  *Basic* note type so your card is still created. Tested against AnkiDroid 2.24.1 (works,
  including media); AnkiDroid 2.25.0 has a provider bug with freshly-created note types.
- **DroidDeck** (Steam games on Android): text works like any game. Its `targetSdkVersion` is 28,
  so Android blocks other apps from capturing its audio (see
  [Droid-Deck/DroidDeck#1314](https://github.com/Droid-Deck/DroidDeck/issues/1314)); use the
  microphone fallback. The game pauses itself whenever it loses focus (e.g. the capture consent
  dialog); tap *再開* to continue. Keep the text area on the dialogue box only — side buttons
  (スキップ, クイックロード) inside it get logged as lines.
- **Emulator**: with a headless emulator, starting MediaProjection can black out the emulated
  display (SwiftShader/host GPU limitation). OCR, lookup, audio encode and Anki paths are all
  testable; for end-to-end screen capture use a device or a windowed emulator.

Deeper implementation notes, pitfalls and design invariants for contributors are in [AGENTS.md](../AGENTS.md) (*Gotchas learned the hard way*).
