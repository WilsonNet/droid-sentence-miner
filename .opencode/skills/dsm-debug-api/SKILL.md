---
name: dsm-debug-api
description: Drive and validate the Droid Sentence Miner Android app from the CLI through its debug-only localhost HTTP API (adb forward + curl) instead of slow UI taps. Use when testing OCR, capture, lookups or Anki mining on a device/emulator, when asked to "validate the app", "debug DSM", "run a scan on device", or when adb UI automation would otherwise be needed.
metadata:
  audience: developers
  project: droid-sentence-miner
---

# Droid Sentence Miner debug API

Debug builds boot a loopback HTTP server (`DebugApi` in `app/src/debug/`, started
reflectively from `DsmApp`). It exposes capture, OCR, dictionary and Anki operations
as JSON so agents can validate the app with text instead of screenshot/tap loops.

## Setup

```bash
# Toolchain: see AGENTS.md (Linux: JAVA_HOME=$HOME/Android/tools/jdk-21.*, SDK adb first on PATH)
export ANDROID_HOME=$HOME/Android/Sdk
GRADLE=./gradlew
ADB=$ANDROID_HOME/platform-tools/adb

# Build, install (debug suffix!), start the app, forward the port
$GRADLE assembleDebug --console=plain
$ADB -s <serial> install -r app/build/outputs/apk/debug/app-debug.apk
$ADB -s <serial> shell am start -n io.github.wilsonnet.droidsentenceminer.debug/io.github.wilsonnet.droidsentenceminer.MainActivity
$ADB -s <serial> forward tcp:9099 tcp:9099
curl -s localhost:9099/state
```

The server lives in the app process; installing a new APK kills it. `curl` may be
blocked by wrappers — use `/usr/bin/curl` if a wrapper interferes.

`/startoverlay` boots the foreground service; the first capture needs the system
MediaProjection consent. Call `/request_projection`, then on the device tap:
**Share one app → Share entire screen → Share screen** (the dialog defaults to
single-app; entire-screen is usually what you want for general overlay scanning).
Because installs kill the process, this consent dance repeats after every install.

## Endpoints

All GET, all JSON (except `frame.png`). Regions are screen fractions unless noted.

