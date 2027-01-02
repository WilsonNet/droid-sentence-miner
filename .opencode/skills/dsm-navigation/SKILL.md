---
name: dsm-navigation
description: Navigate DroidDeck, MediaProjection consent dialogs, YouTube, and Droid Sentence Miner UI on the Xiaomi Pad 7 tablet and Galaxy phone over adb without trial-and-error screenshot loops. Use whenever launching games in DroidDeck, accepting screen-capture consent, or navigating DSM screens (Nightshade gameplay itself — dsm-nightshade).
metadata:
  audience: developers
  project: droid-sentence-miner
---

# Navigating DroidDeck, Nightshade, and Droid Sentence Miner over adb

Use the Debug API (`dsm-debug-api`) first whenever an endpoint exists. When you need to drive
DroidDeck, Nightshade, or Android system dialogs over `adb`, use the exact flows and coordinates
below instead of guessing from screenshots.

All landscape coordinates below are for the **Xiaomi Pad 7** (`c2bd6564`, `3200 × 2136` landscape,
`2136 × 3200` portrait, 440 dpi, HyperOS 3). Always pass `WaitMsBeforeAsync: 10000` on `adb`
commands that sleep or capture full-resolution screenshots.

> **Never launch an Android emulator** — it kills the host machine. If the physical tablet is locked
> (`mInputRestricted=true` in `dumpsys window policy` or black `screencap`), wake it with
> `$ADB shell input keyevent 224` and notify the user via `notify-send -u critical "Droid Sentence Miner" "Please unlock the tablet..."`.

## 1. Keep DSM alive in the background

HyperOS and Samsung One UI freeze cached app processes within seconds when no foreground service is
running, which causes `curl localhost:9099/...` to time out:

```bash
ADB="$HOME/Android/Sdk/platform-tools/adb -s c2bd6564"
$ADB forward tcp:9099 tcp:9099
$ADB shell am start -n io.github.wilsonnet.droidsentenceminer.debug/io.github.wilsonnet.droidsentenceminer.MainActivity
sleep 1
curl -s http://localhost:9099/startoverlay
```

Once `overlayService: true` in `/state`, DSM runs as a foreground service and answers API calls
while DroidDeck is in the foreground.

## 2. DroidDeck (`com.droiddeck.launcher`)

### Launching Nightshade from the launcher

```bash
$ADB shell monkey -p com.droiddeck.launcher -c android.intent.category.LAUNCHER 1
```

Check which activity is focused:

```bash
$ADB shell "dumpsys window | grep -E 'mCurrentFocus|mFocusedApp'"
```

- If `mCurrentFocus` is already `com.droiddeck.launcher/.SessionActivity`, the game container is
  running — skip straight to unpausing (`再開`).
- If `mCurrentFocus` is `com.droiddeck.launcher/.MainActivity`:
  - Left sidebar tabs:
    - **Steam** tab: `[74,117][181,183]` → `input tap 127 150`
    - **ゲーム** (Games) tab: `[78,293][176,359]` → `input tap 127 320`
  - Inside **ゲーム** (Nightshade selected):
    - **▶ 起動** (Launch) button: `[378,672][621,804]` → `input tap 500 738`
    - Wait ~4–5 s for `mCurrentFocus` to switch to `com.droiddeck.launcher/.SessionActivity`, and
      ~10 s total for the Nightshade title screen.

### Unpausing (`Steam 一時停止中` overlay)

Whenever DroidDeck loses focus (MediaProjection consent dialog, switching to `MainActivity`, etc.),
it pauses the container (`Nightshade.exe` shows state `t` in `top`) and displays `Steam 一時停止中`
with a blue **再開** button below center:

- **再開** (Resume) button: **`input tap 1600 1265`**
  - Do **not** tap screen center `(1600, 1068)` — that hits the `Steam 一時停止中` text label above
    the button.
- Verify the game is actually running:
  ```bash
  $ADB shell "top -b -n 1 | grep Nightshade.exe"
  ```
  State `S` or `R` (~70–85 % CPU) means running; state `t` means still paused.

## 3. Nightshade (`百花百狼`)

Playing the game itself (title/load menus, advancing lines, quicksave/quickload, Steam menu, quit,
DSM auto OCR + mic fallback on it): see the `dsm-nightshade` skill.

## 4. MediaProjection Consent Flow (`3200 × 2136` landscape)

1. Put the target app (e.g. DroidDeck) in the foreground **first** so it appears as the first
   thumbnail in the system picker's recent-tasks row.
2. Trigger Auto OCR (or `/request_projection`):
   ```bash
   curl -s "http://localhost:9099/autoocr?on=1"
   sleep 2
   ```
3. **Step 1 dialog** (`com.android.systemui:id/screen_share_permission_dialog`):
   - Defaults to `1 個のアプリを共有` (Single app). (Mode spinner is at `(1750, 950)` if you ever need
     `画面全体を共有`.)
   - Tap **次へ** (`android:id/button1`, `[1616,1396][2043,1534]`): **`input tap 1830 1465`**
