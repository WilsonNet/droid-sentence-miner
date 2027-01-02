# Roadmap

[← README](../README.md) · [Features](features.md) · [Usage](usage.md) · [Architecture](architecture.md) · [Building](building.md) · [Validation](validation.md) · [Dictionaries](dictionaries.md) · [Roadmap](roadmap.md)

Ideas and known gaps, roughly in priority order. Shipped work moves to [CHANGELOG.md](../CHANGELOG.md)
(the `dsm-docs` skill checks this list against the code at the end of every task).

- AI explanations: models that only speak OpenAI's Responses API (some GPT models on gateways)
  aren't supported; the Claude/ChatGPT app hand-off and the direct Anthropic and OpenAI providers
  were only checked through the OpenCode gateway, not with their own keys (Gemini, OpenRouter and
  Ollama Cloud were checked with their own); Groq, Cerebras and Mistral are untested; Gemini (and
  other apps) can't be made to send the prompt by themselves, the user taps send; answers are
  English-only unless the prompt is edited.
- More study languages: a module is `lang/<code>/` + registry entry + recommended dictionaries
  (wty has Wiktionary dictionaries for dozens of languages, PP-OCRv6 reads 50). Spanish
  and Chinese are the obvious next ones; Chinese needs its own segmentation.
- Korean: spacing errors in the text (*안녕하 세요*) aren't repaired across the space; the pronunciation
  rules can't know lexical tensing (*물고기* [물꼬기]) without the pronunciation dictionary; sound
  effects in webtoons aren't flagged, because the bubble detector only runs for Japanese.
- Make `build_pack.py` zips byte-reproducible (fixed timestamps), so a rebuilt pack keeps its SHA-256.
- German: separable verbs are only joined when the particle ends the clause and the joined verb is
  in the dictionary; compound splitting takes the longest known head (*Arbeitsplatzangebot* →
  Arbeit + Platzangebot); PaddleOCR's character set has no „ (low quote), so it's dropped.
- French: reflexive verbs whose dictionary has no "se …" headword (wty-fr-en lists *se lever*'s
  senses under *lever*) open the bare verb; the pronoun is a separate tap.
- English: book mode is untested on English print; no English frequency dictionary is offered;
  irregular forms rely on Wiktionary's form-of entries; the English OCR pack is only used for
  English (PaddleOCR on Japanese untested).
- Move the meikiocr graph cuts (`assets/meiki`, 3.6 MB, Japanese-only) into a Japanese language
  pack so English-only installs don't carry them (they're tied to the downloaded originals'
  SHA-256 anyway).
- Auto OCR keeps background text inside the area (a slide behind YouTube captions): a caption
  box / contrast filter for spaced languages would help.
- Text areas per app (a game's dialogue box and a video's subtitle band need different boxes;
  areas are per orientation only today).
- Neural VAD (Silero via ONNX Runtime, as GSM uses) for finding the voice in a clip. The energy
  trimmer behind *Trim silence* and the card editor's suggested range works on Nightshade
  microphone clips, but needs a stricter threshold and a gap rule to step over background music
  and later sounds, and clipped speech under rain/music in the YouTube test.
- RNNoise (as OBS uses) for the microphone fallback instead of the device's voice suppressor
  (a simple STFT Wiener filter on top of the platform suppressor measured no better).
- Vertical text for screen OCR and Book mode (both ML Kit). The manga reader's PP-OCRv6_manga +
  bubble detector reads tategaki well (84–88/99 bubbles vs ML Kit's 21) and could serve them;
  meikiocr's vertical recognizer (`meiki.text.rec.v0.vertical.32x480`) scored 53/99 on manga
  line crops (game-trained), so it is not the candidate.
- Manga reader: merge/split text boxes by hand (Manatan's merge anchor). Sound effects inside a
  bubble region (shouts like わああああ) are still read as text; a detector with an onomatopoeia
  class (koharu-yolo26s: frame / dialogue / balloon / onomatopoeia, 46 MB, license "other") could
  subtract them, but needs a license check and on-device timing first.
- Skip the detector on visual novels: a simulation (static background, typewriter text) showed
  reusing the last line boxes, grown rightwards for typewriter text and verified by the
  recognizer, cuts detector runs by ~65 % with identical lines; on video it saves nothing (the
  band changes everywhere every frame).
- Hotkey toggle for the live/lookup overlay (gamepad button or volume key via an accessibility
  service), as meikidroid does — handy on Android handhelds.
- Quick Settings tile to start/stop the overlay.
- Per-dictionary frequency display modes, picking a specific sort frequency dictionary (today the
  highest-priority enabled frequency list wins automatically), and `{frequency-average-rank}` /
  occurrence-based markers on cards.
- Emulator capture E2E: MediaProjection frames go black once video plays on the emulator, so
  auto OCR is only validated on real devices. Find a working GPU/rendering setup or a
  frame-injection test path.
- Kindle and KOReader: import highlights (`My Clippings.txt` over USB OTG, KOReader's highlight
  export/sync) and mine their sentences. A stock Kindle has no network API.
- Ebook reader: no in-book search, text-to-speech, custom fonts or sync between devices (ttsu syncs
  through Google Drive); fixed-layout EPUBs are read as flowing text; DRM-protected books can't be
  opened.
- Optional ASR engines (e.g. whisper.cpp or Moonshine via JNI) as an alternative/complement to OCR
  for games with hard-to-read fonts.

## Remote control

- The `shortcut` command lives in our asbplayer branch and is proposed upstream
  ([PR #1672](https://github.com/asbplayer/asbplayer/pull/1672)); once released, the store version is enough.
- Videos on the computer: tested in Thorium (Chromium) only; Firefox, Brave and Chrome are untested. Subtitles inside the
  file aren't read, so an MKV's own English track can't serve as the timing reference.
- Without asbplayer's toolbar click the browser refuses to record; nothing in the app can click it.

## Video player

- **Jimaku archives:** search and plain subtitle files were run with a real key (2027-01-01); `.zip` handling is only
  unit-tested, and `.7z` and `.rar` archives are refused. The season in a file name (S02) doesn't choose the entry yet.
- **Embedded subtitle tracks:** these show only their current line (mpv `sub-text`). There is no
  line list or sync for them, and they can't be a reference for *Sync to another subtitle*.
- **Secondary subtitles:** no second subtitle (e.g. English) under the Japanese one yet.
- **Card clips:** they still use MediaCodec (~0.6 s for a 2.4 s line). The headless mpv decoder
  could cut them faster.
- **Streaming:** Drive videos are copied to the device first; there is no streaming.
- **Condensed audio:** no condensed audio export, and no batch subs2srs deck export.