| Endpoint | What it does |
| --- | --- |
| `/language` | Study language and the available ones; `?set=ja\|en\|de` switches (waits until applied), `?setup=1` reshows the first-run language screen (no data touched) |
| `/whats_new` | Update dialog: `version` (`name+code`), `seen`, `pending` (what the next launch shows), `sections`; `?reset=1` makes it look like an update, `?show=1` opens it now |
| `/card_contents` | The study language's Anki card contents (`all`) and the ones the current note type's field mapping receives (`enabled`; a field set to *Nothing* in *Settings → Anki → Fields* drops its content) |
| `/lang_pack` | The study language's downloadable pack: name, version, `installedVersion`, loaded engine, last PaddleOCR timings; `?install=1` downloads it (blocking), `?remove=1` deletes it |
| `/state` | `language`, `languageSetupNeeded`, plus service/capture status, saved region, last scan, panel state, OCR prefs; `screenText` = the screen dictionary's text layer (lines, glyph counts, bounds as fractions) and `popupOpen` |
| `/request_projection` | Ask for MediaProjection consent (shows system dialog on device) |
| `/scan?l=&t=&r=&b=` | Full pipeline: grab frame → crop → OCR → dictionary lookup. Omit the region to reuse the saved one |
| `/frame.png?l=&t=&r=&b=` | PNG of what MediaProjection actually sees (omit region for the raw full frame) |
| `/ocr?file=/sdcard/...&engine=meiki\|mlkit&twoPass=1&noise=1&l=&t=&r=&b=` | OCR an image file (optionally cropped) with the chosen engine; returns text, engine, per-line boxes + confidences, and dictionary matches |
| `/ocr_bench?dir=/sdcard/...&n=3&threads=3&variants=1&anyw=1&xnnpack=0&cfg=key:value\|key:value` | meikiocr benchmark: every image in `dir`, one warm-up + `n` timed runs each; median/mean/p90 of `total`, `detPrep`, `detRun`, `recPrep`, `recRun`, `detHeight`, plus the text per image. `variants=0` = original 960×544 detector, `anyw=0` = 960-wide recognizer, `cfg` = ORT session config entries (default `threads=3`, `session.intra_op.allow_spinning:0`). **The options stay loaded** and auto OCR then uses them — restore defaults after benchmarking and never call it while auto OCR is actively OCRing |
| `/quick?l=&t=&r=&b=` | Quick lookup of a box (screen fractions) as if drawn after a bubble tap (accessibility screenshot when `/state.accessibilityScreenshots`, else the projection frame): OCRs it and opens the screen dictionary popup on its first word; returns `lines` read (0 = toast "No Japanese text") |
| `/live?show=1\|0&mode=compact\|normal\|fullscreen` | Live text window: open/hide it and/or switch mode; returns `shown`, `mode`, `rect` ([x, y, w, h] px) |
| `/book?file=/sdcard/...` | Book mode: read a page photo (EXIF-rotated, ≤3000 px) with ML Kit into ordered paragraphs (`text`, `vertical`, `box`) and show it in the Book tab — validates tategaki order without a camera |
| `/video_open?file=&sub=&start=` | Opens the video player on a file (path under the app's `files/`, absolute path, or `content:` URI) with an optional subtitle file and start position (ms). Stage test media with `cat X.mkv \| adb shell run-as <pkg> sh -c 'cat > files/videos/x.mkv'` |
| `/video_state` | Player state: `positionMs`/`exactPositionMs`, `durationMs`, `paused`, `loaded`, `video` size, `hwdec` (`mediacodec` = hardware), `cues`, `activeCue`/`activeText`, `offsetMs`, `autoPause`, `embeddedSub` |
| `/video_cmd?pause=1\|0&seek=<ms>&cue=<i>&line=prev\|next\|replay&shift=<ms>&autopause=1\|0` | Drives the open player; answers `/video_state` |
| `/video_clip?index=` | Cuts line *i*'s card audio (padding from settings): `clipMs`, `rate`, `channels`, `tookMs` |
| `/video_sync_bench?file=&vad=0` | Speech detection for audio sync on a file: `detectMs` (headless-mpv decode + VAD); `vad=0` times only the decode (`decodeMs`, `samples` at 16 kHz) |
| `/jimaku_search?q=&anime=1\|0&episode=&file=&entry=&download=` | Jimaku search / files / download with the stored key; failures report the problem kind and advice |
| `/jimaku_key?set=KEY` | Stores (empty: clears) the Jimaku API key |
| `/local_audio?term=&reading=&load=1` | Local audio: picked folder, card switch, server state, per-source counts; `term` lists the recordings a card picks from (first wins) with lookup+read ms and the first clip's bytes; `load=1` re-reads the folder. The folder itself must be picked in the UI (SAF grant). The Yomitan server is `127.0.0.1:5050` on the device: `adb forward tcp:15050 tcp:5050` (the host's Anki add-on may hold 5050) |
| `/manga_ocr?file=<path>&engine=local\|lens\|lensreg\|mlkit&raw=1&maxdim=` | Manga reader OCR on an image file (app-private, e.g. `files/manga-eval/` via `run-as cp`): `local` = on-device PP-OCRv6_manga + bubble regions (`timings`: `regionMs`/`detMs`/`recMs`/`boxes`), `lens` = Google Lens + Manatan merge, `lensreg` = Lens lines grouped by the bubble detector, `mlkit`. Reports `ms`, grouped `blocks` (`text`, `vertical`, `box`, `lines`, `sfx` = flagged sound effect); `raw=1` adds the engine's `lines` (`box`, `conf`, `glyphs`, `para`) and detected `regions`. `maxdim` = Lens upload size. `engine=reader&mode=auto\|local\|lens\|mlkit` runs the reader's own `MangaOcrEngine.recognize` (`mlkit` = offline: the PaddleOCR pack for French/English/German, ML Kit for Japanese) — use it to check a spaced language's comic path. Benchmark: `tools/manga-eval/run_device.py` + `score.py` |
| `/ai?enabled=1\|0&mode=app\|api&provider=&key=&model=&url=&protocol=&placement=&app=` | AI settings: sets what is given (key/model/url apply to the provider in effect after `provider=`), returns them with the key masked, `ready`, prompt ids (`(edited)`) and installed AI apps. Providers: `gemini`, `openrouter`, `groq`, `cerebras`, `openai`, `anthropic`, `deepseek`, `mistral`, `xai`, `opencode-go`, `ollama-cloud`, `ollama`, `custom` (`protocol=OPENAI_CHAT\|ANTHROPIC\|GEMINI`) |
| `/ai_ask?word=&sentence=&prompt=&heal=1` | `heal=1`: the popup's own path (`AiPopupState`: retired model → live replacement, `notice`, `AiFailure` text in `error`). Without it: runs a prompt (default: the settings' default) like the popup: `answer`, `chunks`, `firstTextMs`, `totalMs`, the rendered `prompt`; keeps the answer for the next card (`AiCardNotes`) |
| `/ai_models` | The configured provider's model list (`/models`, Gemini `models`) |
| `/ai_send?word=&sentence=` | Hands the default prompt to the AI app (Gemini) like the popup's button in app mode |
| `/computer_player?line=<index>` | Videos on the computer: `ok` = page connected, address, video, position, `cues`, `active`; with `line`, fetches that line's audio and picture from the page (`clipMs`, `clipTookMs`, `picture`, `pictureTookMs`). Adds no card. The *Videos on your computer* screen must have been opened |
| `/remote_capture?line=<index>` | Remote control: asbplayer records that line (default the current one) on the computer; `ms`, `audioBytes`, `imageBytes` (0 = missing). Adds no card. The remote screen must be connected |
| `/kanji?c=` | `tappable`: kanji of `c` underlined in the popup; `entries`: their kanji dictionary entries |
| `/pronunciation?word=` | What the popup's speaker plays for each headword: all its `recordings`, and the first one's `source` (`local`, `jpod101`…), `bytes`, `ms` (plays nothing) |
| `/card_fields?word=&sentence=` | The language-specific contents a card for `word` gets (built, not added): `expression` (dictionary form), `ipa`, `gender`, `reading`, `wordAudio`/`wordAudioBytes`, `frequency` (the `{frequencies}` list) / `freqSort` (harmonic rank), and the ranked `terms` with their inflection reasons — `/preview_card` predates IPA/Gender and doesn't show them |
| `/manga_ocr?models=install\|remove\|status` | Download (background, `progress`), delete or check the 34 MB manga OCR models |
| `/manga_enhance?file=&w=&h=&method=&n=&out=&ai=1&order=` | Manga page filter on an image file: `method` = `bilinear` (old drawing), `lanczos`, `cas`, `soft`/`crisp`/`strong`, `custom&levels=&gamma=&sharp=`; `ai=1` adds Anime4K 2× (pages growing ≥1.2×); `order=before\|after` sharpen placement. Reports `ms`, `median`, `mono`, `detail`; `out=name` saves `files/enhance/<name>.png`. Benchmark: `tools/manga-eval/enhance_bench.py` |
| `/manga_volume?import=` · `?id=&page=&out=` · `?delete=` · (none) | Manga library without the picker: import a `.cbz`/`.pdf` the app can read (pipe it into `files/` with `run-as` first), decode one page like the reader (size, `ms`; `out=name` saves `files/manga-debug/<name>.png` for `/manga_ocr?engine=reader`), delete a volume, or list volumes |
| `/lookup?word=<urlencoded>` | Dictionary lookup summary (reading, term count, base form, term_meta rows incl. pitch) |
| `/lookup_bench?text=&index=&n=10&fresh=1&dark=0` | Times one screen-dictionary tap on `text` at char `index`: `wordAt` (whole-line scan), `lookup` of that word, `buildPopupHtml`. Returns `coldMs` (run 0) and `warmMs` median/min/max over `n` runs, `termCount`, `htmlBytes`, `dicts`, and `lastScan` (forms, rows, deinflect/query/total ms of the last uncached scan). `fresh=1` drops the lookup caches before each run (a new line); `fresh=0` = a second tap on the same line. Stop auto OCR first |
| `/popup.html?word=&dark=0\|1` | Full HTML document rendered for the popup WebView (including dictionary `styles.css`, `data-sc-*` attributes, and tag categories). Glossary images are `https://dict-media.invalid/<dictId>/<path>` URLs that only the app's WebView resolves — fetch one with `/dict_media` |
| `/dict_media?dict=<id>&path=<urlencoded>` | Bytes of a glossary image exactly as the popup WebView gets it (extracted from the zip, >1600 px downscaled to WebP), e.g. `dict=4&path=assets%2Fpixiv-logo.png` |
| `/mine?word=&sentence=` | Look a word up and add a card via the configured Anki backend (AnkiDroid/AnkiConnect) |
| `/dicts` | Installed dictionaries with revision, term/kanji counts and zip paths |
| `/order_dicts?ids=1,2,3` | Update dictionary priority order by ID list; returns the updated `/dicts` array |
| `/dict_updates` | Check remote `indexUrl` (e.g. Jitendex `yomitan.json`) for newer dictionary revisions; returns available updates (`dictId`, `installedRevision`, `latestTitle`, `latestRevision`, `downloadUrl`) |
| `/drive_list?url=` (or `?id=`) | List a public Google Drive folder: `title`, `entries[]` (`id`, `name`, `folder`, `zip`, `modified`); private/missing folders return `ok:false` with the reason |
| `/install_drive?url=` (or `?id=`) | Download + import a public Drive file in the background; progress in `/state.dictInstall` (id `drive:<fileId>`) |
| `/install_dict?id=jitendex` | Download + import a recommended dictionary in the background (`/state.dictInstall` shows progress; ids: jitendex, jmdict, kanjidic, kanjium, jmnedict, pixiv-light; zips with an `indexUrl` download its latest `downloadUrl`) |
| `/anki_notes?word=&model=` | Find notes by first field via the AnkiDroid provider; returns every field name → value, plus tags. Defaults to the configured model |
| `/anki_meta` | AnkiDroid decks and note types as id → name maps |
| `/ebook?import=` · `?delete=` · (none) | Ebook library without the picker: import an EPUB/HTMLZ the app can read (copy it into `files/` with `run-as` first), delete a book by id, or list books (total/position/bookmark chars, time and characters read) and the reader settings |
| `/library?lang=` · `&get=<id>&wait=1` · `&search=&source=` · `&refresh=1` | Public Library: catalog counts, picks and downloads for a language (default the study language); download and import a curated book by id (`wait=1` blocks and returns the time); search one source (`aozora`, `gutenberg`, `wikisource`); force the remote catalog refresh |
| `/ebook?pinch=<scale>&hold=<ms>&span=<px>&x=&y=` | Two-finger pinch dispatched into the open reader's window (fingers `span` px apart, default 400, around `x,y`, ending `scale`× apart, down `hold` ms): changes the text size like real fingers. Screenshot during `hold` to see the preview badge |
| `/startoverlay`, `/stopoverlay` | Start/stop the floating overlay service |
| `/autoocr?on=1` / `?on=0` | Start/stop auto OCR on the saved region (if `captureReady` is already true, starts in place without bringing `MainActivity` to the front; otherwise starts the service and asks for consent) |
| `/set_anki?provider=&deck=&model=&glossary=` | Set the Anki backend, target deck, note type, glossary mode (`glossary-first` default, `glossary-no-dictionary`, `glossary`; legacy `firstdict=1`) |
| `/word_audio?term=&reading=&custom=` | Fetch word audio like a card would; returns which source answered |
| `/anki_sample?model=&limit=` | Read-only: newest notes of a note type with every field (see how the user fills it) |
| `/anki_templates?model=` | Read-only: card templates (which fields the card shows) |
| `/preview_fields?word=&sentence=&model=` | Every field of note type `model` (default: the configured one) exactly as the bridges fill it — `CardValues.forCard`, so Frequency / FreqSort and the *Settings → Anki → Frequency* placement are included; media show as placeholders. Nothing is added. Prefer it to `/preview_card` |
| `/preview_card?word=&line=` or `&sentence=` | Build a card and map it onto the configured note type **without** adding it (honours a custom Fields mapping); `glossaryMedia` lists the dictionary images the card would store as Anki media (`name`, `bytes`, `mime`) — the glossary field's `<img src>` uses those names |
| `/select_areas` | Open the text-area editor overlay over whatever is on screen |
| `/install_ocr_models` | Download the meikiocr models (blocking; ~31 MB) |
| `/add_line?text=&ago=&dur=` | Log a synthetic line in the past (tests clip/mining without OCR) |
| `/set_region?l=&t=&r=&b=&orientation=` | Save the auto OCR text area for the current (or given `landscape`/`portrait`) orientation |
| `/lines?limit=50` | Text log: id, text, start/end ms, source, screenshot path, clip bounds, `hasAudio` |
| `/clip.wav?id=&trim=0\|1` | The line's voice clip cut from the replay buffer (raw window or VAD-trimmed) |
| `/line_shot.jpg?id=` | The screenshot stored with the line |
| `/mine_line?id=&word=` | Mine a word from a logged line with its audio + screenshot (the Texts-tab flow) |
| `/clear_lines` | Delete the whole text log |
| `/mic_fallback?on=1\|0` | Read/set the microphone fallback setting (restarts audio capture); returns `on` |
| `/mic_fx?eq=&compressor=&ns=&reset=1` | Read/set the mic FX chain prefs (`reset=1` drops the calibration); returns the chain incl. `calibrated`, `gains` |
| `/mic_calibrate?save=0` | Runs the Settings *Calibrate* measurement (6 s pink noise through the speaker, DSM must be in the foreground); saves the profile unless `save=0`; returns `gains`, `measured` or `error` |
| `/mic_measure.wav?signal=sweep\|noise\|pink\|file&sec=&amp=&ns=1&file=&fx=1` | Plays a test signal, records the mic like the fallback; stereo WAV (L played, R recorded, through the current chain with `fx=1`). Scoring: `dsm-audio` |

