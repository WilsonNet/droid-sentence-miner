# AGENTS.md — working on Droid Sentence Miner

> **Feedback loop above everything:** we value the real-device feedback loop more than anything in
> this codebase — without real tests on a physical device (`Xiaomi Pad 7` `c2bd6564` or Galaxy
> phone), everything is just speculation. Always build, install, exercise the feature on real
> data (via the Debug API or `uiautomator` + `screencap`), inspect the visual/Anki result, and fix
> any glitches before considering work done.

Notes for CLI/agent-driven development of this Android app. No Android Studio is used.

## Every task ends with a docs pass

After any change to behavior, UI, settings, toolchain, debug API, dependencies or measured
numbers, update the markdown docs **in the same push**: `CHANGELOG.md` (*Unreleased*), `docs/*.md`
(features, usage, architecture, building, validation, roadmap), `README.md` (short front page only), this file, and the skills in
`.opencode/skills/` (also visible to Claude Code via `.claude/skills` and Antigravity via `.agents/skills`). The checklist of which file
owns what is in `.opencode/skills/dsm-docs/SKILL.md` — follow it before committing.

**Before writing Kotlin, read `.opencode/skills/dsm-lint/SKILL.md`**: detekt runs every rule
(ktlint_official, Compose, allRules) with warnings as errors; the skill lists the shapes that pass
the first time, the two ktlint rules that contradict each other, and how to edit legacy code
without resurfacing its baseline. Writing to it up front saves hours of lint iterations.

**Lint loop: the detekt CLI before any manual fix.** `tools/detekt.sh --fix --changed` auto-corrects
(detekt CLI + its ktlint wrapper + Compose rules, same config and baseline as Gradle) only the
changed/new files, in ~10 s, and lists what is left; fix that by hand, re-check with
`tools/detekt.sh --changed`, then run `./gradlew detektDebug detektDebugUnitTest testDebugUnitTest`
(type-resolved rules) and `lintDebug assembleDebug` once each at the end. Never use Gradle's
`-PdetektAutoCorrect` (it reformats the whole repo) and never pipe Gradle through `sort -u`.

Skills: `dsm-lint` (write lint-clean Kotlin, edit baselined code), `dsm-debug-api` (drive/validate the app over adb), `dsm-language` (add/improve a
study-language module, build/publish language packs), `dsm-navigation` (navigate DroidDeck,
MediaProjection consent dialogs, YouTube and DSM UI over adb with exact coordinates), `dsm-nightshade`
(play the Nightshade visual novel test bed: launch, load, advance, quicksave, close), `dsm-ocr-eval`
(measure OCR accuracy and latency/CPU with ground truth), `dsm-audio` (measure/tune sentence audio
and the microphone fallback FX chain against clean speech), `dsm-docs` (docs checklist),
`wisdom-increaser` (harvest lessons, coordinates and measured numbers into skills/docs after every
long task), `dsm-promo-media` (README screenshots and demo videos: phone-size capture on the tablet,
scripted mining recordings, GIF previews), `dsm-release` (signed APK → GitHub Releases on a pushed
`v*` tag).

## Releases — only when asked

Never create or push a `v*` tag unless the user explicitly asks for a release: the tag *is* the
release (`.github/workflows/release.yml` builds a signed APK and publishes it). After smoke-testing a
release on a device, uninstall the release app (`io.github.wilsonnet.droidsentenceminer`); never
uninstall the dev app (`.debug`): it is the user's daily app with their dictionaries and log. Recipe, signing key
and secrets: `.opencode/skills/dsm-release/SKILL.md`.

## NEVER launch an Android emulator (unless explicitly asked)

Never start an Android emulator (`emulator`, `android avd start`, etc.) unless the user explicitly
requests it. Launching an emulator exhausts CPU/RAM and can freeze or crash the host machine (e.g.
during a meeting). Always test on a connected physical device (`Xiaomi Pad 7` `c2bd6564` or Galaxy
phone). If the device is locked (`mInputRestricted=true` in `dumpsys window policy`) or
disconnected, wake the screen (`adb shell input keyevent 224`), send a desktop notification via
`notify-send -u critical "Droid Sentence Miner" "Please unlock or connect the tablet for testing"`,
and wait/retry rather than falling back to an emulator.

## Keep the tablet unlocked while testing — and restore it after

The Xiaomi Pad 7 (`c2bd6564`) charges from AC, not USB, so `svc power stayon usb` does nothing and
the screen locks after 30 min (secure lock: an agent can't unlock it, and DSM's network is then
blocked as `APP_BACKGROUND`). At the start of device work, while the tablet is connected:

```bash
$ADB -s c2bd6564 shell svc power stayon true
$ADB -s c2bd6564 shell settings put system screen_off_timeout 2147483647
```

When the work is finished, **always put it back** (originals: `stay_on_while_plugged_in=0`,
`screen_off_timeout=1800000`; check with `settings get` first if unsure):

```bash
$ADB -s c2bd6564 shell svc power stayon false
$ADB -s c2bd6564 shell settings put system screen_off_timeout 1800000
```

## Git

Commit as Wilson Neto <wilsonpsn@hotmail.com>. The SSH key needs a passphrase, so push over HTTPS
with the GitHub CLI token:

```bash
git -c credential.helper= -c credential.helper='!gh auth git-credential' \
  push https://github.com/WilsonNet/droid-sentence-miner.git main
```

## Toolchain

Linux (current dev box, no sudo needed — everything lives under `~/Android`):

```bash
export JAVA_HOME=$HOME/Android/tools/jdk-21.0.12.1+1   # Temurin 21 tarball
export ANDROID_HOME=$HOME/Android/Sdk                   # sdk.dir is also in local.properties
export PATH="$HOME/.local/bin:$JAVA_HOME/bin:$ANDROID_HOME/cmdline-tools/latest/bin:$ANDROID_HOME/platform-tools:$ANDROID_HOME/emulator:$PATH"
GRADLE=./gradlew
ADB=$ANDROID_HOME/platform-tools/adb
```

macOS: `JAVA_HOME=/opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home`, same SDK layout.

**Android CLI** (`android`, installed to `~/.local/bin`) handles SDK packages, emulators, screenshots,
UI dumps and docs: `android sdk install platforms/android-36 build-tools/35.0.0 emulator`,
`android layout --no-idle --flat`, `android screen capture -o s.png`, `android docs search "..."`.
`android init` / `android skills add <id>` install its agent skills.

Use the SDK's `adb` (first on `PATH` above). A distro `/usr/bin/adb` of a different version
kills the server on every call and devices flap between `device` and `offline`.

Debug builds are named "Droid Sentence Miner (Dev)" (`app/src/debug/res/values/strings.xml`), so
they're told apart from a release install in the launcher. They are signed with the committed `app/debug.keystore`, so APKs built on any machine
upgrade each other in place (no uninstall, dictionaries survive).

Versions: AGP 8.13.2, Kotlin 2.3.21, KSP 2.3.12, compileSdk 36, minSdk 26, targetSdk 35,
Compose BOM 2024.12.01, Room 2.8.5, ML Kit Japanese 16.0.1, ONNX Runtime Android 1.31.0,
AnkiDroid API v2.24.1 (JitPack), libmpv `dev.jdtech.mpv:libmpv` 1.0.0 (mpv 0.41; 1.1.0 needs compileSdk 37). APK ships arm64-v8a, armeabi-v7a and x86_64 only (`ndk.abiFilters`).

## Common commands

```bash
# Lint loop (see dsm-lint): CLI on your files first, ~10 s per run
tools/detekt.sh --fix --changed      # auto-correct + list what is left; then hand fixes
tools/detekt.sh --changed            # diagnose only
$GRADLE detektDebug detektDebugUnitTest testDebugUnitTest --console=plain -q   # type-resolved rules + tests
# Full PR CI gate (.github/workflows/ci.yml), once before committing
$GRADLE detekt detektDebug detektDebugUnitTest lintDebug testDebugUnitTest assembleDebug --console=plain

# NEVER launch an Android emulator! It kills the host machine. Always test on the physical device
# (Xiaomi Pad 7 `c2bd6564` or Galaxy phone). If the tablet is locked (`mInputRestricted=true` in
# `dumpsys window policy`), wake it (`input keyevent 224`) and send a desktop notification with
# `notify-send -u critical "Droid Sentence Miner" "..."` asking the user to unlock it.

# Install / permissions (debug builds are suffixed .debug and labeled "Droid Sentence Miner (Dev)")
$ADB -s <serial> install -r app/build/outputs/apk/debug/app-debug.apk
$ADB -s <serial> shell appops set io.github.wilsonnet.droidsentenceminer.debug SYSTEM_ALERT_WINDOW allow
$ADB -s <serial> shell pm grant io.github.wilsonnet.droidsentenceminer.debug android.permission.RECORD_AUDIO
$ADB -s <serial> shell pm grant io.github.wilsonnet.droidsentenceminer.debug android.permission.POST_NOTIFICATIONS
$ADB -s <serial> shell pm grant io.github.wilsonnet.droidsentenceminer.debug com.ichi2.anki.permission.READ_WRITE_DATABASE
```

## Website (`site/`)

Marketing site + docs are a separate Node project in `site/`: Astro 7, Starlight docs under
`/docs/`, Tailwind CSS v4 via `@tailwindcss/vite`, strictest TypeScript (`astro/tsconfigs/strictest`
plus `noUncheckedIndexedAccess`, `exactOptionalPropertyTypes`, `noPropertyAccessFromIndexSignature`,
`noUncheckedSideEffectImports`, `verbatimModuleSyntax`) and Biome 2 with **all rules + all nursery
rules** enabled (`--error-on-warnings` in CI). Astro checks are the authority for `.astro`; Biome
cannot see template usage, so `noUnusedVariables`, `noUnusedImports` and `noUnresolvedImports` are
off for `.astro` only. Other intentional exceptions are listed in `site/biome.json`.

```bash
cd site
pnpm install
pnpm dev      # http://localhost:4321/droid-sentence-miner/  (docs at /docs/)
pnpm check    # astro check + biome check --error-on-warnings
pnpm build    # static output in site/dist
```

News posts are `src/content/news/*.md` (newest = landing feature section; `draft: true` = dev only; steps in `dsm-release`).

Big features have their own pages (`src/pages/<feature>.astro` on `FeatureLayout`, listed in
`src/lib/features.ts`: public library, ebook reader, manga reader, video player, games and video); library numbers
come from the app's catalogs via `src/lib/library.ts`. Local Node must be ≥ 24 and pnpm ≥ 12 (`package.json` engines; asdf pnpm shim trap in `site/README.md`).

Deployed by `.github/workflows/site.yml` (GitHub Pages, source = GitHub Actions) on pushes touching
`site/`. Astro `site` = `https://wilsonnet.github.io`, `base` = `/droid-sentence-miner`; internal
links must use `withBase()` (`src/lib/url.ts`) or Starlight's own handling. `site/README.md` has the
project layout and content rules.

## Debug API (text control over adb)

Debug builds start a loopback HTTP API from `DsmApi`/`DebugApi` (`app/src/debug/`,
reflective boot in `DsmApp`), so validation is `curl`, not screenshot loops:

```bash
$ADB -s <serial> forward tcp:9099 tcp:9099
curl -s localhost:9099/state
curl -s "localhost:9099/scan?l=0.08&t=0.32&r=0.92&b=0.42" | python3 -m json.tool
curl -s localhost:9099/frame.png -o frame.png   # what MediaProjection actually sees
curl -s "localhost:9099/ocr?file=/sdcard/Android/data/io.github.wilsonnet.droidsentenceminer.debug/files/test.png"
curl -s "localhost:9099/lookup?word=%E3%81%AA%E3%81%84"
curl -s "localhost:9099/mine?word=%E3%81%AA%E3%81%84&sentence=..."   # Anki card via configured backend
```