4. **Step 2 app picker** (`共有するアプリを選択`):
   - Tap the **first recent-task thumbnail** in the top row
     (`com.android.systemui:id/media_projection_recent_tasks_recycler`, `[830,442][1630,1086]`):
     **`input tap 1230 764`**
   - Do **not** blindly tap the lower icon grid (`android:id/chooser_row`): its app order changes
     between runs.
5. Tap **再開** in DroidDeck (`input tap 1600 1265`) and verify `/state` has `captureReady: true`
   and `autoOcr.running: true`. (Once `captureReady: true`, toggling `/autoocr?on=0` → `/autoocr?on=1`
   starts `OverlayService.startAutoOcr` in place without bringing `MainActivity` to the front.)

## 5. YouTube App (`com.google.android.youtube`, `3200 × 2136` landscape)

- **Avoid Picture-in-Picture covering MediaProjection consent**: on YouTube Pro / Premium, backgrounding
  an actively playing video puts YouTube into PiP (`mWindowingMode=pinned`, `Rect(1143, 659 - 3145, 1785)`),
  which floats *above* `MediaProjectionPermissionActivity` and intercepts taps AND removes YouTube from
  the recent-tasks row. Always **pause first** (`$ADB shell input keyevent 127`) before calling
  `/autoocr?on=1` or `/request_projection`.
- **Enter fullscreen**: in the tablet two-column layout (player at `[0, 88][2240, 1348]`), tap the
  bottom-right fullscreen icon at **`(2165, 1265)`**.
- **Hide player overlay controls**: tap **`(1600, 500)`** (controls stay visible when paused until
  dismissed).
- **Play / Pause**: `input keyevent 126` (`KEYCODE_MEDIA_PLAY`) / `input keyevent 127` (`KEYCODE_MEDIA_PAUSE`).
- **Deterministic rewind (`-10 s` per tap after the first)**:
  ```bash
  # Rewind 30 seconds (4 rapid taps on the left half of the fullscreen player):
  $ADB shell "input tap 600 1000; sleep 0.08; input tap 600 1000; sleep 0.08; input tap 600 1000; sleep 0.08; input tap 600 1000"
  ```
- **Fullscreen hardsub region** (`MH6JpXmv4zI`): `l=0.06, t=0.68, r=0.94, b=0.92` (`2816 × 513`).

- **English test video**: TED `arj7oStGLkU` (manual English captions, CC button already on):
  `am start -a android.intent.action.VIEW -d "https://www.youtube.com/watch?v=arj7oStGLkU\&t=60" -p com.google.android.youtube`.
  Fullscreen captions sit at y ≈ 0.70–0.88; area `l=0.03 t=0.70 r=0.97 b=0.93` (a taller area
  picks up the slide behind the speaker). Bring YouTube back after `/startoverlay` with
  `monkey -p com.google.android.youtube -c android.intent.category.LAUNCHER 1` (keeps the video
  and fullscreen; a new VIEW intent reloads it).
- **French test video**: TEDx `Cpa1i82J23s` (manual French, Arabic and Spanish captions; the CC
  button picks **Arabic** first). In the two-column layout: gear `(2169, 160)` → 字幕 `(1830, 600)` →
  フランス語 `(1319, 1519)`, then fullscreen `(2165, 1265)`. Same caption area as the English TED.
  Tapping a caption word while paused first shows YouTube's controls, which move the captions up
  — tap an empty spot `(1600, 700)`, wait for the layer to re-read, then tap the word.
- **Korean test video**: Sebasi talk `myQeHo6IRv8` (manual Korean, English and Japanese captions). Portrait:
  tap the player → gear `(2065,160)` → 字幕 `(1751,602)` → 韓国語 `(747,2322)`; captions sit in the area
  `l=0.04 t=0.265 r=0.96 b=0.385`. Portrait capture consent: 次へ `(1297,1997)` → the YouTube thumbnail
  `(565,1100)`. Reference downloads need no login:
  `yt-dlp --extractor-args "youtube:player_client=web_embedded" …`.
- **Manhwa test**: Naver Webtoon in Chrome (`m.comic.naver.com/webtoon/weekday`) has free episodes; cut-toons
  page sideways (`input swipe 1800 1800 400 1800 200`). Screenshots are for private tests only: never
  commit or publish them.
- **Force landscape while testing**: `settings put system accelerometer_rotation 0; settings put
  system user_rotation 1`; restore with `accelerometer_rotation 1; user_rotation 0`. HyperOS may
  reset it when an app's own orientation request wins — re-check `wm`/screenshots.
- **After `adb install -r` the app isn't running**: `/startoverlay` etc. get an empty reply;
  `am start -n …/.MainActivity` first.

## 6. Droid Sentence Miner App UI

- **First-run language screen** (`LanguageSetupScreen`, portrait 2136×3200): Japanese row
  (1068, 676), English row (1068, 914), *Continue* (1068, 1174). Reshow with `/language?setup=1`.