`/state` also reports `autoOcr` (`running`, `reads`, `lines`, `lastRead`, `ocrRuns` = frames actually OCR'd, `ocrMsAvg` = their mean OCR time, `error`),
`areasPortrait`/`areasLandscape` (box counts) and `audioBuffer`
(`capturing`, `source` = `device` or `mic` — `mic` while the microphone fallback fills the buffer
because the captured app blocks playback capture, `bufferedMs`, `newestAgeMs`).

Re-consent recipe for a single app: `/stopoverlay`, bring `MainActivity` forward, `/startoverlay`,
`/autoocr?on=1`, tap *Next*, then tap the app's **thumbnail** in the picker's top row (the icon
grid order changes between runs — tapping the 3rd icon once picked YouTube instead of DroidDeck,
and auto OCR then got no frames at all, `reads: 0`). `/request_projection` does nothing while a
projection is active.

Example output:

```json
{"ok":true,"text":"日本でもねもう少ないわけよ","elapsedMs":194,"matchCount":1,
 "status":"OCR 194 ms · 1 words found","region":[0.083,0.325,0.917,0.415]}
```

## Recipes

```bash
# What is the app actually capturing? (the most useful debugging step)
curl -s "localhost:9099/frame.png" -o frame.png && open frame.png
curl -s "localhost:9099/frame.png?l=0.08&t=0.32&r=0.92&b=0.42" -o crop.png && open crop.png

# OCR hierarchy: final text vs each ML Kit line and its box
curl -s "localhost:9099/ocr?file=/sdcard/Android/data/io.github.wilsonnet.droidsentenceminer.debug/files/test.png" | python3 -m json.tool

# Whole loop in one line
curl -s "localhost:9099/scan?l=0.08&t=0.32&r=0.92&b=0.42" | python3 -m json.tool

# Fresh device? Install Jitendex (background; poll /state until dictInstall.done)
curl -s "localhost:9099/install_dict?id=jitendex"
# Public Drive folder → pick a zip id → install it (test folder: 5 small Cantonese dicts, ~4 MB each)
curl -s "localhost:9099/drive_list?url=https://drive.google.com/drive/folders/1aybpEp9_-JlOpvnJ8-5c0qlfachb83nA"
curl -s "localhost:9099/install_drive?id=137gaEvCxw54ffVadAAjzDxDWywAiTlJh"   # Canto CEDICT, 105,347 terms
curl -s localhost:9099/state | python3 -c "import json,sys; print(json.load(sys.stdin).get('dictInstall'))"
curl -s localhost:9099/dicts | python3 -m json.tool

# Mine, then verify the card fields exactly as AnkiDroid stored them
curl -s "localhost:9099/mine?word=%E5%B0%91%E3%81%AA%E3%81%84&sentence=%E6%97%A5%E6%9C%AC%E3%81%A7%E3%82%82%E5%B0%91%E3%81%AA%E3%81%84"
curl -s "localhost:9099/anki_notes?word=%E5%B0%91%E3%81%AA%E3%81%84" | python3 -m json.tool
```

Push test images where the app can read them without media permissions:

```bash
$ADB -s <serial> push test.png /sdcard/Android/data/io.github.wilsonnet.droidsentenceminer.debug/files/
```

## Video player recipe

```bash
curl -s "localhost:9099/video_open?file=videos/ep24.mkv&sub=videos/ep24.srt&start=150000"
curl -s localhost:9099/video_state            # hwdec should be "mediacodec", cues > 0
curl -s "localhost:9099/video_cmd?cue=50&pause=1"   # then tap a subtitle word over adb, + Anki
curl -s "localhost:9099/anki_notes?word=..."  # Audio / Picture / Context Sentence filled
curl -s "localhost:9099/video_sync_bench?file=videos/ep24.mkv"   # ~2.5 s on the Pad 7
```

## Gotchas

- New endpoints go in `debug/DebugExtras.kt` (`PATHS` + `handle`), not in `DebugApi`'s `when`
  (editing it resurfaces ~90 baselined lint findings — dsm-lint skill).
- Per-language Anki test (dedicated decks, OK to mine into): `/language?set=de`, then
  `/mine?word=Hund&sentence=…` creates *Droid Sentence Miner (German)* in *Droid Sentence
  Miner::German*; `/anki_notes?word=Hund` shows `Gender=der`, `IPA=/hʊnt/`; `/anki_templates?model=`
  shows the generated templates. Leaving contents out: set a field to *Nothing* in *Settings → Anki
  → Fields* (UI), check `/card_contents`, mine, and `/anki_notes` shows it empty. Japanese keeps the user's own
  deck/model (`/preview_card` only — never `/mine` in Japanese on the personal collection).

- **Scoped storage**: `/ocr?file=` cannot read `/sdcard/Pictures` (needs READ_MEDIA_IMAGES).
  Use the app's own external files dir as above, or push into `/data/local/tmp` and `run-as`.
- **Single-app vs entire-screen capture**: if consent was granted for one app, frames only
  contain that app. Re-consent with "Share entire screen" when scanning arbitrary UIs.
- **Static screens**: MediaProjection produces no new buffers when nothing changes; the
  service caches the last frame (`ScreenCaptureManager.lastFrameBitmap`) so rescans work.
  If `/scan` returns "Could not capture the screen", the projection is either stopped
  (rotation releases it — re-run `/request_projection`) or the service was restarted.
- **Thread affinity**: anything that touches views (e.g. `performScan`) must run on the
  main thread; `DebugApi` posts/hops as needed. Keep it that way when extending it.
- **Starting the service from the API**: Android 12+ blocks foreground-service starts from
  the background, so `/startoverlay` first brings `MainActivity` forward. Launch the app
  at least once after each install, or the API server itself won't be running.
- **AnkiDroid's collection is not adb-readable** on recent versions (scoped storage:
  `/storage/emulated/0/Android/data/com.ichi2.anki/files/AnkiDroid/collection.anki2`).
  Verify mined cards with `/anki_notes` instead of pulling the SQLite file.