Endpoints: `/state`, `/scan`, `/frame.png`, `/ocr` (`l,t,r,b` crops the file first),
`/ocr_bench?dir=&n=&threads=&variants=&anyw=&xnnpack=&cfg=` (meikiocr per-stage timings over a folder), `/lookup`, `/lookup_bench?text=&index=&n=&fresh=` (tap → popup HTML timings), `/popup.html?word=&dark=` (exact popup WebView HTML), `/dict_media?dict=&path=` (a glossary image as the popup gets it), `/mine`, `/dicts`, `/order_dicts?ids=`, `/dict_updates`,
`/language?set=ja|en&setup=1` (study language; `setup=1` reshows the first-run screen), `/lang_pack?install=1|remove=1`,
`/word_audio?term=`, `/autoocr?on=1|0`, `/lines?limit=`, `/clip.wav?id=&trim=0|1`, `/line_shot.jpg?id=`, `/mine_line?id=&word=`,
`/set_region?l=&t=&r=&b=&orientation=`, `/clear_lines`, `/add_line?text=&ago=&dur=`,
`/quick?l=&t=&r=&b=` (bubble quick lookup of a box), `/whats_new?reset=1|show=1` (update dialog), `/manga_ocr?file=&engine=local|lens|lensreg|mlkit&raw=1` (manga page OCR; `?models=install|status` downloads the manga models), `/manga_enhance?file=&w=&h=&method=&ai=1` (manga page filter benchmark), `/manga_volume?import=|id=&page=&out=|delete=` (manga library: import `.cbz`/`.pdf`, decode a page),
`/card_contents` (Anki contents the current field mapping receives), `/ai`, `/ai_ask`, `/ai_models`, `/ai_send` (AI explanations), `/card_fields?word=&sentence=` (a card's IPA/gender/lemma/word audio/frequency, not added), `/kanji?c=` (kanji tappable in the popup + entries), `/pronunciation?word=` (what the speaker plays), `/preview_fields?word=&model=` (every field of a note type as the bridges fill it), `/install_ocr_models` (meikiocr download), `/ocr?engine=meiki|mlkit`, `/select_areas` (opens the area editor),
`/install_dict?id=jitendex|jmnedict|pixiv-light` (background install; progress in `/state.dictInstall`),
`/drive_list?url=` (public Drive folder listing), `/install_drive?url=` (public Drive file, same progress),
`/anki_notes?word=` (field-level card verification via the AnkiDroid provider),
`/anki_meta` (decks + note types), `/ebook?import=|delete=|pinch=` (ebook library, pinch injection), `/library?lang=&get=&wait=1&search=&source=&refresh=1` (public library), `/book?file=` (book-mode page OCR → paragraphs, shown in the Book tab), `/live?show=1&mode=` (live text window), `/mic_fallback?on=`, `/mic_fx`, `/mic_calibrate`, `/mic_measure.wav` (speaker→mic recordings, see `dsm-audio`), `/startoverlay`, `/stopoverlay`, `/request_projection`, `/video_open?file=&sub=&start=`, `/video_state`, `/video_cmd?pause=&seek=&cue=&line=prev|next|replay&shift=&autopause=`, `/video_clip?index=`, `/video_sync_bench?file=&vad=0`, `/jimaku_search?q=&anime=&episode=`, `/jimaku_key?set=`, `/local_audio?term=&reading=&load=1`, `/remote_capture?line=` (asbplayer records a line; no card), `/computer_player?line=` (the computer's player: state, a line's audio and picture; no card).
Regions are screen fractions.
See `.opencode/skills/dsm-debug-api/SKILL.md` for the full reference and recipes.

## Gotchas learned the hard way

- **Study language** (`lang/`, `Languages.current`, pref `language`): generic code must ask the
  module (`isTargetChar`, `candidateLengths`, `deinflect`, `normalizeOcr`, `joinRows`,
  `isRubyChar`…), never hard-code kana checks — that's how English got `!`→`！` and dashes→`ー`.
  Dictionaries are per language by `sourceLanguage` (`null` = Japanese, all pre-language
  imports; sniffed on import when `index.json` has none). Pref `ocr_engine = meiki` means "the
  language's downloadable engine" (meikiocr for ja, the pack's PaddleOCR for en); `mlkit` forces
  ML Kit. A wrong study language set by mistake looks like a broken dictionary: the popup's empty
  state (`NoEntryFound`, `LanguageGuess`) names the language and offers a switch, and
  `ReselectOnLanguageSwitch` re-picks the word with the new scanner. A fresh install shows `LanguageSetupScreen`; installs with dictionaries silently get
  `ja`. `chooseLanguage` must apply even when the value is unchanged (DataStore doesn't re-emit,
  the first-run *Continue* did nothing). Adding a language: `.opencode/skills/dsm-language`.
- **English OCR = PaddleOCR pack** (`ocr/PaddleOcr.kt`, `PaddleDecoder`, `LanguagePacks`):
  PP-OCRv5 mobile det + PP-OCRv6 small rec, axis-aligned DB boxes, BGR input, rec height 48,
  CTC with the dictionary's last class = space. ML Kit's bundled *Japanese* model reads English
  too (zero APK cost) but WER 12 % vs 3.5 %. The pack zip is a GitHub release `lang-en-1`
  created with `--latest=false` (the in-app updater reads `releases/latest`); sha256 in
  `EnglishLanguage.pack`. Test without a release by `run-as cp` of the unzipped pack into
  `files/lang/en`.
- **Linters are strict on purpose** (`config/detekt/detekt.yml` allRules + ktlint_official +
  Compose rules; Android Lint `checkAllWarnings`/`warningsAsErrors`; Konsist `ArchitectureTest`).
  **Read `.opencode/skills/dsm-lint/SKILL.md` before writing Kotlin/Compose code** so it passes
  on the first run without wasted iterations.
  Old findings live in `app/detekt-baseline*.xml` / `app/lint-baseline.xml`; touching an old file
  resurfaces its findings — fix them, don't regenerate the baseline over new code. Two ktlint
  rules disagree on expression bodies (`FunctionSignature` vs `MultilineExpressionWrapping`):
  use a block body. Raising `maxLineLength` on signature rules reflows the whole codebase — don't.
  Format with `tools/detekt.sh --fix` (Maven Central jars download fine; it skips files that have
  baselined findings), not by hand and not with Gradle's autocorrect.
- **Word audio is per language** (`LanguageModule.wordAudioSources`, `lang/WordAudioSource.kt`):
  Japanese = JapanesePod101 → its search → Jisho; English = Wiktionary (Commons `En-us-*.ogg`) →
  Lingua Libre (Commons `LL-Q1860 (eng)-<speaker>-<word>.wav`, via `linguaLibrePrefix`). A
  language never queries another's sources. dictionaryapi.dev was evaluated: its media server
  answered 502 and its files mirror Commons. Failures log under `DSM-WordAudio` with the
  exception (Android drops stack traces for `UnknownHostException`).
- **Wikimedia needs a User-Agent**: `upload.wikimedia.org` and the Commons API answer 403 to
  okhttp's default agent — `WordAudio` sends `COMMONS_UA` (English word audio).

- **Auto OCR / text log / replay buffer** (GSM model): `AutoOcrController` polls new frames,
  OCRs the saved region, and `TextLineTracker` turns stable reads into lines (start = first
  differing read). `AudioRingBuffer` keeps the last N minutes of mono 24 kHz playback audio by
  wall-clock time; a line's clip is `[start − before, min(end, next.start) + after]`
  (`ClipWindow`), then `VoiceTrimmer`. Lines live in a separate Room DB (`textlog.db`) —
  never add tables to `dict.db`, it uses destructive migration and would wipe dictionaries.
- **OCR engine = meikiocr by default** (`ocr/MeikiOcr.kt`, ONNX Runtime): a line detector + a
  character recognizer trained on Japanese games, ported from the reference Python pipeline
  (BGR input in [0,1], detector letterbox to 960x544 top-left, recognizer lines resized to height
  32 and padded to 960, NMS on x-intervals — `MeikiDecoder`). Models (LGPL-3.0, 31 MB) are
  downloaded on demand by `MeikiModels` into `files/models`; until then `AppContainer.ocrEngine()`
  falls back to ML Kit. One shared instance, `synchronized`: auto OCR and `/ocr` calls serialize,
  so benchmark with auto OCR stopped. Measured 3–19× fewer character errors than ML Kit on game
  and subtitle fonts — numbers and recipe in `.opencode/skills/dsm-ocr-eval/SKILL.md`.