- **Settings → Language** is the first card of Settings (rail `More` at (110, 1880) portrait; *Remote control* sits above it).

- **Navigation** (`AppNavigation.kt`):
  - Width `< 600 dp` or height `< 540 dp` (phones either way up, or tablet in `wm size 1080x2340`):
    bottom bar `Home` · `Video` · `Read` · `Snap` · `Texts` · `More`. `Read` opens Books or
    Manga (the last used), switched by the `Books | Manga` segmented row at the top. `Snap` opens
    the camera (content-desc `Snap a page to read` when labels are hidden). Below ~360 dp (or with a
    large font) only the selected tab has a label, so tap by `content-desc`, not by text.
  - Otherwise (tablet portrait/landscape): left `NavigationRail` with `Snap` in its header, then
    `Home` · `Video` · `Manga` · `Books` · `Texts` · `More`; content sits in a centered
    `≤ 840 dp` column. Tap items by text with a `uiautomator dump` (positions moved with the header).
  - Ebook reader: tap the page centre (or `dsm.blank()` over CDP) to show the bars; content-descs
    `Back to your books`, `Contents and bookmark`, `Bookmark this page`, `Reader settings`.
- **Video player controls** (tablet landscape 3200×2136, controls shown — tap the picture first,
  they hide after 3.5 s while playing): top bar `Subtitle lines` (2859, 77), dock above the seek
  bar `Replay line` (1386, 1883), `Previous line` (1529, 1883), `Next line` (1672, 1883),
  `Hide subtitles`/`Show subtitles` (1815, 1883); play/pause at the centre. With the side panel
  open the top bar and dock shift left by 380 dp. On a phone the dock (with play/pause inside)
  sits right under the top bar. `KEYCODE_V` toggles subtitles, `KEYCODE_SPACE` play/pause.
- **Settings sub-pages**: `Dictionaries` and `Anki` open inside `Settings` (`SettingsSubPage`) and
  are remembered when switching tabs; send `input keyevent BACK` to return to the *More* list. *asbplayer* and *Videos on your computer* hide the rail/bar like a reader.
- **Dictionaries page (Xiaomi Pad 7 portrait, 2136×3200)**: from the rail, `Settings` (110, 1914) →
  `Dictionaries` row (548, 338). *From files* (715, 595), *Google Drive* (1637, 595). In the Drive
  sheet: *Browse my Drive* (506, 2221) opens the system picker (Drive is the "ドライブ" icon in the
  top row); the link field is at (1000, 2870) — `input text "<link>"` then `keyevent 66` opens it.
  After a folder opens the sheet expands: row checkboxes at x ≈ 1827, *Install N* button at the
  bottom (≈ 1066, 3037). Dictionary-row trash icons are at x ≈ 2004 (find the row by uiautomator).
- **Other screen shapes on the Pad 7** (no emulator): `wm size 1080x2340` (Galaxy phone),
  `904x2316` (Fold cover), `1856x2160` (Fold inner, near-square), each with `wm density 420`;
  the running app relayouts in ~3 s. Find buttons with uiautomator (`content-desc="Edit card before
  adding"` is the popup's ✎) instead of fixed coordinates, and **always** `wm size reset; wm density
  reset` afterwards. Overlay popups are not in the uiautomator dump right after opening — use the
  screenshot. One BACK too many with only an overlay popup open exits `MainActivity` (the popup is
  not focusable).
- **Lookup popup from the Texts tab (Pad 7 portrait)**: `curl "localhost:9099/add_line?text=<urlencoded>"`
  puts a line at the top; tap the line once to expand it, then tap the word (same point). The
  popup's WebView spans y ≈ 1120–2115 — swipe *inside* that band (`input swipe 1068 2000 1068 1300
  600`) to scroll it; a swipe below it scrolls the Texts list instead. The first tap after
  `am start` is often dropped (rail tab stays put): wait ~2.5 s and tap again, or re-check with
  uiautomator before the next step. Inspect the popup DOM with DevTools over adb (recipe in AGENTS.md
  → *Glossary images*).

## 7. Google Drive through the system picker (video / manga import)

- DSM's *Add videos* (Video tab) or the manga import opens the DocumentsUI picker. Open its root
  menu (top-left `ルートを表示する`, ~121,178 in portrait), then `ドライブ`, then `マイドライブ`.
- The picker's Drive **search** answers `現在、コンテンツを読み込むことができません`. Browse folders
  instead. The user's test episodes are in `マイドライブ › ajatt › videos › timeranger` (Mirai
  Sentai Timeranger 20–51 `.mkv` + `.srt`).
- Multi-select: long-press the first file (`input swipe x y x y 900`), tap the others, then tap
  `選択` (top-right). The picker lists names as `text=` nodes, so tap by text with a uiautomator
  dump.
- To find where a file lives: the Drive app → search → ⋮ on the file → `ファイルの場所を表示`.
  Tap the breadcrumb `•••` for the full path.