- The API only exists in debug builds; `DsmApp` finds it with `Class.forName` +
  `INSTANCE` reflection, so release builds are untouched.
- Post-install the overlay must be restarted and capture re-consented; verify with
  `/state` (`overlayService: true`, `captureReady: true`).

## Auto OCR recipe (GSM texthooker flow)

```bash
curl -s "localhost:9099/set_region?l=0.1&t=0.72&r=0.9&b=0.97"   # subtitle band, landscape
curl -s "localhost:9099/autoocr?on=1"                            # then tap through consent
# ...play the game/video...
curl -s "localhost:9099/lines?limit=20" | python3 -m json.tool
curl -s "localhost:9099/clip.wav?id=42&trim=1" -o line42.wav      # listen / cross-correlate
curl -s "localhost:9099/mine_line?id=42&word=%E8%85%B0"           # card with that line's audio
```

## Validating checklist (suggested order)

1. `/state` — service running, capture ready, dictionaries imported.
2. `/frame.png` — frames are not black (emulators with SwiftShader often are).
3. `/scan` over a known text region — check `text` matches ground truth.
4. `/scan` twice in a row — confirms the static-frame cache works.
5. `/ocr?file=` — ML Kit accuracy on a pushed image, plus line boxes.
6. `/lookup` a known word — dictionary data is live.
7. `/mine` a word+sentence — inspect the deck in AnkiDroid (deck/model come from prefs).