- **meikiocr model cuts & defaults** (`tools/meiki-variants`, `assets/meiki`, `MeikiOcr.Options`):
  both ONNX models bake their input size into constants (pos-embed, anchors, level sizes). The cuts
  keep the original normalized frame — the detector "sees the top H rows of a 544 frame"
  (anchor/pos-embed rows sliced, GridSample y scaled by 544/H), the recognizer any width W (AIFI
  still gets all 30 tokens, the missing ones are the original's black-padding tokens) — so
  `orig_target_sizes` stays (960/scale, 544/scale) and (960, 32). Regenerating the constants for the
  small frame instead garbles text (box heights come out 3.4× short). The graphs' initializers are
  external data pointing *into the downloaded originals* (offsets), so `MeikiModels.installVariants`
  only copies them when the originals' SHA-256 match. Height = smallest cut ≥ content + 32 rows
  (`MeikiDecoder.detectorHeight`; tighter drifts), width = widest line + 64 (`recognizerWidth`).
  Default options are `threads = 3, session.intra_op.allow_spinning = 0`: on Xiaomi Pad 7 vs the
  544×960 / 4-spinning-thread original, cuts + `t=3, spin=0` drop live latency and CPU core-time per
  OCR from 185 → 114 ms and 768 → 350 CPU-ms under Nightshade (`Nightshade.exe` ~80 % CPU), and from
  159 → 93 ms and 699 → 311 CPU-ms (173 % → 78 % continuous CPU) on live YouTube hardsubs. Tried and
  slower on S24+ (idle): XNNPACK EP (2×) and thread affinity. Full table: `.opencode/skills/dsm-ocr-eval/SKILL.md`.
  `OcrTextFixes` (applied in `OcrPostProcessor.toSentenceText`) turns 一 after kana into ー,
  except before counters (もう一つ, お一人).
- **Text areas are per orientation** (`DsmPrefs.autoAreas(landscape)`, encoded by `TextArea`):
  fractions drawn in portrait point at the wrong pixels once a video/game goes fullscreen
  landscape (this truncated sentences before). `/set_region` writes the current orientation
  (or `&orientation=landscape|portrait`). Auto OCR pauses (`AutoOcrController.paused`) while
  `MainActivity` is resumed, the panel/area editor is open, or a single-app capture's app is not
  visible (`MediaProjection.Callback.onCapturedContentVisibilityChanged`, API 34).
- **Anki field mapping** (`AnkiFieldMapper`): aliases are in *preference* order, not field
  order. Anime Cards (the user's note type: Word, Graph, Reading, Glossary, Context Sentence, Word
  Audio, Audio, Picture, Sentence): its template shows `{{Sentence}}` on the front when filled,
  turning a word card into a sentence card, so the sentence goes to *Context Sentence* and
  *Sentence* stays empty (matches the user's 5k Yomitan/GSM notes). "Audio" + "Sentence Audio" ⇒
  Audio is word audio; no word-audio field ⇒ the `[sound:]` is appended to Reading. Foreign note
  types get the sentence as plain text; the glossary is wrapped in `div.yomitan-glossary`.
  Inspect a deck read-only with `/anki_sample?model=` and `/anki_templates?model=`, and render a
  card without adding it with `/preview_card?word=&line=`. A mapping picked in Settings → Anki →
  Fields (`DsmPrefs.ankiFieldMap(model)`, JSON per note type: field → `CardFields` name, "" = empty)
  replaces all name matching for that note type, including the Reading word-audio fallback.
  The card picture is scaled to `DsmPrefs.ankiImageMaxHeight` (default 462 px, 0 = original, never
  upscaled; `CardImageSize.fit`) in `CardMiner.buildCard` — stored line screenshots stay 1280 wide.
- **Pitch graph** (`dict/PitchAccent.kt`): port of Yomitan's `createPronunciationGraph` with the
  inline styles Yomitan bakes into Anki fields; unit-tested byte-for-byte against SVGs from the
  user's own cards. Pitch comes from `term_meta` rows with mode `pitch` (any Yomitan pitch dict) —
  Kanjium's `accents.txt` is converted into such rows by `YomitanImporter.importKanjiumAccents`
  (`RecommendedDictionary.Kind.KANJIUM_ACCENTS`). `/lookup?word=` now lists meta rows.
- **Word audio** (`anki/WordAudio.kt`): Yomitan's Japanese chain — jpod101 direct
  (`audiomp3.php`, kana-only words query by kana; reject SHA-256 `ae6398b5…` placeholder) →
  JapanesePod101 `dictionary_post` search (split rows on the `dc-result-row` *class*, not the
  substring, or `dc-result-row__checkbox` breaks parsing) → Jisho `audio_{term}:{reading}` →
  optional custom URL first.
- **Book mode** (`book/`, `ui/screens/BookScreen.kt`): photos come from a camera app via
  `TakePagePhoto` (a `TakePicture` that targets Samsung Camera `com.sec.android.app.camera` when it
  resolves, else any `IMAGE_CAPTURE` app; both are in manifest `<queries>`) into `cache/camera/page.jpg` (FileProvider path `camera`) — no CAMERA permission;
  declaring one would make `TakePicture` require it. Decoded upright (`ImageDecoder` applies EXIF)
  and capped at 3000 px (`BookOcr.loadPhoto`). Always ML Kit `recognizeBlocks`, never meikiocr
  (horizontal-only) and never `OcrPostProcessor.merge` (joins horizontal rows, garbles columns);
  `PageLayout` (unit-tested) does tategaki order, ruby filtering (kana-only, ≤12 chars, <0.6× median
  column width — checked *after* `OcrTextFixes`, since ruby エーダイ comes back as `Hーダイ`) and
  split-sentence joins. NFKC turns …… into dots, so `PageLayout.clean` restores ……. Test page
  source: Black Jack ni Yoroshiku, free reuse, PDFs at densho810.com/free (`dl/001bj.zip`). The
  page lives in `AppContainer.bookPage`, so it survives tab switches.
- **Yomitan structured-content & Jitendex CSS** (`dict/GlossaryHtml.kt`, `dict/GlossaryModels.kt`,
  `dict/DictArchive.kt`): Yomitan's `structured-content` nodes put `data: {"class": "tag", "content":
  "part-of-speech-info"}` into `data-sc-*` HTML attributes (`data-sc-class="tag"`,
  `data-sc-content="part-of-speech-info"`) and style keys in camelCase (`listStyleType` →
  `list-style-type`), which Jitendex's `styles.css` matches on for colored POS/misc/field/dialect
  tags, sense callout boxes (`info-gloss`, `sense-note`, `xref`, `antonym`, `example-sentence` with
  lime-mixed `example-keyword`), and the `forms` variant table (`td[data-sc-class="form-pri"] > span`
  radial-gradient circles with `::before` `△`/`✕`/`古`/`旧`/`▽`/`◇`). `GlossaryHtml.wrapDocument`
  defines Yomitan's CSS variables (`--text-color`, `--fg`, `--background-color`, `--canvas`,
  `--font-size-no-units`) and category colors on `.gloss-tag[data-category]` (`popular`, `frequent`,
  `archaism`, etc. from `tag_bank`); `CardHtml.meaning` embeds `<style>.yomitan-glossary { … }</style>`
  so Anki cards get the same styling. `DictArchive.styles` caches `styles.css` in memory per dict ID
  and `YomitanImporter` stores it on `DictionaryEntity.styles`. Internal query links (`?query=…`) in
  `TAP_SCRIPT` trigger recursive lookup directly.
- **Glossary images** (`dict/GlossaryHtml.renderImage`, `dict/DictMedia.kt`, unit-tested in
  `GlossaryImageTest`): same DOM/data attributes as Yomitan's `createDefinitionImage`
  (`a.gloss-image-link > span.gloss-image-container > sizer/background/overlay/img`) + its CSS
  (`GlossaryHtml.IMAGE_CSS`). A dictionary file's `width`/`height` are Yomitan's *preferred* size
  (its importer stores the file's real size as width/height); we don't read real sizes, so with one or
  no dimension the `<img>` keeps its own aspect ratio (no padding sizer). Collapsed images are a
  `<details>` (tap), not hover. Popup images point at `https://dict-media.invalid/<dictId>/<path>`,
  answered by `DictMedia.intercept` in both WebViews' `shouldInterceptRequest` (cached open `ZipFile`,
  extracted to `cacheDir/dict-images/<id>`, >1600 px rasters → WebP), so building the popup reads no
  zip. Both popup WebViews load the page with base URL `DictMedia.PAGE_BASE_URL` (the same
  `https://dict-media.invalid/` origin): from a `file:///` base the image requests were blocked.
  Never put Yomitan's `max-height: 100vh` back on `.gloss-image-container`: the popup WebView lays
  out before it has a height, `vh` is 0 and `overflow:hidden` hid every image (found with
  DevTools: `adb forward tcp:9222 localabstract:webview_devtools_remote_<pid>`, then
  `Runtime.evaluate` over `websocat` on the `/json` page's `webSocketDebuggerUrl`). Cards: `CardMiner.buildCard` renders inline styles
  (Yomitan's `structured-content-style.json`) with `src="dsm_dict_<hash>.<ext>"` and
  `AnkiCard.glossaryMedia`; bridges store them and swap in the stored name (AnkiDroid's
  `addMediaFromUri` renames files). Real shapes: Pixiv = one 1em `assets/pixiv-logo.png` footer icon; 広辞苑 = unsized photos + 1em monochrome SVG gaiji; 三省堂 = 0.5em accent SVGs + collapsed pictures.
- **Dictionary update checks, drag-and-drop ordering & JMnedict** (`dict/RecommendedDictionaries.kt`,
  `dict/YomitanImporter.kt`, `dict/DictArchive.kt`, `ui/screens/DictionaryScreen.kt`):
  `RecommendedDictionaries.ALL` also includes Supaidex (`id = "supaidex"`, Japanese monolingual,
  37.5 MB, direct from `https://wilsonnet.github.io/supaidex/supaidex-full.zip`, no `indexUrl`).
  The description must stay honest: AI-generated, for learners, pair with Jitendex because it
  can be imprecise. `DictDownloader.checkUpdates`
  reads `index.json` from each installed dictionary's zip (`DictArchive.index`, falling back to
  `RecommendedDictionary.indexUrl` for Jitendex, JMnedict and Pixiv Light), fetches the remote `index.json`,
  and compares `revision` (`isNewerRevision`). Because Jitendex and JMnedict embed the release date
  in `title` (`"Jitendex.org [2026-10-03]"`, `"JMnedict [2026-10-26]"`), `YomitanImporter.findExistingForImport`
  matches by `baseDictionaryTitle` (stripping trailing `[...]`) so updating replaces the old
  dictionary in-place, preserving `priority` and `enabled`, deleting the old zip/image cache, and
  invalidating `DictArchive`. Dictionaries are ordered by priority (`ORDER BY priority ASC, id ASC`,
  lower number = higher priority). The page (`ui/screens/Dictionary*.kt`: `Screen` layout,
  `Page` data, `Headers`, `Rows`, `Order` = drag state, `Actions` = work on `appScope`) lists the
  installed ones, then only the recommended ones still missing; two panes from 840 dp, which is why
  `MainActivity` keeps it out of `ReadableWidth`. Rows hold name, count and switch only: an Update
  button beside them crushed the name to three characters a line at 360 dp. The order is stored via
  `DictionaryDao.updatePriorities`. Name dictionaries (`RecommendedDictionaries.isNameDictionary`,
  e.g. JMnedict) start at the bottom (`maxPriority + 1`), and new vocabulary dictionaries are inserted
  above existing name dictionaries (`determineInitialPriority`), so proper names never shadow vocabulary.
  Checked automatically on Home, Settings, and Dictionaries screens (plus `/dict_updates`, `/order_dicts`).
- **Google Drive import** (`dict/DriveLinks.kt` unit-tested, `DictDownloader.listDriveFolder`/`downloadDrive`,
  `ui/screens/DriveImportSheet.kt`): no Drive API/OAuth (restricted `drive.readonly` scope would need
  Google verification). Own/private files: the system picker (`OpenMultipleDocuments`), where the
  Drive app is a document provider and owns sign-in. Public links: folders list via
  `drive.google.com/embeddedfolderview?id=` (HTML `flip-entry` rows; a private folder answers a
  sign-in page with no `flip-entries` → "not shared publicly"), files download from
  `drive.usercontent.google.com/download?id=&export=download&confirm=t` (`confirm=t` skips the
  virus-scan page for big files; if HTML still comes back its `download-form` is followed once).
  Drive is in manifest `<queries>` so the sheet can tell if the app is installed. Every import
  (files, Drive picks) goes through `AppContainer.dictImports` (`DictImportQueue`): one at a time on
  `appScope` with a partial wake lock, so a batch survives leaving the page/rotation (the screen's
  scope cancelled it before); picks made mid-batch join the queue. Logs under `DSM-Import`.
- **Lookup with many dictionaries** (`dict/TermLookup.kt`, `DictDatabase.findHeadsByForms`/`findBodies`):
  the whole-line scan behind every tap (`wordAt`) reads `TermHead` rows only (columns stored *before*
  `glossaryJson`; touching `sequence`/`termTags` after it makes SQLite read every long glossary's
  overflow pages), `lookup` filters deinflection rules on heads and fetches glossaries by id for the
  matches. 450 forms per query (bound twice; Android < 11 caps SQL arguments at 999). Last 32 line
  scans, enabled-dict list and tag categories are cached and dropped on any write to `dictionaries`
  (every import/delete/toggle/reorder ends with one). Measured with `/lookup_bench` on the Xiaomi
  Pad 7 with 8 dicts (Jitendex, Kanjium, Pixiv, 広辞苑, 三省堂, 実用日本語表現, 新明解, 大辞林;
  ~2.1 M rows), median ms per tap, new line → same line again: 歯がゆく (long line) 297 → 147 and
  309 → 7; 詳しい 234 → 113 and 277 → 10; 猫 97 → 38 and 103 → 16; こう (487 terms, 630 KB HTML)
  468 → 170 and 520 → 120 — the rest of こう is building/rendering that much HTML.
- **Importing big dictionaries** (`YomitanImporter.streamBanks`, `jsonArrayItems`): banks are streamed
  with `Json.decodeToSequence` and inserted 4000 rows at a time; reading a bank into one String
  OOM'd on 広辞苑 (268 MB allocation, 256 MB heap — and an `OutOfMemoryError` killed the process, so
  `DictImportQueue` now catches it per dictionary). `largeHeap` is on. Failed-import cleanup runs in
  `withContext(NonCancellable)`: on cancellation every suspend DAO call threw at once, which left
  JMnedict as a row with 0 terms and its zip deleted. Each batch starts by deleting orphan zips in
  `files/dicts` and stale `drive-`/`recommended-`/`update-*.zip` downloads in the cache.
  6 monolingual zips (540 MB) from Drive: 1.56 M terms in 7 min 45 s; `dict.db` is ~2.5 GB with
  those 8 dicts.
