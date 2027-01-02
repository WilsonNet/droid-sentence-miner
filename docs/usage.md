# Usage

[← README](../README.md) · [Features](features.md) · [Usage](usage.md) · [Architecture](architecture.md) · [Building](building.md) · [Validation](validation.md) · [Dictionaries](dictionaries.md) · [Roadmap](roadmap.md)

Step by step from a fresh install. The website has the same flow with screenshots: [docs](https://wilsonnet.github.io/droid-sentence-miner/docs/getting-started/installation/).

## Requirements

- Android 8.0 (API 26) or newer. Audio capture requires Android 10+; screen sharing follows the
  Android 14/15 consent flow (app picker + foreground service type).
- [AnkiDroid](https://github.com/ankidroid/Anki-Android) (2.16+) and/or desktop Anki with
  [AnkiConnect](https://foosoft.net/projects/anki-connect/).

## Setup and daily use

0. **Language** — the first launch asks what you are learning: Japanese (default), English, German,
   French or Korean. Change it later in *Settings → Language*, where the other languages also offer their
   OCR pack (21–23 MB; Korean needs it, because the built-in reader has no Hangul). They install their
   main dictionary and its pronunciation companion under *Settings →
   Dictionaries* ([which ones](dictionaries.md)); the steps below are the same. A lookup that finds
   nothing names the language it searched and offers to switch when the word is in another
   language's script.
1. **Dictionaries** — open *Settings → Dictionaries* and install **Jitendex** and **Kanjium pitch accents**
   with one tap each (or import any Yomitan `.zip` with *From files* or *Google Drive*, e.g. a
   monolingual dictionary; drag it first if you want it on cards — the top dictionary is the one cards get, and the popup lets you pick another per card). In *Settings → OCR*, tap *Download meikiocr models* (31 MB).
2. **Anki** — in *Settings → Anki* pick a backend:
   - *AnkiDroid*: install AnkiDroid, grant the API permission from that page, and enable
     *Settings → Advanced → AnkiDroid API* inside AnkiDroid.
   - *AnkiConnect*: start Anki with the AnkiConnect add-on and enter the URL
     (e.g. `http://192.168.1.10:8765`).
   Pick a deck and note type (a "Droid Sentence Miner" note type is created automatically).
3. **Quick lookup** — on Home pick the floating bubble mode (*Quick lookup* or *Scan region*),
   tap *Start floating bubble*, then switch to your game or app and tap the bubble; hold it for
   the full menu. Drag a box over a word, lift: the definition pops up next
   to it with *+ Anki* (sentence = the boxed text, audio from the replay buffer); the ✎ beside it
   opens the card editor to trim the sentence and the audio first. Tap another word
   in the box to look that one up; tap anywhere else to close. A tap without a drag cancels.
   Turn on *Accessibility → Installed apps → Quick lookup screenshots* once (Android 11+; the
   first bubble tap opens that page) and quick lookups and one-off scans never ask for screen
   sharing again — the service only takes a screenshot when you box a word and reads no app
   content. If the switch is greyed out (APK installed from a browser/file manager, Android 13+):
   *App info → ⋮ → Allow restricted settings*. Auto OCR still asks for screen sharing each
   session: Android has no other way to record the playback audio for sentence cards.
4. **Auto OCR (recommended for games/video)** — open the game, long-press the bubble → *Start
   auto OCR* (or set *Bubble tap* to *Scan region* and tap the bubble → *Live*); *Live* uses the box you drew as the text area when this orientation has none, and
   turns into *Stop live* while auto OCR runs. In the
   share dialog choose *A single app* → your game. If no text area exists for the current
   orientation the area editor opens: drag boxes over the dialogue/subtitle area (drag to move,
   corners to resize, × to delete; drag the toolbar by ⠿ out of the way) and *Save*. To change
   them later (e.g. a different video), tap ✎ in the *Live text* window or long-press the bubble →
   *Auto OCR text areas*. If the screen capture ends (the captured app was closed, consent
   revoked), the bubble menu offers *Restart screen capture*. New lines
   appear in the floating *Live text* window — tap a word to look it up in place and mine it with
   the line's audio and screenshot (hold a line for the full panel). Everything is also on the *Texts* tab.
   While it runs, just tap a word in the real subtitle on screen to look it up (the video pauses
   until you close the definition). Toggles: *Settings → Tap text on screen to look it up* and
   *Pause the video while looking up*.
5. **Manual scan (one-off)** — long-press the bubble → *Scan once: pick a region* (or tap it in
   *Scan region* mode), adjust
   the capture box and hit *Scan region*. This box is separate from the auto OCR text areas. Tap a
   highlighted word for definitions, then *Anki*. Manual scans are logged on *Texts* too.
6. **Audio** — on by default; grant the microphone permission when asked (Android requires it for
   playback capture). *Settings* has the buffer length, start/end offsets, silence trimming and
   volume normalization. Apps that opt out of capture (DroidDeck, Netflix) record silence unless
   you enable *Microphone fallback* (Settings or the bubble menu). Offline word audio: copy a
   local-audio-yomichan `user_files` folder to the phone and pick it in *Settings → Advanced →
   Local audio*.
7. **Ebooks** — open *Read* → *Books* (tablets: *Books*), tap **+** and pick EPUB or HTMLZ files.
   Tap a cover to read; tap the middle of the page to show the bars (contents, bookmark, reader
   settings, progress slider). Tap a word to look it up and *+ Anki* it.
   **Public library**: in *Books*, tap the *Public library* card. Pick a level, an author or
   today's pick, tap a book and *Get*; *Open* reads it. The search icon also searches the whole
   source (Aozora Bunko, Project Gutenberg, Wikisource).
8. **Paper books** — tap **Snap** (phones: the camera button in the bottom bar; tablets: the top
   of the rail) and photograph the page (flat, well lit, filling the frame),
   tap the paragraph on the photo, then tap a word in its text to look it up and *Anki* it
   (hold + drag to pick the exact characters yourself; tap words inside the definition to dig deeper).
   After a photo the page opens in the overlay reader: tap the printed text itself to look it up,
   pinch to zoom; ✕ or Back returns to the paragraph view (*Read on the photo* reopens it).
   Arrows step through paragraphs; ✎ corrects the OCR text.
9. **Manga (`.cbz`, `.pdf`)** — open *Read* → *Manga* (tablets: *Manga*) and import `.cbz` or `.pdf` comics (a `.cbz`
   optionally paired with a `.mokuro` file of the same name) via *From files* or *Drive* (*Browse my Drive* or public Drive
   links/folders). Use the volume card menu (`⋮`) → *Prepare OCR (all pages)* to pre-OCR an entire
   volume in the background, or tap any volume to read on the go. For the best offline OCR open
   *Reader settings* (⚙) → *Download manga OCR models* (34 MB) once; *Auto* then reads pages
   on-device (Google Lens when online until then, ML Kit offline). Tap any character or bubble gap for instant definitions, and tap
   *+ Anki* to crop the exact panel or bubble before sending the card. Use the top bar icons to
   re-OCR a page, cycle *Transparent / Light / Dark / Hidden* overlays, edit OCR text boxes, or
   open *Reader settings* to pick *Single page / Double page / Vertical scroll* and *Auto / Manga OCR / Google
   Lens / ML Kit*. For mokuro-quality text, run `mokuro volume.cbz` on a PC and import the
   `volume.mokuro` it writes together with the `.cbz`.
10. **AI explanations (optional, off by default)** — switch on *AI explanations* on Home; the card
   shows what's left to set up. Then tap ✦ in any lookup popup for a grammar breakdown of the
   sentence. In *AI app* mode it opens Gemini (if installed) with the prompt typed: tap send. For
   answers inside the popup, open *Settings → AI explanations → Answers → API key*, pick a provider,
   tap *Get a key from …*, paste the key and *Send a test*. Free keys without a credit card:
   **Google Gemini** (Google AI Studio; default `gemini-flash-lite-latest`) and **OpenRouter**
   (`:free` models; default `openrouter/free`) — both work as soon as the key is pasted. An
   **Ollama Cloud** key is free too, but its API answers needed credits when tested (2026-11-20). Edit or add prompts there, and choose where answers go on cards. Switch AI off again
   on Home or in Settings: every AI button disappears.
11. **Test drive** — the Home tab has a built-in sample (a public-domain Aozora Bunko passage) and
   an image picker to test OCR + lookup without a game.

## Remote control: Netflix on the computer, lines on the tablet

Settings live in the **More** tab, below *Remote control*. Streaming apps on Android allow neither
recording nor screenshots, so for those the video plays in the computer's browser with
[asbplayer](https://github.com/killergerbah/asbplayer), and this app is its remote.

1. Open *More* → *Remote control* → *asbplayer*. It shows an address like
   `ws://192.168.0.10:8766/ws/ab12cd34`. Both devices must be on the same network. The last part is a
   private key: only a browser that has the address can connect.
2. On the computer, open asbplayer's settings → *Misc* → *WebSocket interface*, switch on *Enable
   WebSocket client* and paste the address. It connects within ten seconds. asbplayer has one server
   address, so its Anki add-on isn't connected meanwhile (its default was `ws://127.0.0.1:8766/ws`).
   The router can give this device a new address later: if asbplayer stops connecting, paste the new one.
3. Play a video and load its subtitles in asbplayer. The current line shows large on top, all
   lines are in the list, and the controls are at the bottom.
4. Tap a word for its definition (the video pauses until you close it; switch that off in ⋮). Tap a
   time to play from there. *+ Anki* plays the line once on the computer to record it, then goes back.

For audio on cards, click asbplayer's toolbar icon once on the video's tab: the browser allows recording
only after that. Without it no card is added the first time; a second try adds it without audio.

Following the video needs asbplayer 1.25. **Play/pause** and **hide subtitles on the computer** need the
`dsm-remote` build of asbplayer (one extra command, `shortcut`); without it those buttons aren't shown. To install
that build, run `pnpm --filter @project/extension run build` in its checkout, open `chrome://extensions`,
switch on *Developer mode*, choose *Load unpacked* and pick `extension/.output/chrome-mv3`. Switch the
store version off while using it; settings move over with asbplayer's *Export* / *Import settings*.

## Videos on the computer, lines on the tablet

For video files you have on a computer. Nothing is installed there, and the videos never leave it.

1. Open *More* → *Remote control* → *Videos on your computer*. It shows an address like
   `http://192.168.0.10:8767/ab12cd34`. Both devices must be on the same network. The last part is a private
   key. The address works while the screen is open and for ten minutes after.
2. Open it on the computer in Chrome, Edge or another Chromium browser.
3. Drop a video or a folder on the page, or choose one. A subtitle file with the video's name next to it
   loads by itself (drop or choose the folder, or both files together). Otherwise use *Subtitles* on this device: *Find on Jimaku* or *Load
   file*, or drop the file on the playing video.
4. If the lines come early or late, tap *Sync to audio*. The lines are kept for that video.
5. Tap a word for its definition, a time to play from there, *+ Anki* for a card with audio and picture.

The page remembers in that browser how far each video was watched. A browser can't reopen a folder by itself:
after closing the page, pick the title under *Continue watching* and choose the same folder again. If the router gives this device a new
address, the browser sees a new site and its history starts empty.

Keys on the page: space play/pause, ←/→ 5 s, A/D previous/next line, N/P next/previous episode, C subtitles, M mute,
L episode list, F full screen. Which video formats play depends on the browser; subtitles inside an MKV aren't read.

## Watching videos and mining from subtitles

1. **Video** tab → **Add videos**. Pick the episodes *and* their `.srt`/`.ass` files together.
   For Google Drive, open the picker's side menu → *Drive*, go to the folder, long-press the first
   file and tap the others, then *Select*.
2. Open the series and tap an episode (or *Resume*).
3. If the subtitles are off, open **Sync** and tap **Sync to audio**. If you have a correctly timed
   subtitle file in another language, use **Sync to another subtitle** instead. To fix it by hand,
   pause where a line is spoken and tap **Current** under *Line to now*.
4. Tap a word in the subtitle to look it up, then tap **+ Anki** for a card with the sentence, its
   audio and the frame.
5. No subtitle file? Use the episode's ⋮ menu → **Find subtitles on Jimaku** (needs a free
   jimaku.cc API key).