- **Per-headword entries** (`TermLookup.LookupDetails.entries` / `forEntry`, unit-tested): Yomitan's
  "group" mode — terms grouped by (expression, kana-folded reading, deinflection reasons) in first
  appearance order. With >1 entry `CardMiner.buildPopupHtml` renders a header + `.dsm-add` button per
  entry; `ENTRY_SCRIPT` (capture-phase click, so the tap scanner never sees it) calls `dsm.mine(i)`
  and `DefinitionWebView` pushes states back with `dsmSetStates` after `onPageFinished`. Mining
  entry i builds the card from `forEntry(i)` only.
- **Kanji pages & speaker** (`dict/KanjiHtml.kt`, `ui/components/HeadwordParts.kt`,
  `anki/Pronunciation.kt`, `audio/ClipPlayer.kt`): a kanji dictionary is one with `kanjiCount > 0`
  (`isKanjiDictionary`), never a title check. `LookupDetails.kanji` is only the *set* of tappable
  characters (word + headwords); `lookupKanji` reads the entries when a page opens. A page is a
  `LookupEntry` with `kanjiOf` set, so it has no card or AI button. KANJIDIC's `jlpt` is the
  pre-2010 four-level test. Split text by code point (`KanjiHtml.characters`): 𠮟 is a surrogate
  pair. `ClipPlayer` sets `ALLOW_CAPTURE_BY_NONE`, or the pronunciation would be recorded into the
  replay buffer and end up in sentence clips.
- **Card editor & glossary mode** (`CardEditor.kt`, `GlossaryMode` in `Prefs.kt`): ✎ beside every
  *+ Anki* (Compose `MineButton` split button; HTML `.dsm-edit` → `dsm.edit(i)`) opens `CardEditor`;
  its `CardEdits` (sentence, trimmed `AudioSegment` or null) go through the host's `MineCallback` →
  `CardMiner.mineLine(edits=)`. In-app it is a Compose `Dialog`; over other apps
  `ScreenDictionary.openEditor` adds a *focusable* overlay window (IME) — set the ViewTree owners on
  the window's root view (a wrapper FrameLayout), not the inner ComposeView, or it crashes with
  "ViewTreeLifecycleOwner not found"; the popup ignores ACTION_OUTSIDE while it is open.
  `GlossaryMode` (pref `glossary_mode`, default FIRST; legacy `glossary_first_dictionary` read if
  unset) decides `CardMiner.cardTerms`; `buildPopupHtml` marks those dictionaries `data-card="1"`.
  With `cardPicker` (all popups but the old bottom panel) headers are `.dsm-pick` buttons
  (`data-entry`/`data-dict`/`data-default`): `PICK_SCRIPT` → `dsm.pick` → `WordLookupState.cardPicks`
  (pushed back with `dsmSetPicks`), and mining narrows `forEntry(i)` with `withDictionary(pick)`.
  The editor's sentence drops `\n` (over a game, the popup's text is the screen rows joined by
  wraps; the logged line has none) and its chips split on 。！？ only. Its audio handles start on
  `VoiceTrimmer.trim(relativeThreshold = 0.15, maxGapMs = 3000)`: the default 0.05 keeps the game's
  music the microphone also hears (Nightshade: 11 s of BGM after a 4.5 s line), and `maxGapMs` ends
  the voice at the last run chained from the first through ≤3 s pauses (in-line pauses were ≤1.6 s,
  a noise 8.8 s later stretched the range); the editor window draws its own scrim (HyperOS ignores
  `FLAG_DIM_BEHIND` on overlay windows); `AudioPcm.isSilent` (<−40 dBFS)
  turns audio off (unvoiced lines). `TextLog.clip` normalizes *before* trimming — the trimmer's
  absolute floor (180) sat above quiet mic syllables. `CardMiner.mineLine` starts the word-audio
  fetch in parallel with the clip encode (1.6 s for 4.6 s of audio under Nightshade); `WordAudio`
  has an 8 s total budget. Stage timings: `adb logcat -s DSM-Mine`.
  Layout checked on the Pad 7 with `wm size 1080x2340` / `904x2316` / `1856x2160` + `wm density 420`
  (Galaxy phone, Fold cover, Fold inner) — always `wm size reset; wm density reset` after.
- **Lookup ranking & kana metadata** (`dict/TermRanker.kt`, `dict/TermLookup.kt`, `dict/Frequencies.kt`):
  `TermLookup.lookupDirect` queries `term_meta` for both `formConditions.keys` and matched
  `results.map { it.expression }` so kana lookups (とる, じゃきょうと) get kanji-keyed
  frequencies and pitch accents (`Frequencies.parse` compares readings with `kanaKey`). `TermRanker`
  groups by `(expression, kanaKey(reading), deinflectionReasons)` and sorts headwords by
  deinflection depth → primary (highest-priority) frequency dict → Jitendex/JMdict tag tiers
  (`popular`/`frequent`/`archaism`) → secondary frequency dicts → exact form → min dict priority →
  per-dictionary score vector → term count, keeping dictionary priority order inside each group.
  Scores are compared per-dictionary (never raw `max(score)` across dicts: Pixiv Light's scores are
  article counts up to 253k vs Jitendex's −105..200). `TermLookup.scan()` passes empty
  frequencies + `tagCache` so scrolling/scanning does zero extra DB I/O.
- **Kana variants** (`lang/ja/JapaneseKana.kt`, unit-tested): Yomitan's `convertHiraganaToKatakana`
  preprocessor — katakana-for-effect (ハナシ, issue #5) is deinflected in hiragana too (ー → the vowel
  before it, o-row → う, like Yomitan's `getProlongedHiragana`), hiragana adds its katakana spelling
  *undeinflected*: deinflecting that variant as well took a line's scan from 162 to 410 forms
  (wordAt 43 → 89 ms on the Pad 7); now ~324 forms, 76 ms. Whole-line longest match still pairs
  across words exactly as the hiragana spelling would (その+ハ → 広辞苑's そのは).
- **Deinflection vs. rule-less terms** (`InflectionType.termMatches`, unit-tested): a candidate whose
  conditions are only stems (連用形/く/て…) never matches a term without rules (nouns; *every* entry
  of a monolingual dictionary) — `conditionsMatch` treated "no rules" as "anything", so 学校で,
  本当ですか, 象徴ではある were te-forms of the noun. Verb/adjective results still match rule-less
  entries. Check with `/lookup_bench?text=…&index=0` (`word` = what a tap selects).
- **AnkiDroid media names**: `addMediaFromUri` stores `<preferred name>_<random>.<ext from the
  shared file's MIME type>` — pass the name *without* extension; `.m4a` resolves to `audio/mpeg`
  (`.mp3`) unless `DsmFileProvider.getType` answers `audio/mp4`. Once (2026-12-31) a clip came back as
  `….null` (AnkiDroid got no type; the next card was fine): `AnkiDroidBridge.addMedia` asks again.
- **Share sheet**: text → `ProcessTextActivity` (also `PROCESS_TEXT`); images → `SharePhotoActivity`
  (copies to `cache/shared/page`, sets `AppContainer.sharedBookPhoto`, opens `MainActivity`; the
  Book tab reads it). The chooser filters injected taps while any overlay window is up, and
  `am start --grant-read-uri-permission` can't grant MediaStore URIs from the shell
  (`SecurityException` in `DSM-Book`) — test shares by hand. HyperOS routes image shares through
  Gallery's privacy step (`transforToGallery`): from the Gallery app it passes (`returnFromGallery:
  resultCode = 1001`, then our activity starts); for a photo opened via a VIEW intent it cancelled
  itself (`resultCode = 0`) before the target started — not ours to fix.
- **Selection menu on One UI**: apps with `PROCESS_TEXT` show only if listed in the global setting
  `process_text_manager_apps` (edited by Settings' `SecProcessTextManageAppsFragment`, *Manage apps*). A
  missing entry on a Galaxy phone isn't a manifest bug. Chrome ignores the list; AnkiDroid follows it.
- **Lookup popup** (`WordLookupPopup`, `DefinitionComponents.kt`): non-focusable `Popup` placed by
  `AnchoredPopupPosition` from the word's window rect (`getPathForRange` + `positionInWindow`), so
  taps pass through to the text. Book tab pre-creates a WebView after the first frame (Chromium cold
  start is the slow part). Recursive lookup: `TAP_SCRIPT` (JS on, `dsm` JavascriptInterface) sends
  the text from the tapped character (ruby stripped) and its block; `recursiveTap` pushes the first
  scanned word onto the popup's stack. Hold-to-select is a hand-rolled `awaitEachGesture` (tap /
  long-press-drag / scroll by touch slop). On adb, test drags with `input draganddrop`, not
  `input motionevent` (separate injections don't deliver the release).
- **Overlay reader** (`PageReader.kt`): `PageBlock.glyphs` holds one photo box per character of
  `text` — ML Kit symbol boxes (`OcrLine.chars`) when their count matches the cleaned line, else the
  line split evenly (`PageLayout.glyphsOf`); edits keep positions via `PageBlock.withText`. Page →
  screen is fit-center, then zoom/pan in a `graphicsLayer` (origin 0,0); taps are mapped back with
  `toPage`. One `awaitEachGesture` handles tap / hold-drag / pan+pinch.
- **Live text window** (`overlay/LiveTextWindow.kt`, `LiveMode`): compact (one marquee line,
  WRAP_CONTENT height), normal (explicit px size from `liveWindowSizeDp`, corner-grip resize,
  reversed `LazyColumn` of 200 lines that follows the newest only while at the bottom) and
  fullscreen (MATCH_PARENT, opaque; auto OCR pauses because it would OCR this window). Position
  and size are saved per orientation (`liveWindowPosition(landscape)`, decided from screen metrics)
  and reloaded on rotation; mode is global, fullscreen is never restored on reopen. The window
  draws one status-bar height below `params.y` in portrait — offset adb taps accordingly. `ScreenCaptureManager.screenMetrics`
  leaves `density` at 0 — take density from `resources.displayMetrics` (a 0 there made a 0×0
  window). Drive it with `/live?show=1&mode=`.
  A tap on a line maps the finger to a character (`TextLayoutResult` + `positionOnScreen`, `CharTap`)
  and opens the ScreenDictionary popup there (`lookupInLiveLine`); only a long press opens the old
  bottom panel (`showLatestLine`) — tap used to, and it pauses auto OCR, so the screen layer vanished.
  Every hide logs its reason under `DSM-Live` (`hideLiveWindow(reason)`), as do config changes; a
  window detached by the system (not by us) is re-added. Live window vanishing → `adb logcat -s DSM-Live`.
- **Screen dictionary** (`overlay/ScreenDictionary.kt`, `capture/ScreenText.kt`): auto OCR's fast
  read publishes `AutoOcrController.screenText` (lines with per-glyph screen fractions; meikiocr char
  x-intervals mapped back in `MeikiOcr`, ML Kit symbols). The service fits one touchable, transparent
  `TYPE_APPLICATION_OVERLAY` window per line (`ScreenTextLayerView`; per area swallowed taps on game buttons between lines); the popup is
  a separate overlay window placed by `AnchoredPopupPosition` in absolute screen px (a Compose `Popup`
  inside an overlay strip is positioned relative to that strip). While the popup is open the layer is
  frozen and auto OCR pauses (`holdLayer`/`paused`), or it would log the definition text. Media
  pause/play via `AudioManager.dispatchMediaKeyEvent`, only if music was active; resume is delayed
  350 ms so tapping the next word doesn't play/pause-flicker. `/state.screenText` shows the layer
  (with per-line confidence; overlapping duplicate detections keep the surer one).
- **Popup placement** (`ui/components/PopupPlacement.kt`, unit-tested): Popper.js-style — below the
  word if it has ≥260 dp, else flip above, else beside; height = room on that side (capped at 60 %
  only on portrait screens), shifted to stay on screen. Overlay popup windows need an explicit
  width: a `WRAP_CONTENT` window is measured at `config_prefDialogWidth` (320 dp) first and Compose
  never asks for more. The overlay service's Compose `Configuration` can lag rotation, so the overlay
  sizes from `ScreenCaptureManager.screenMetrics`. Width: 420 dp portrait, 600 dp landscape.
  Test the YouTube flow like a user: pause, tap an empty spot to hide the player controls (they
  cover the subtitle and the layer re-reads them), then tap the word.
- **Navigation** (`AppNavigation.kt`): phones = Home · Video · Read · **Snap** · Texts · More
  (five destinations, Material's limit; Read = Books | Manga via `ReadSwitch`, opens the one used
  last; Snap is an always-filled camera pill that launches the camera, not a tab). The tablet rail =
  Snap in the header + Home · Video · Manga · Books · Texts · More (= `MoreTools` rows, then the settings). A photo from Snap goes
  through `AppContainer.sharedBookPhoto` (like a share) and the Book tab opens it as a paper page.
  The floating "Snap a page" FAB was rejected by the user (cluttered) — don't bring FABs back.
  Dictionaries and Anki are Settings sub-pages
  (`MainActivity.SettingsSubPage`, back button/gesture returns to the list). At ≥600 dp width *and*
  ≥540 dp height (`NavLabels.isRail`; tablets) the tabs move to a `NavigationRail` and screens sit
  in a centered column ≤840 dp (`ReadableWidth`); cards are `fillMaxWidth` so they don't shrink to
  their content. A phone held sideways keeps the bottom bar: six rail items cut *Settings* off at
  360 dp height. The bottom bar measures its labels (`NavLabels.mode`, unit-tested): all labels,
  then all without letter spacing, then selected-only (edge labels anchored inwards) — at 320 dp
  or font scale 1.3 "Settings" was clipped. Check with `wm density 540` + `font_scale 1.3`.
- **Tap verify** (`ScreenDictionary.lookupFrom`): the popup opens at once from the layer (up to one
  auto OCR interval old), then 250 ms later `AutoOcrController.readNow()` reads the paused frame;
  if the word under the finger changed (rolling captions) the popup moves to it, if the read sees
  other text but nothing there it closes, an empty read changes nothing.
- **Clip end while paused**: an open line has no `endMs`, so its clip used to run to "now" (30 s
  max) when mined from a lookup popup with the video paused. `TextLog.openLinePausedAtMs` (set when
  auto OCR pauses) ends it there. `SubtitleLineFilter.dropUnsure` drops engine lines <0.5 confidence
  when another is ≥0.8 (a hardsub half-hidden under YouTube captions read as garbage, 0.27 vs 0.97).
- **Netflix**: the video surface is DRM-black, but subtitles are drawn as normal views and OCR fine.
  Audio is silent (per-stream capture policy), so cards get no sentence clip. Not supported.
- **Redmi Pad / HyperOS 1** (adb `5D9XDINN4DPNWGFU`, 2000×1200 landscape, Android 14): *Install via
  USB* needs a Xiaomi account, so `adb install` fails with `INSTALL_FAILED_USER_RESTRICTED`. Push
  the APK to `/sdcard/Download`, find its id with `content query --uri content://media/external/file
  --where "_display_name='x.apk'"` and `am start -a android.intent.action.VIEW -t
  application/vnd.android.package-archive -d content://media/external/file/<id>`; tap *Install* /
  *Update* in the system installer (force-stop `com.google.android.packageinstaller` first, or the
  old *InstallSuccess* task comes back instead). `run-as … sh -c 'cat > f' < /sdcard/…` gets no
  stdin there: pipe it, `cat /sdcard/x | run-as <pkg> sh -c 'cat > files/x'`.
- **Xiaomi Pad 7 / HyperOS 3** (adb `c2bd6564`): the first `adb install` of a package shows a 10 s
  `com.miui.securitycenter` "USB経由でインストール" prompt that defaults to refuse — run the install in
  the background and tap インストール (landscape: 1384,1322); later `install -r` works. `appops set SYSTEM_ALERT_WINDOW allow` is reverted on next launch; the
  user must enable "他のアプリの上に重ねて表示" in Settings once. App-private files only: `/book`
  can't read files adb put in `Android/data` on Android 16 — copy with `run-as` into `files/`.
- **Shared text selections** (`ProcessTextActivity` → `TextLog.lineForSharedText`): a word is
  matched to the newest of the last 300 lines containing it (earlier bare-word shares skipped),
  otherwise logged as a manual line, so Galaxy AI / Circle to Search selections mine with sentence
  + audio. Those engines have no API, so they can't drive auto OCR.
- **Consensus text**: `TextLineTracker` keeps every read of the open line and emits `Settled`
  with the medoid (`TextSimilarity.consensus`) at 3/5/8/13 reads and at line end; ML Kit errs
  differently per read on stylized hardsubs, so this fixes most single-character errors.
- **Samsung freezes cached apps**: with DSM in the background and no foreground service, the
  debug API stops answering. Bring `MainActivity` forward before calling it.
- **Bubble modes** (`BubbleMode`, pref `bubbleMode`, picked under *Bubble tap* in the long-press
  menu): QUICK (default) opens `QuickSelectView` — drag a box, `OverlayService.quickLookup` OCRs it
  and `ScreenDictionary.showQuick` lays the box's lines as a layer and pops up the first scanned
  word. The quick layer (`quickActive`) ignores auto OCR updates, skips the tap re-read and goes
  away 400 ms after the popup closes (so a tap on another boxed word still lands). REGION is the
  old `CaptureOverlayView`. meikiocr reads nothing on a word-sized crop (it scales it up to
  960×544 and the glyphs get huge): `padForOcr` puts it top-left on a ≥960×544 canvas at real size.
- **Screenshots without consent** (`capture/ScreenshotAccessibilityService`, API 30+): an
  accessibility service with only `canTakeScreenshot` (no window content, no events). Android 14+
  makes MediaProjection consent single-session, so `OverlayService.grabStill` takes the
  accessibility screenshot for quick lookups and one-off scans and falls back to the projection
  frame; auto OCR stays on MediaProjection (audio). Not enabled + no projection → the bubble
  opens Accessibility settings (below API 30 it requests projection as before). Enabling it is
  the user's call — don't flip `enabled_accessibility_services` over adb on a personal phone.
  `/state.accessibilityScreenshots` shows whether it is bound.
- **Bubble position is a side, not a pixel**: the saved x (`DsmPrefs.bubblePosition`) is a snapped
  edge, so `OverlayService.fitBubble` reads it as left/right and re-fits it to the current screen on
  add and on every config change. A right-edge x saved in landscape (2148) left the bubble off a
  1080-wide portrait screen — invisible but still "there". Screen size comes from
  `ScreenCaptureManager.screenMetrics`, not `captureManager.screenWidth` (stale while not capturing).
- **Rotation keeps the projection**: `ScreenCaptureManager.onScreenSizeChanged()` resizes the
  virtual display and swaps in a new `ImageReader`, so starting in portrait and switching to a
  landscape game keeps capturing (no re-consent). `start()` re-reads the screen size: rotating while
  not capturing left the stale size, and a landscape game came out as portrait frames (no text read).
- **YouTube test bed**: softsub video `gM7sP8vT40o` + `yt-dlp --write-subs --sub-langs ja` gives
  ground truth; pick the plain "日本語" caption track (not auto-generated/translated) in the
  player settings. `yt-dlp -f bestaudio --download-sections "*0:00-8:00"` gives reference audio
  to cross-correlate `/clip.wav` output against.

- **Typewriter text / zero-allocation static-region skip** (`FrameSignature` in
  `AutoOcrController.kt`, `ScreenCaptureManager.pollRegionCrops`): a frame is OCR'd only if it
  differs from the frame *last OCR'd* (not the previous frame), by mean or by any single cell of a
  96×24 area-averaged grid. Comparing consecutive frames with a mean of a bilinear 48×12 downscale
  froze visual novel lines at the first half-typed read. Under 60–144 Hz compositors (`gamescope`,
  YouTube), `ScreenCaptureManager` throttles `ImageReader` acquisitions to `MIN_ACQUIRE_INTERVAL_MS`
  (100 ms), checks `FrameSignature.of(image, region)` directly on the RGBA `ByteBuffer` (bulk
  `IntBuffer` row reads, zero `Bitmap` allocations when static; 5 % CPU on a static Nightshade line
  vs 26–44 % + 150 MB/s GC churn before), crops only the text band when changed, and converts the
  full-screen screenshot `Bitmap` (`latestScreenshot`) only once per logged line (`Event.Started`).
- **DroidDeck / Nightshade / YouTube navigation**: see `.opencode/skills/dsm-navigation/SKILL.md`
  for exact coordinates on the Xiaomi Pad 7 and Galaxy phone (DroidDeck launch, `Steam 一時停止中`,
  Nightshade Quicksave/Quickload, YouTube PiP avoidance, MediaProjection consent).
- **`SubtitleLineFilter` anchors on the row with the most Japanese**: game buttons inside the text
  area (Nightshade's スキップ/クイックロード) became the anchor and the short, bigger dialogue line
  was dropped as "wrong size". Keep areas on the dialogue box. `JapaneseTextScore` ignores
  punctuation in its ratio, or 「百花……っ」 scored as not-Japanese.
- **DroidDeck (Steam) blocks audio capture**: `targetSdkVersion 28`, no
  `allowAudioPlaybackCapture`, so `AudioRecord` gets zeros (logcat `AudioRecordImpl … [mute]`).
  Upstream: Droid-Deck/DroidDeck#1314 (28 is in their initial commit, likely for exec from app
  data; no commit explains it). `AudioCaptureManager` microphone fallback (opt-in pref
  `audioMicFallback`): mic recorder runs alongside, fills the buffer after
  `SILENT_SWITCH_MS` of exact zeros while `isMusicActive`, device audio takes over on the first
  non-zero chunk. Background mic needs FGS type `microphone`, only granted while DSM may use the
  mic — `startForegroundCompat` tries it and falls back without. `NoiseSuppressor` on the mic
  session (pref, default on), then `MicFxChain` on every mic chunk in `micLoop`: 120 Hz high-pass +
  calibrated speaker-correction EQ (`MicEq`, 19 third-octave peaks fitted by `MicCalibration` from
  pink noise played/recorded; profile per device model, pref `audioMicEqProfile`) → `AudioCompressor`
  (−30 dBFS, 4:1, 5/150 ms; no makeup gain). Measure/tune with `dsm-audio`; every clip goes through `AudioPcm.normalize` (pref, default on) in
  `TextLog.clip`: voiced RMS to −14 dBFS, peaks allowed 6 dB over −1 dBFS and soft-limited
  (tanh) back under it — capping gain at the loudest peak left clips with one shout quiet. DroidDeck pauses the game when it loses focus (consent dialog) — tap 再開.
- **Media keys and games**: a game's audio makes `isMusicActive` true, but media keys go to the
  last media session (a paused YouTube) — the lookup popup's PLAY on close started YouTube in the
  background. `ScreenDictionary.pauseMediaPlayback` re-checks after 500 ms and skips the resume if
  audio is still playing.
- **Mining outlives the popup**: `mineAction` runs on `AppContainer.appScope`; it used the
  popup's composition scope and closing the popup cancelled the card. The popup checks
  `CardMiner.isInAnki` (the bridges' `isDuplicate(word, deck, model)` — first field of the
  configured note type, same rule `addNote` refuses with) and shows ✓ In Anki.
- **In-app updates** (`update/AppUpdater.kt`, `ui/components/AppUpdateCard.kt`, release builds
  only — `AppUpdater.ENABLED = !BuildConfig.DEBUG`): GitHub `releases/latest` → first `.apk` asset,
  compared with `AppVersion` (unit-tested); download to `cache/updates/` (FileProvider path
  `updates`), then `ACTION_VIEW` to the system installer (`REQUEST_INSTALL_PACKAGES`; without the
  per-app "install unknown apps" grant it opens that settings page first). Home checks once per
  process unless pref `app_update_check` is off. So **every pushed `v*` tag is offered to every
  installed app** — never tag test builds.
- **Release builds run R8**: native code that looks up Java classes by name breaks when they are
  renamed/stripped — ONNX Runtime crashed on the first meikiocr run (`ClassNotFoundException:
  ai.onnxruntime.TensorInfo`) until `-keep class ai.onnxruntime.**` in `proguard-rules.pro`. Before a
  release, install the release APK and run meikiocr + a lookup (no debug API in release).
- **MediaProjection only delivers frames when the screen changes.** On a static screen a
  second `/scan` used to fail with "Could not capture the screen"; `ScreenCaptureManager`
  now caches the last frame (`lastFrameBitmap`) as a fallback. Consent dialog (Android 14+):
  *Share one app* → *Next* → pick the app (recommended: the game), or switch the spinner to
  *Share entire screen* → *Share screen*.
- **`adb forward` silently disappears** when another adb binary restarts the server; if
  `curl localhost:9099` is refused, re-run `adb forward tcp:9099 tcp:9099`. Keep the phone awake
  during long runs (`adb shell svc power stayon usb` on a USB-charged phone; the AC-charged tablet
  needs `stayon true`, see above) or Samsung freezes the app.
- **`connectedAndroidTest` uninstalls the app** (wiping dictionaries/settings) when it finishes,
  and `Gradle 8.14` targets *every* connected device — always set `ANDROID_SERIAL`.
- **AnkiDroid API `addNote(modelId, deckId, fields, tags)`** — model first, deck second. Passing them
  the other way produces `No such notetype: '<deckId>'` from the Rust backend.
- **AnkiDroid keeps its collection under scoped storage** (2.24.1:
  `/storage/emulated/0/Android/data/com.ichi2.anki/files/AnkiDroid/collection.anki2`) — it survives
  DSM uninstall, and `adb shell` cannot read it. Verify cards with `/anki_notes` (content provider)
  instead of pulling the SQLite file. For clean API tests, AnkiDroid's own uninstall/reinstall
  clears the collection.
- **Android 14/15 FGS ordering & consent dialogs**: a foreground service may only use the `mediaProjection` type
  *after* consent exists (`android:project_media` app-op). `ProjectionPermissionActivity` must have
  `android:taskAffinity=""` so starting it with `FLAG_ACTIVITY_NEW_TASK` from `OverlayService` does not
  pull `MainActivity` to the foreground (which caused an alt-tab over the user's game). It must NOT be
  `noHistory` or it dies while the system consent UI is up; close with `finishAndRemoveTask()`.
- **Consent over a landscape game, tablet held upright** (`ProjectionPermissionActivity`): the
  translucent consent task let the display rotate to the sensor's portrait, and SystemUI's
  consent dialog closed itself on the rotation within 0.7 s (logcat: SystemUI `onDisplayChange
  fromRotation:1 toRotation:0`, then our `finishActivity`) — auto OCR silently never started.
  `screenOrientation="locked"` keeps the current rotation (`behind` did not: the activity is alone
  in its task), config changes are handled, and a recreated activity doesn't request again.
- **Cleartext HTTP is blocked by default** on targetSdk 28+; `res/xml/network_security_config.xml`
  permits it for AnkiConnect.
- **Never mine test cards into a personal AnkiDroid collection** unless using a dedicated test deck or
  `/preview_card`; Jitendex installs via the app's one-click button or
  `curl localhost:9099/install_dict?id=jitendex` (~40 s, 436,555 terms).
- **Manga `.cbz` reader** (`manga/`, `ocr/ChromeLensOcr.kt`, `ui/screens/Manga*.kt`,
  `ui/components/PanelCropper.kt`): volumes and page OCR live in `manga.db` (separate from
  `dict.db`); archives copy to `files/manga/`. Paired `.mokuro` JSON (`MokuroParser`, by normalized
  stem via `DriveLinks.stem` or embedded in `.cbz`) populates `page_ocr` immediately (`hasMokuro =
  true`); otherwise `MangaOcrEngine` (respecting `Languages.current` and `DsmPrefs.mangaOcrMode`:
  `AUTO` / `LENS` / `MLKIT`) runs Google Lens (`ChromeLensOcr`, `LensProtoWire`, `LensProtoGeometry`
  against `lensfrontend-pa.googleapis.com/v1/crupload`) with offline fallback to upscaled ML Kit
  (`ImagePreprocessor.upscaleForOcr`) or `PaddleOcr`, filtered and clustered via
  `MangaOcrGrouping` (Manatan `merge.rs` noise/page-number/furigana filter + Union-Find column
  merging). `MangaPreOcrQueue` runs 2-concurrent background volume pre-OCR. In `MangaReaderGestures`,
  always call `change.consume()` on pointer-up when handling a text-box tap (consuming only the
  initial `down` leaves UP unconsumed so parent `PagedMangaSlotView`/`VerticalMangaPageItem`
  `detectTapGestures` still fires `onTapEmpty` and flips pages!).
  Full-screen `Dialog`s with `usePlatformDefaultWidth = false` (like `PanelCropperDialog`) on
  targetSdk 35 edge-to-edge / HyperOS must set `window.setLayout(MATCH_PARENT, MATCH_PARENT)`,
  `FLAG_LAYOUT_IN_SCREEN`, and `WindowCompat.setDecorFitsSystemWindows(window, false)` via
  `DialogWindowProvider` plus `.windowInsetsPadding(WindowInsets.safeDrawing)` — otherwise Android
  clamps the Dialog window frame below the status bar (`frame=[0,90][2136,3156]`) while Compose
  still measures full display height (`3201`), clipping bottom buttons off-screen.
  Also remember tablet orientation and stay-awake (`svc power stayon true`, restore after) and test with real `.cbz` + `.mokuro` volumes.
- **Manga OCR engine** (`manga/MangaLocalOcr.kt`, `MangaOcrModels`, `ocr/MangaPaddleOcr.kt`,
  `ocr/BubbleDetector.kt`, `manga/MangaRegionGrouping.kt`; mode `LOCAL`, source `local`): grouping,
  not recognition, was what lost Lens bubbles — ogkalu's bubble detector regions decide the bubble,
  PP-OCRv6_manga reads lines. Download the **FP32** models: the FP16 exports ran fine on the x86
  host but on the Pad 7 the detector map came out as one page-sized blob (1 box) and rec took 3.4 s.
  The detector's `orig_target_sizes` input makes it return page-pixel xyxy boxes (same contract as
  meikiocr's). Vertical crops are rotated 90° CCW for the recognizer (rotated x = original y), so
  CTC timesteps give glyph boxes along the column. Furigana = kana-only line ≤ 0.68× the thickness
  of a kanji line beside it — the 0.8.0 filter (0.78, any kana neighbour) ate real kana columns.
  Measure any change with `tools/manga-eval` (`run_device.py local` + `score.py data/gt.json`):
  84/99 exact on-device; never tune on the GT pages alone without looking at the misses.
- **PDF comics** (`manga/PdfPages.kt`): `CbzArchive.inspect`/`decodePage` sniff `%PDF-` and hand
  the file to `PdfPages`, so the reader, pre-OCR and covers need no PDF branch. Entries are
  synthetic (`pdf-page-0001`); `PdfRenderer` is single-page and not thread-safe, so one document
  stays open behind a lock (`PdfPages.close` before deleting it). Pages render on white (it leaves
  unpainted areas transparent). A scanned 52-page French BD: 0.7–1.0 s per page at 1820×2400 on a
  Redmi Pad (Helio G99). `/manga_volume?import=` / `?id=&page=&out=` drives it over the debug API.
- **Spaced-language comics** (`MangaOcrGrouping.isNoiseOrPageNumber`): the tiny-box noise rule
  dropped every short word (« DE », « ÇA NE ») — for spaced languages a tiny box is noise only with
  < 2 letters. The reader's direction defaults to LTR for spaced languages until the user picks one
  (`MangaDirection.fromId(id, usesSpaces)`).
- **Manga sound effects** (`manga/MangaSoundEffects.kt`, `MangaRegionGrouping.groupDetailed`):
  a block is `sfx` when no bubble-detector region holds its lines (the geometric fallback) and it
  has no ideograph (`LanguageModule.isIdeograph`; generic code may not test `UnicodeScript.HAN`, the
  Konsist test fails). Flag, never drop: the reader hides them (`MangaOverlay.isHiding`, blocks
  swapped for `offPage()` stubs so indices stay), and box editing restores them. mokuro has no SFX
  filter; its detector just rarely proposes stylized text. Score with `SKIP_SFX=1 score.py`; old
  cached pages carry no flag until re-read.
- **Manga re-lettering** (`manga/MangaLettering.kt` pure layout + `ui/screens/MangaLettering*.kt`):
  Paper/Ink draw each block in page coordinates (columns RTL, top-aligned, 1 em per char, `!!`
  pairs in one cell). The block's glyph boxes are replaced by the drawn cells
  (`MangaLettering.relettered`), so hit-tests and highlights follow the letters. Font = Shippori
  Mincho B1 kana-only subset (`res/font/manga_kana_*.ttf`, pyftsubset with `ccmp,vert,vrt2,vkna`
  only; `aalt`/`salt` pull in kanji alternates and triple the size). `！？` are left out: Shippori's
  are slanted, the system Gothic's stand upright. Kanji fall back to the system Gothic at the same
  weight. Paper's patch colour = mean of the brightest ring samples around the text (a 75th
  percentile picked grey); grain on a Paper patch reads as a grey box, so grain goes only on Ink
  patches and in the letters.

- **German** (`lang/de/`): wty's `wty-de-en` lists ~600 k entries, most of them inflected forms
  pointing at their lemma, so `GermanDeinflector` is only a fallback for regular endings; surfaces
  are tried as written, first-letter-lowered, lowered and Capitalized (nouns keep capitals,
  ALL-CAPS game text → *Hund*). `nounArticle` reads wty's `masc`/`fem`/`neut` definition tags —
  never the bare `n` tag, which is the noun POS. Word audio: Commons `De-<word>.ogg` (regions
  ranked by `wiktionaryRegions`: "", at, ch; exact case first), then Lingua Libre `LL-Q188 (deu)`
  incl. files with the article (`linguaLibreArticles`). The German pack reuses the English pack's
  zip (PP-OCRv6 rec reads äöüß, not „).
- **French** (`lang/fr/`): elision is stripped in deinflection (*l'homme* → homme; ' and ’), not in
  scanning — `l'homme` stays one scanned word. wty-fr-en is 80 % `non-lemma` pointers
  (`[["manger", ["imperfect…"]]]`) and numbers every row `sequence 0`: `TermLookup.lookup` follows
  pointers to the lemma's entry (`DictionaryDeinflections`, Yomitan's behavior, all languages) and
  `rankTerms` keeps sequence-0 homographs apart by glossary (spaced languages only). Word audio:
  `WordAudioSource.WIKTIONARY_PAGE` = the file list of the word's `fr.wiktionary.org` page — the
  Commons `Fr-…` regex search returns junk and the Lingua Libre search ranks phrases first. OCR
  pack = the English zip (PP-OCRv6 small reads every French letter, œ, « »). IPA in the popup uses
  `serif`: HyperOS's MiSans lacks ɔ, and a fallback font split ɔ from its combining tilde.
- **Korean** (`lang/ko/`): details in `dsm-language`. `isPackRequired` = ML Kit can't read it: book mode,
  manga *Offline* and quick lookup need the `lang-ko-1` pack. `FREQUENCY_FIRST` ranking needs an installed
  frequency list to order ambiguous forms. Generic code may not test for Hanja or Hangul: ask the module.
- **Webtoon strips** (`manga/PageStrips.kt`): page entries can be `name#strip=top-bottom`; never pass one to
  `ZipFile.getEntry`. Volumes imported before 2026-12-26 keep their whole tall pages. The webtoon reading
  mode is its own pref (`webtoon_reading_mode`), or a user's paged mode would apply to webtoons.
- **Composable lookup** (`lang/kit/`, `lang/LookupFeature`, `dict/LookupSteps`): spaced languages
  are built from shared kit pieces (scanner, suffix-rule tables, POS masks, case forms, OCR text
  helpers, row joiner) — `lang/kit` isn't a 2-letter package, so the architecture test lets every
  language import it. Engine behaviors (form-of following, homograph separation, grammar-noise
  skip, kanji info, German separable verbs/compounds) are `LookupFeature`s each language opts
  into; trade-off ones are `LookupOption`s the user can switch off, shown in Settings only for the
  study language. `TermLookup` never checks `usesSpaces` for lookup behavior; the popup passes its
  sentence (`lookup(word, sentence = …)`) so steps can read context. Language-specific Settings
  wording lives in `ui/screens/LanguageSettings.kt`.
- **OCR pack zips aren't reproducible** (`build_pack.py`): the 0.6.0 hash `eb4db787…` matched a zip
  that was never uploaded (`lang-en-1` 404'd). The module's `sha256` must be the hash of the file
  actually uploaded (`068d48a7…` since 0.7.0, shared by English and German); changing it also means
  replacing the hash in `app/detekt-baseline*.xml` (the `pack` property's findings are keyed on it).
  Test without a release: `run-as cp` into `files/lang/<code>`.
- **Anki per language** (`CardFields.forLanguage`, `CardTemplates`, `DsmPrefs.perLanguage`): deck,
  note type and tags are per study language — Japanese keeps the original pref
  keys, others `<key>_<code>` — so switching language never changes the user's Japanese setup.
  `AnkiCard.fields` (study language's contents minus those a custom field map sends nowhere —
  *Nothing* in *Settings → Anki → Fields* — and the screenshot switch; `CardContents.forMapping`)
  drives our note type creation (fields + templates; a template naming a missing field breaks the
  card) and which canonicals the mapper fills; `buildCard` blanks off contents and `mineLine`
  skips the clip/screenshot/word-audio work for them. Default note types: `DsmPrefs.defaultModel`.
- **What's new** (`update/WhatsNew.kt`, `ui/components/WhatsNewDialog.kt`): `copyChangelog`
  (app/build.gradle.kts) bundles CHANGELOG.md as an asset; pref `whats_new_seen` = `name+code`.
  Fresh install (`firstInstallTime == lastUpdateTime`) records silently; no seen version = only the
  current notes; Markdown link definitions (`[0.6.0]: https://…`) are dropped (they leaked into
  the oldest section). Debug builds are always 0.1.0, so they show the 0.1.0 notes once.
- **Theme sets every Material role** (`ui/theme/Theme.kt`): a role left out falls back to M3's
  baseline purple (tonal buttons, chips, segmented buttons, sheets, cards turned lilac). Keep
  `secondaryContainer` visibly lighter than `surfaceContainerHighest`, or tonal buttons vanish on
  cards. Phone checks: the Pad 7 at S24 size `wm size 1080x2340 && wm density 480` (360 dp), then
  `wm size reset; wm density reset`. Reader settings controls live in `ReaderSettingsControls.kt`.
- **Manga page filter / AI upscaling** (`manga/PagePipeline.kt`, `MangaPageEnhancer`,
  `ocr/PageUpscaler.kt`, `ui/screens/FilteredPageImage.kt`; prefs `manga_page_filter`,
  `manga_ai_upscale`): display-only copies — never feed them to OCR or crops. Anime4K's shaders
  were ported, not retrained: `tools/manga-eval/anime4k_convert.py` parses the GLSL (`mat4` is
  column-major), `anime4k_onnx.py` builds the ONNX; manga-specific SR models (MangaJaNai,
  MangaScale) are NonCommercial, waifu2x/Real-ESRGAN cost 15 s+/page on CPU. ONNX Runtime stays in
  `ocr/` (Konsist `ArchitectureTest`). Cache key = sampled-pixel fingerprint: an identity key missed
  every prefetched page. Run ONNX on the host in tiles — a full page OOM-killed the terminal.
  Benchmark: `/manga_enhance` + `tools/manga-eval/enhance_bench.py`. Always also *look* at a real
  page at phone size: 0.9.0 scored well but drew white halos (fixed in 0.9.1 by clamping Lanczos
  ringing when shrinking and AI pixels brighter than their 2×2 source).
- **AI explanations** (`ai/`, `ui/components/AiAnswerPanel.kt`, `ui/screens/Ai*.kt`; `docs/architecture.md`):
  a provider is an `AiProvider` row, a wire format an `AiProtocol` (OpenAI chat / Anthropic / Gemini).
  OpenCode Go refuses requests without `x-opencode-session` (`MissingSessionID`) and wants a
  client User-Agent; its reasoning models wait ~8 s before the first token, `extraBody`
  `{"thinking":{"type":"disabled"}}` halves that (deepseek-v4.1-flash 8.5 → 4.6 s, glm-5.3 11.9 → 5.5 s).
  Gemini's app prefills shared text (`ACTION_SEND` to `com.google.android.apps.bard`, which opens in
  `googlequicksearchbox`) but never sends it. AnkiDroid's API can't add a field to an existing note
  type, so *own field* fills a *Grammar*/*AI Explanation* field the user adds (or a mapped one) and
  `AI_EXPLANATION` stays out of `CardFields.forLanguage` (our note types/templates unchanged).
  Free keys without a card (2026-11-20): Gemini (`gemini-flash-lite-latest` 0.9 s first text; Flash
  proper 503 "high demand", 3.8-flash silent until timeout; 2.5 models refused to new keys) and
  OpenRouter (`openrouter/free`, `:free` models). Ollama Cloud keys list models but every chat
  answered 402. Gemini's list has TTS/image models that "generateContent": `AiStream.NOT_CHAT` hides them.
  AI is **opt-in** (`AiPrefs`: `ENABLED == true`); Home's `AiHomeCard` is the switch plus the setup
  left. Error copy is `AiFailure` (kinds → title/advice/actions, `AiErrorBlock`); a retired model is
  replaced from the live list (`AiModels`, `AiService.replacementModel`). Any screen opens
  Settings → AI with `openAiSettings(context)` (sets `AppContainer.openSettingsPage`, `MainActivity`
  consumes it). `/ai_ask?heal=1` runs the popup's own path. The `gh auth` token gets a bare `200 OK`
  from GitHub Models (no answer), so there's no GitHub preset.
  Test with `/ai`, `/ai_ask`, `/ai_models`, `/ai_send`; never commit a key (set it over adb only).
- **Video player** (`video/`, `ui/screens/Video*.kt`, `VideoPlayerActivity`; `docs/architecture.md`):
  - **Surface first:** libmpv must have a surface before `loadfile`. A file loaded while
    `vo=gpu` had no surface opened as "no video" (audio only). `MpvPlayer` starts with `vo=null`
    and keeps the load pending until `attachSurface`.
  - **Fonts:** libmpv defaults to `config=no`, which also ignores `~~/fonts.conf`. Without it
    libass rescanned `/system/fonts` on every open (1.1 s). We set `config=yes` with our own
    config dir and a cached `fonts.conf` (0.16 s).
  - **No per-frame UI state:** never put `time-pos` per frame into Compose state (main thread
    28 %). `PlayerState.positionMs` is 4 Hz; `VideoSession.activeCue` emits on line changes.
  - **Whole-file decode = headless mpv:** the Pad 7's MediaCodec AAC decoder is a software Codec2
    component (one binder trip per frame) that ran ~5× real time, 2+ min an episode, even with the
    pipelined loop in `AudioDecoder.pump`. Sync decodes with a second libmpv (`MpvAudioDecoder`:
    `ao=pcm` into a FIFO, `untimed`, 16 kHz mono) in 2.3 s. mpv keeps the FIFO open after the
    file ends, so read it non-blocking and stop on `END_FILE`. A blocking open of the write end
    from the event thread hung `destroy()`.
  - **Regex braces:** Android's ICU regex rejects an unescaped `}` that the host JVM accepts
    (`\{[^}]*}` crashed `SrtParser`'s static init on the device while unit tests passed). Write
    `\}`.
  - **Subtitles are ours:** the study subtitle is drawn by Compose (`VideoSubtitleOverlay`) so it
    can be tapped. mpv renders only embedded tracks when there is no external file.
  - **One stage slot:** `VideoStage` must stay at one place in the composition. In a `when`
    branch per layout, opening a panel rebuilt the `SurfaceView` and mpv stopped/restarted
    MediaCodec (logcat `MediaCodec … stop` per toggle; a visible hitch). The panel slides over it
    and mpv shifts the picture with `video-margin-ratio-right` (redraws while paused too). A
    *resize* while paused (rotation) is not redrawn with zero-copy `hwdec`, so
    `MpvPlayer.resizeSurface` re-seeks to the current position.
  - **Frames:** card frames come from `PixelCopy` on the `SurfaceView` (works with zero-copy
    `hwdec`; mpv screenshots would not).
  - **Drive:** goes through the Drive app in the system picker (the user's choice, no OAuth).
    Cloud URIs are copied, device URIs linked (`VideoImportQueue`). In the picker, the Drive
    *search* answered "can't load"; browse folders instead.
- **Remote control** (`remote/`, `ui/screens/Remote*.kt`; `docs/architecture.md`): asbplayer is the
  WebSocket *client*, the app the server (port 8766, `/ws/<token>`). The browser runs the old extension
  version until it restarts even when a newer one is on disk: 1.24 has no `get-playback-state`, so
  `AsbRemoteState.isFollowable` guards it (a stale clock once kept highlighting lines of the previous video).
  Play/pause and hiding subtitles go through `shortcut` (`togglePlay`, `toggleSubtitles`; our branch and PR #1672).
  They only toggle, so `setPaused` reads the real state first. Two browsers can be connected: the newest wins and
  `rpc.discover` is asked again (asking once left the buttons of the previous browser).
  Position −1 = unknown: never seek back to it (it sent Netflix to 0:00). Recording needs one click on
  asbplayer's toolbar icon per tab; without audio the first try adds no card, because Anki would refuse
  the retry as a duplicate. Checked on real Netflix in Thorium (2026-12-31): the browser records its audio and
  picture (no DRM block), 7 s from *+ Anki* to the card; the raw audio is quiet (mean -37 dB:
  `AsbClipAudio` normalizes it) and the picture is the visible tab, so player controls on screen end up in it. Two cards in a row came
  without a picture once, cause unknown: not a hidden Hyprland workspace nor PC load (28 captures, all fine).
  `/remote_capture?line=<index>` records without adding a card. The fork is `~/www/asbplayer`, branch `dsm-remote`. The tablet's DHCP address changed once
  (.180 → .239) and asbplayer silently stopped connecting: compare its URL with the connect screen first.
  Phone first: the current line is on top so the popup opens under it, the controls at the bottom for
  the thumb; `TappableLine`, `SubtitleLineRow` and `PlayerControls.kt` are shared with the video player, so
  check both after a change. Test without a browser:
  `node tools/remote-eval/fake-asbplayer.mjs ws://<ip>:8766/ws/<token> 60`.
- **Videos on the computer** (`remote/player/`, `ui/screens/Computer*.kt`, `web-player/`; `docs/architecture.md`): the app
  serves the page (port 8767) and owns the subtitles, the page owns playback. After changing `web-player/src`, run `pnpm build`
  there and commit `assets/player/index.html`. Traps: plain http is no secure context (no directory handles, so a folder can't be
  reopened by itself); Chromium's own `audioTracks` flag freezes playback on a switch, hence mediabunny + MSE; mediabunny says `ja`, not
  `jpn`; a subtitle POST can overtake the socket's "video opened" (`PlayerSubtitles.receive` shelves it). Test without touching a
  mouse: Chromium with `--remote-debugging-port`, `DOM.setFileInputFiles` on `#files` (or `#folder` with a folder's path).
- **Word frequency** (`dict/Frequencies.kt`, unit-tested; `anki/CardValues.kt`, `anki/EntryHead.kt`):
  port of Yomitan's `_getFrequencyInfo` (number / string / `{value, displayValue}`, optionally under
  `{reading, frequency}` — such a row counts only for that reading), `{frequencies}`
  (`<ul style="text-align: left;"><li>Dict: display</li>…`, one `li` per row) and
  `{frequency-harmonic-rank}` (each non-occurrence-based dictionary's first value, a display
  value's leading number first; 9999999 = none). Meta rows come back in dictionary priority order
  (`TermLookup.lookupTermMeta`). `CardFields.FREQUENCY`/`FREQ_SORT` are `EXTRAS` like the AI field:
  never in our note types, filled only by name/mapping (Lapis: Frequency, FreqSort; its glossary
  field is MainDefinition). Both bridges build field values with `CardValues.forCard`, which also
  applies the *Settings → Anki → Frequency* placement (`FrequencyPlacement`, prefs
  `anki_frequency_field`/`anki_frequency_before`). *On cards* (`FrequencyCardDictionaries`, pref
  `anki_card_frequency_dicts` = base titles, absent = all; `Frequencies.forCard`) filters only the
  card — the popup shows every list. A frequency dictionary = its first `term_meta` row has mode
  `freq` (`MetaDao.frequencyDictionaryIds`). Recommended JPDBv2㋕/Jiten/BCCWJ use exact
  `installedTitle`s: `matches` falls back to `contains`, and "Jiten" is the start of "Jitendex";
  JMdict/KANJIDIC install as "JMdict [date]"/"KANJIDIC [date]", so they need one too
  (`RecommendedMatchTest` pins every real title).
  Lapis.apkg imports via AnkiDroid's *Import* menu only (a `file://` VIEW intent says "not an apkg").
- **Local audio** (`localaudio/`, *Settings → Advanced*; `docs/architecture.md`): the user's
  local-audio-yomichan `user_files` folder is read through a SAF tree grant, only `entries.db`
  copied (SQLite needs a file). On the Pad 7 the collection lives in `/sdcard/local-audio` (with
  `.nomedia`). Copying it there: never pipe `tar` through `adb shell` stdin (~110 KB/s); `adb push`
  per-source tars to `/data/local/tmp` (37 MB/s) and extract on the device in parallel — FUSE file
  creation (~65 files/s per stream) is then the limit, ~1 h for 380 k files. Measured: lookup +
  read 59–71 ms, server answer 22 ms. AnkiDroid stores the Opus clips as `.oga`.
- **Ebook reader** (`ebook/`, `assets/ebook/`, `ui/screens/Ebook*.kt`; `docs/architecture.md`): one
  WebView per book on `https://ebook.invalid/` (intercepted). Two layout traps found on the Pad 7:
  in this WebView `100vh` is 0 (and the layout viewport has 0 height, so `html, body {height:100%;
  overflow:hidden}` clipped everything to nothing) — `reader.js` measures `innerWidth/innerHeight`
  into `--vw/--vh` and `#book` is `position: fixed`. And `caretRangeFromPoint` returns the section
  element inside vertical multicol, so taps and "first visible character" use range client rects
  (binary search over text nodes) instead. The saved position is an anchor: open, relayout and
  settings changes report it unchanged (`announce`), only page turns and user scrolls re-read the
  first visible character (`reportPosition`) — re-reading on every open moved it back to its page
  start each time (2499 → 1836 over five sizes). Seeks call `ReadingSession.jumped`, so jumps
  don't count as characters read. In zsh, `for c in "a b"; do cmd $c` doesn't split — use `${=c}`.
  Inspect the page with `scratchpad`-style CDP: forward
  `localabstract:webview_devtools_remote_<pid>` and pick the attached page with the largest height.
  `/ebook?import=<app-private path>` imports, `?delete=<id>` removes, no args lists books and
  settings, `?pinch=<scale>&hold=&span=` runs a two-finger pinch (adb has no multitouch,
  `sendevent` is SELinux-denied, `Instrumentation` needs INJECT_EVENTS: it dispatches into the
  root view). Page drag traps (`reader.js`): a `transform` on `#book` (the whole book is one
  layer) froze the WebView's frames for ~18 s — move it with `scrollLeft` (tiled, 120 Hz); re-read
  `scrollLeft` before trusting `R.x`, a relayout clamps it. A WebView at `alpha 0` gets no frames
  (Android skips drawing it), so anything waiting on rAF stalls — `PinchSize` covers it at 0.02
  and `dsmApply` lays out synchronously. Touches reach a scaled view in its own (scaled)
  coordinates — `EbookPinch` multiplies spans by `scaleX`, and doesn't use `ScaleGestureDetector`
  (ignores spans < 27 mm). Appending chapters between `await fetch`es re-laid the growing book
  every frame (5.8 s → 115 ms with `Promise.all` + one fragment; `R.timings` has the steps).
  Tap lookup cost is the dictionary scan, per character of the text it gets: the 242-character
  paragraph `dsm.tap` sends took 709 ms in `wordAt` (manga bubbles are short, hence "slower than
  manga"). `EbookTapWords` scans a `TapWindow` with `TermLookup.wordAtTap` (stops at the tap) from
  finger-down: 10–30 ms left after finger-up. Measure stages with `/lookup_bench?text=&index=`.
- **Public library** (`library/`, `LanguageModule.library`, `tools/library/README.md`): catalogs are
  generated from `tools/library/seed/<lang>.json` by `build_catalog.py` — never edit
  `assets/library/*.json` by hand; the site serves them (`site` `library` script copies them).
  Wikisource's ws-export answered 503 or timed out at 3 min: both app and builder use the parse
  API (<1 s a page) and follow subpages in link order; a short subpage with deeper links is a
  contents page. Aozora XHTML is cp932 (`windows-31j`), gaiji `1-84-77` map through
  `jisx0213.tsv`, and Aozora's 著作権なし follows Japan (life + 50 for deaths ≤ 1967:
  `homeLastDeathYear`), so `LibraryCatalogTest` checks that, not life + 70. Gutenberg ids
  without an EPUB 404 (20050, 20972): pick another edition. Search hides curated keys and
  same-title repeats. Jacket type is sized in dp (font scale 1.3 broke words mid-word) and shrinks
  to fit the longest word. Adding the library to a language: `dsm-language` skill. Drive it with
  `/library` (`dsm-debug-api`).
- **New debug endpoints go in `debug/DebugExtras.kt`** (routed by one `if` before `DebugApi`'s
  `when`): adding a `when` branch, or editing any branch, resurfaces ~90 baselined findings.

## Local test servers (used during development)

- Mock AnkiConnect: a tiny Python HTTP server handling `version/deckNames/modelNames/createDeck/createModel/findNotes/storeMediaFile/addNote`
  is enough to validate mining; point the app at `http://10.0.2.2:<port>`.
- A static `python3 -m http.server` can serve a Japanese text/audio page for OCR/audio tests.

## Project layout

```
app/src/main/java/io/github/wilsonnet/droidsentenceminer/
├── lang/      LanguageModule interface, Languages registry, LanguagePacks (downloadable data), LookupFeature
│   ├── kit/   shared lookup toolkit (SpacedScanner, SuffixRules, PosMask, CaseForms, LatinText, RowJoiner)
│   ├── ja/    Japanese module, JapaneseDeinflector, JapaneseTextScore
│   ├── en/    English module (word/phrase scan, suffix deinflector)
│   ├── de/    German module (GermanScanner, GermanDeinflector fallback rules, noun articles)
│   ├── ko/    Korean module (HangulJamo, KoreanRules/Particles deinflection, KoreanPronunciation respelling)
│   └── fr/    French module (FrenchScanner, FrenchDeinflector: elision + fallback rules, FrenchForms: pronominal/caps accents, un/une)
├── dict/      Yomitan import, Room storage, lookup, glossary rendering, IPA
├── ocr/       meikiocr + PaddleOCR (ONNX) + ML Kit + Google Lens protobuf engines, preprocessing, post-processing
├── capture/   MediaProjection capture, auto OCR loop, text areas
├── textlog/   Text log DB, line tracker/consensus, clip windows
├── audio/     AudioPlaybackCapture, VAD, WAV/AAC encoders, PCM utils
├── overlay/   Foreground service, bubble, region selector, Compose panel
├── anki/      AnkiDroid + AnkiConnect bridges, card builder/miner
├── book/      Book mode: page photo loading, ML Kit page OCR, tategaki layout
├── ebook/     Ebook reader: EPUB/HTMLZ import (EpubPackage, EpubToc), ebooks.db, reader settings, WebView bridge (EbookWeb)
├── library/   Public library: catalogs (bundled + site refresh), LibrarySource (Gutenberg, Wikisource; Aozora in lang/ja), EpubWriter, downloads
├── manga/     Manga .cbz/.pdf reader: CBZ archive, PdfPages (PdfRenderer), .mokuro parser, on-device manga OCR (models, region grouping), Lens/ML Kit + Manatan grouping, batch pre-OCR, Room DB (manga.db), Drive/local import queue
├── ui/        Compose screens, theme, lookup dialogs, audio editor, panel cropper, What's new dialog
├── video/     Video player: player/ (libmpv MpvPlayer, VideoSession, activity), subs/ (SRT/ASS/VTT), sync/ (VAD + FFT + split DP), media/ (headless-mpv and MediaCodec decode), library/ (video.db, import, EpisodeName), jimaku/
├── remote/    Remote control: WebSocket server, asbplayer/ (JSON-RPC link, playback following, card capture), player/ (videos on the computer: page server, messages, subtitles)
├── localaudio/ Local audio: local-audio-yomichan folder (SAF), entries.db index copy, Yomitan-compatible server on 127.0.0.1:5050
├── ai/        AI explanations: provider presets, OpenAI/Anthropic/Gemini wire + SSE parsing, prompts, encrypted keys, app hand-off, answers for cards
├── update/    In-app updater (GitHub releases), What's new (bundled CHANGELOG.md)
└── core/      Settings (DataStore)

tools/detekt.sh   detekt CLI (+ ktlint wrapper, Compose rules) on chosen/changed files: --fix auto-corrects, ~10 s
tools/lang-packs/ builds per-language data zips (OCR models) for GitHub Releases `lang-<code>-<n>`
tools/ocr-eval/   OCR benchmark scripts (desktop meikiocr, on-device runner/A-B timing, scorer, subtitle burner, hand GT)
tools/library/    Public Library catalog builder (seeds → assets/library/<lang>.json), gaiji table
tools/manga-eval/ manga OCR benchmark: hand-checked bubble GT (data/gt.json), scorer, PP-OCRv6_manga/bubble-detector/manga-ocr host runners, Manatan merge port, region-grouping prototype, device runner
tools/remote-eval/ fake asbplayer client to test Remote control without a browser
tools/mic-eval/   microphone fallback scoring (LTAS/PESQ/STOI vs clean speech) + Python port of the EQ fit
tools/sub-sync-eval/ subtitle sync benchmark vs alass/ffsubsync (ground truth, synthetic cases, scorer)
tools/meiki-variants/  builds the meikiocr model cuts in app/src/main/assets/meiki (make_assets.py)
web-player/       the page served to the computer (TypeScript, mediabunny; builds into assets/player/index.html)
site/             Astro/Starlight marketing site + docs (Node 24, pnpm 12)
docs/             contributor docs (features, usage, architecture, building, validation, roadmap) + README media
CHANGELOG.md      user-visible changes per release (Unreleased on top)
.opencode/skills/ dsm-lint, dsm-debug-api, dsm-language, dsm-navigation, dsm-nightshade, dsm-audio, dsm-ocr-eval, dsm-docs, wisdom-increaser, dsm-promo-media, dsm-release (symlinked as .claude/skills and .agents/skills)
```
