# Validation

[← README](../README.md) · [Features](features.md) · [Usage](usage.md) · [Architecture](architecture.md) · [Building](building.md) · [Validation](validation.md) · [Dictionaries](dictionaries.md) · [Roadmap](roadmap.md)

What was measured, on which device, and how. Recipes and scripts: [`.opencode/skills/dsm-ocr-eval`](../.opencode/skills/dsm-ocr-eval/SKILL.md), [`dsm-audio`](../.opencode/skills/dsm-audio/SKILL.md), [`dsm-debug-api`](../.opencode/skills/dsm-debug-api/SKILL.md), `tools/`.

- English OCR, 80 frames of caption sentences drawn over TED-talk footage in four styles
  (outlined subtitle, VN dialogue box, yellow shadowed subtitle, dark-on-light panel; exact
  ground truth; `tools/ocr-eval/gen_latin_set.py` + `score_latin.py`), Xiaomi Pad 7 through the
  app's `/ocr` pipeline (2026-11-08):

  | Engine | CER | WER | Exact lines | Median ms |
  | --- | --- | --- | --- | --- |
  | ML Kit (bundled Japanese model, reads Latin too) | 6.0 % | 12.2 % | 61 % | 420 |
  | PaddleOCR PP-OCRv5 det + PP-OCRv6 small rec (English pack) | 3.7 % | 3.5 % | 86 % | 165 |

  Desktop (ONNX Runtime, same frames, `run_paddle.py`): PP-OCRv6 small det+rec 5.5 % / 4.5 %,
  en_PP-OCRv5 mobile 4.6 % / 4.6 %, PP-OCRv6 tiny 5.7 % / 7.9 %; most remaining errors are
  slide text behind the caption read as extra words. ML Kit's errors are mostly missing spaces
  and stray kanji.
- English auto OCR on YouTube (TED talk `arj7oStGLkU` with its English captions, landscape
  fullscreen, PaddleOCR pack, text area on the captions): 20/20 logged lines identical to the
  subtitle file. Sentence clips cross-correlated against the video's own audio (NCC 0.98–0.99):
  each clip covers its cue fully, starting 0.15–0.34 s before it and ending 0.5–0.65 s after.
- English lookups, Wiktionary English (1,630,667 entries) + IPA with the 8 Japanese
  dictionaries also installed (unused): a tap on a 7-word line, warm, 68 ms median (wordAt 31,
  lookup 6.5, popup HTML 31). Import: 5 min on the Pad 7.
- German (Xiaomi Pad 7, 2026-11-09), Wiktionary German → English (602,286 entries) + German IPA,
  with the Japanese and English dictionaries also installed: *gemacht* tap → popup 54 ms warm
  (lookup 5 ms, popup HTML 43 ms); Hund, Mädchen, ging, gemacht, aufgemacht, schönen, schnelleren,
  Häuser, Lehrerinnen, anzufangen, HUND, Straße all resolve. Wiktionary word audio found for Hund,
  Mädchen, Wörterbuch, schön, Entschuldigung. OCR on 3 rendered lines (Arial 44 px, umlauts, ß,
  „…“): ML Kit and PaddleOCR (English pack) exact except PaddleOCR drops „ (not in its charset) —
  a smoke test, not a benchmark. Cards: *Droid Sentence Miner (German)* created on the first card
  with Gender = der, IPA = /hʊnt/, word audio; with IPA set to *Nothing* in the field mapping,
  *Haus* came out with IPA empty (Gender = das) and the mapping reset brought it back.
- French (Xiaomi Pad 7, 2026-11-20), Wiktionary French → English (494,981 entries) + French IPA:
  l'homme, L’homme, mangeait, chevaux, qu'il, s'appelle, aujourd’hui, pomme de terre, parlerons,
  heureuse, BONJOUR, finissaient, commençait, suis (→ être, suivre, estre), était, plaisent all
  resolve; tap → popup 61 ms warm on a 13-word caption. OCR, 80 TEDx caption frames
  (`Cpa1i82J23s`, French manual subs): ML Kit 3.6 % CER / 14.3 % WER / 40 % exact / 182 ms,
  PaddleOCR pack 2.1 % / 2.9 % / 81 % / 218 ms. Live YouTube (same talk, French captions,
  fullscreen, area `l=0.03 t=0.70 r=0.97 b=0.93`, pack): 33/35 logged lines identical to the
  caption file (misses: a dropped space before *?*, a stray *l*); 7 sentence clips cross-correlated
  with the video's audio at NCC 0.90–0.99, each covering its cue (start 0.06–0.45 s early, end
  −0.21 to +0.83 s). Word audio (Wiktionary page source) found for chat, manger, homme, pomme de
  terre, aujourd'hui, être, cheval, passion, choisir. Cards (deck *DSM*, Anime Cards): *passion*
  and *choisissez → choisir* with IPA in Reading, sentence, clip, screenshot, word audio;
  `/card_fields` shows Gender un/une for nouns. Comic: Pepper&Carrot ep. 6 (French, CC-BY) as a
  .cbz in the manga reader, offline OCR via the pack; tapping *concours* opens the noun (masc) and
  *concourir* with its inflection. Pronominal/caps/chains: *s'appelle* → [s'appeler, appeler],
  *allées* → [allée, aller, s'en aller, y aller], ETE → été, ECOLE → école, ETAIT → être.
- Korean (Xiaomi Pad 7, 2026-12-26):
  - *Deinflection*: every valid case of Yomitan's Korean test table (600+) is undone in unit tests;
    20 of 20 words tapped in sample sentences selected the right word.
  - *OCR models* (desktop, KRDICT sentences over video, 96 frames): PP-OCRv5 Korean 8.3 % CER / 20.9 %
    WER / 14 % exact, **PP-OCRv6 small Korean 7.1 / 10.2 / 60 %**, v6 tiny 9.5 / 21.2 / 33 %. 48 frames of a
    real talk with its captions: v5 8.0 / 31.4 / 19 %, v6 small 8.1 / 23.4 / 40 %.
  - *Live YouTube* (`myQeHo6IRv8`, Korean captions, portrait, 55 s): 17 of 18 lines exact, 1.2 % CER,
    115 ms a read. Tapping *받을까요* opened 받다 with its ending and pronunciation.
  - *Manhwa*: nine panels of a free webtoon joined into one 690×8640 strip, 29 bubbles. Google Lens read
    28 exactly (19 before the row-gap cap), the offline pack 26 (12 before), 0.3–1.0 s a strip.
  - *Library*: 만년 셔츠 downloaded and imported in 0.7 s. The published `lang-ko-1` pack was downloaded in
    the app and matched its hash.
  - *v0.22.0 release build* (R8, Pad 7): first run in Korean, OCR pack and KRDICT EN installed, a shared
    도와주세요 opened 도와주다 and 돕다, the built-in OCR sample ran; no crashes.
- German OCR benchmark (Pad 7, 2026-11-20), 73 TEDxStuttgart caption frames (`9CZBIaaiPRI`, manual
  German subs, `gen_latin_set.py`): ML Kit 2.8 % CER / 7.0 % WER / 60 % exact / 417 ms, PaddleOCR
  pack 1.8 % / 2.1 % / 77 % / 239 ms (desktop 1.6 / 2.5).
- Lookup speed with 8 dictionaries (~2.1 M rows: Jitendex, Kanjium, Pixiv, 広辞苑, 三省堂, 実用日本語表現,
  新明解, 大辞林), Xiaomi Pad 7, `/lookup_bench` median per tap (line scan + lookup + popup
  HTML), before → after the lean-scan/cache work:

  | Tap | New line | Same line again |
  | --- | --- | --- |
  | 歯がゆく (long line) | 297 → 147 ms | 309 → 7 ms |
  | 詳しい | 234 → 113 ms | 277 → 10 ms |
  | 猫 | 97 → 38 ms | 103 → 16 ms |
  | こう (487 terms, 630 KB HTML) | 468 → 170 ms | 520 → 120 ms |

- Dictionary import, Xiaomi Pad 7, 6 monolingual zips (540 MB) picked at once from the user's own
  Drive via *Browse my Drive*: Pixiv Light (723,926 terms), 広辞苑 第七版 (257,602), 三省堂国語辞典
  第八版 (93,091), 実用日本語表現辞典 v2 (55,377), 新明解 第八版 (100,593), 大辞林 第四版 (334,748):
  1.56 M terms in 7 min 45 s, app in the foreground. Before streaming the banks, 広辞苑 crashed the
  app (one term bank needed a 268 MB String on a 256 MB heap).
- OCR accuracy, same crops for both engines (character error rate / exact lines; Galaxy S24+;
  recipe and scripts in `.opencode/skills/dsm-ocr-eval` and `tools/ocr-eval`):

  | Test set | ML Kit | meikiocr |
  | --- | --- | --- |
  | Hardsub travel vlog, 229 frames, hand-checked ground truth | 9.6 % / 48 % | 3.0 % / 81 % |
  | Real subtitles burned on footage, bold outlined, 102 frames | 4.6 % / 60 % | 0.24 % / 97 % |
  | Same, boxed (YouTube-like), 102 frames | 0.65 % / 92 % | 0.16 % / 98 % |

  meikiocr speed per 1920×238 subtitle-band crop on the phone (debug build, `/ocr_bench`):
  135–150 ms with the full 960×544 detector, 63–67 ms with the shorter detector cut and the
  any-width recognizer, at identical CER on both burned-subtitle sets and within frame-to-frame
  noise on the hardsub vlog (re-labelled 240-frame set: 2.62 % → 2.68 % CER, 10 frames better,
  10 worse). Live auto OCR, YouTube portrait player, same 4 minutes of the hardsub vlog: 214 →
  80 ms per read, 111 lines each, 102 exact each. Live auto OCR on the hardsub vlog with meikiocr:
  84 lines, 0 duplicates, 82 % exact, 1.9 % CER (several "errors" are meikiocr fixing the
  creator's own typos). Auto OCR with soft subs: 54/54 lines, 0 junk, 0 duplicates.

- Auto OCR end-to-end on a Galaxy S24+ (Android 16) against a YouTube video with Japanese soft
  subtitles, compared with the subtitle file and the original audio (see AGENTS.md for the
  recipe): every subtitle cue in the run was logged (61/61, 56 exact, mean character accuracy
  0.99), line start times within ±300 ms (p90) of the cue, and every voice clip located in the
  original audio at correlation ≥0.97, starting 160–1080 ms (median ~400 ms) before the subtitle.
- Visual novel on a Xiaomi Pad 7 (HyperOS 3, Snapdragon 7+ Gen 3): Nightshade through DroidDeck,
  meikiocr, text area on the dialogue box (`2272×427` crops, `detHeight=224`). Before: lines froze
  at the first half-typed read (戦乱の世におい). After: every line of the prologue and first scene
  logged complete (3-line narration included), short exclamations like 「百花……っ」 kept, 一筋 no
  longer turned into ー筋. With Nightshade actively running (`Nightshade.exe` ~80 % CPU +
  `surfaceflinger` ~36 % + `gamescope` ~18 %), the shorter detector cut, any-width recognizer and
  `threads = 3, allow_spinning = 0` default drop `/ocr_bench` wall time from 196 ms to 114–122 ms
  (live auto OCR on a 9-line scene replayed via Quicksave/Quickload: 185 → 114 ms per read, 0 %
  Japanese character difference) and CPU core-time per OCR from 768 → 350–376 CPU-ms (293 CPU-ms
  at 2 threads). On the YouTube app in fullscreen (`MH6JpXmv4zI`, 2.5 OCRs/s over moving background),
  live auto OCR drops from 159 → 93 ms per read and CPU core-time from 699 → 311 CPU-ms (173 % →
  78 % continuous CPU; 455 CPU-ms / 111 % with 4 spinning threads). Throttling `ImageReader`
  acquisitions to 100 ms and checking `FrameSignature` directly on the `Image` RGBA buffer without
  `Bitmap` allocation cuts DSM's idle CPU on a static Nightshade dialogue line from 26–44 %
  (~150 MB/s GC churn) to 5 % (0 MB/s churn). Device audio came back
  as digital zeros (`AudioRecord … [mute]`); with the microphone fallback the voiced lines are
  audible in the clips (speech at ~2000 RMS after normalization vs ~15 raw at the tablet's
  volume). Cards mined from the popup (手薄, 術) had sentence, screenshot, word audio and clip.
- Microphone fallback FX chain on the Xiaomi Pad 7 (30 Japanese speakers from Forvo played through
  the speaker and recorded back by `/mic_measure.wav`, scored against the original with
  `tools/mic-eval`): the measured speaker → mic curve is −12…−17 dB at 160–250 Hz, −13 dB at
  2.5 kHz and +15 dB at 6.3 kHz. The calibrated EQ cuts the spectral deviation from 6.9 to 1.8 dB
  and lifts PESQ-wb from 2.14 to 2.60 and STOI from 0.868 to 0.881 (old chain: suppression +
  compressor); on-device calibration matches the Python reference fit (each band within 2 dB, separate measurement runs). In
  Nightshade the 6.3 kHz resonance is gone from the clips. Cost: 1.3 % of one core while the mic
  is in use, nothing while device audio works.
- JVM unit tests (506 on 2026-12-18, incl. `ArchitectureTest`; current count in [building.md](building.md)): among them Chrome Lens protobuf request/response &
  rotated geometry decoding (`ChromeLensProtoTest`), `.cbz` page inspection/decoding
  (`CbzArchiveTest`), `.mokuro` JSON parsing (`MokuroParserTest`), noise/furigana/page-number
  removal, speech-bubble Union-Find clustering, and nearest-glyph tap fallback (`MangaOcrEngineTest`),
  panel crop presets/clamping (`PanelCropMathTest`), Drive CBZ/Mokuro stem matching (`DriveLinksTest`),
  speaker-correction EQ (FFT, biquads, response from pink noise, fit of the
  measured Pad 7 curve, chain), meikiocr detector/recognizer input sizing, frame change detection (one typewriter glyph counts; direct RGBA buffer with row stride), loudness
  normalization, popup placement (flip/size/shift), screen text layer (subtitle glyphs → screen fractions, signage skipped), book page layout (tategaki order, ruby filter incl. real manga ruby, split sentences, per-character photo positions), H→エ fix, pitch graphs (byte-identical to Yomitan), word audio sources, Anki field mapping, meikiocr decoding, OCR text fixes (一→ー), text areas, line consensus, replay buffer, voice trimming, line tracking, clip windows, subtitle-row
  filtering, deinflector (conjugations across godan/ichidan/suru/kuru/adjectives),
  glossary parsing/rendering (incl. Yomitan-style images: Pixiv logo, 広辞苑/三省堂 node shapes, sizes, monochrome, collapsed, Anki media names), OCR post-processing (merge, furigana filter, normalization),
  VAD segmentation, PCM utilities, Yomitan index parsing & dictionary update checks, Google Drive
  link/folder-listing/download-confirm parsing, streamed bank parsing.
- 4 on-device instrumented tests: VAD segmentation with real waveforms, AAC/M4A encoding through
  MediaCodec, WAV fallback.
- Book mode on a Galaxy phone (`/book` with synthetic photographed pages, Noto Serif 44 px,
  slightly rotated and blurred): vertical page read as 2 paragraphs in correct column order in
  ~340 ms, horizontal page 174 ms with a comma-split sentence rejoined; ML Kit still misread a few
  kanji on the blurred render (吾→音, 間→問), hence the ✎ fix-up. Camera intent, paragraph tap
  and word lookup checked in the UI.
- Screen dictionary on the Galaxy phone with the hardsub vlog (`MH6JpXmv4zI`) in YouTube's portrait
  player, meikiocr, area over the subtitle band: the layer window followed each subtitle (fitted to
  the line, e.g. `[210,601]–[865,711]` px), a tap mid-word looked up the word covering it with the
  popup right under the subtitle, YouTube's media session went PAUSED on the tap and PLAYING on close.
  Fullscreen landscape: paused, controls hidden, tapping 入 looked up 入りたい with the popup flipped
  above the subtitle at 1688×899 px (was 900×263 before the Popper-style placement).
- Book mode on real manga: 6 pages of *Black Jack ni Yoroshiku* vol. 1 (Shuho Sato's officially
  free Japanese PDF from densho810.com, rendered 1414×2000) on the Galaxy phone, 140–250 ms per
  page. Every typeset dialogue bubble and caption was found, columns in the right order; misses were
  a short "25歳" label, a "卒……" fragment and stylized signs; handwritten SFX are ignored. Ruby
  columns (about half the body width) are dropped; ML Kit's エ→H and ……→".." errors are corrected.
  Rendering at 1.5× changed nothing, so resolution is not the limit. Overlay reader on the same
  page: tapping a kanji in a bubble highlighted exactly that word on the photo and opened its entry;
  hold-and-drag selected along the column. Pinch zoom is not covered by adb tests (single touch).
- Emulator end-to-end: Jitendex one-click install (436,555 terms), OCR of an Aozora Bunko passage
  (20 matched words, deinflection of 走れ → 走る), popup lookup, mining into a real AnkiDroid
  installation (card verified with image), and mining through AnkiConnect against a mock server
  (note + media verified), plus MediaProjection consent flow.
- Manga `.cbz` reader on Xiaomi Pad 7 (`c2bd6564`): imported a real 227-page Japanese manga
  volume (`berserk-v01-1990-digital-sd-kg-manga.cbz`, 86 MB) from the user's Google Drive via
  *Browse my Drive*; verified cover shelf & reading progress, single-page, double-page RTL spread,
  and vertical-scroll reading modes, Transparent / Readable (Light) / Readable (Dark) overlays,
  inline *Edit text boxes* dialog, and tap-to-lookup inside grouped vertical speech bubbles. Tapping
  *+ Anki* on `天国` opened `PanelCropperDialog` with *Panel* / *Bubble* / *Full page* presets and
  unclipped bottom actions above the HyperOS navigation bar (`Cancel`/`Add to Anki` at `y = 3036..3168`),
  and `/anki_notes` confirmed the resulting *Anime Cards* note received the merged bubble
  `Context Sentence` and cropped panel `Picture` media. Also verified paired `.cbz` + `.mokuro`
  multi-file import (*Mokuro* badge, instant `.mokuro` box rendering without running ML Kit OCR,
  and in-reader popup lookup).
- Manga OCR 3-engine benchmark & Manatan pipeline on Xiaomi Pad 7 (`c2bd6564`, 5 real pages from
  *Berserk* Vol 1: `p010`, `p011`, `p013`, `p016`, `p020`, `844×1200`):
  - **meikiocr** (horizontal game model): 155–900 ms/page; returned empty on `p010`, garbled `1ラ作化光`
    on `p013`, and missed dialogue bubbles on `p016`/`p020`.
  - **ML Kit Japanese** (offline vertical): 93–202 ms/page; dropped `地獄へ` on `p010`
    (`天国をあじわいながら` → `天国をあ:し、わいなから落ちるが`), scrambled column order on `p013`/`p016`,
    and misread kanji on `p020` (`盗賊` → `盗競`, `ボス` → `茶ス`).
  - **Google Lens** (`ChromeLensOcr` + Manatan `MangaOcrGrouping`, on-device `/manga_ocr`):
    1232–1967 ms/page; cleanly grouped full speech bubbles (`かかったな小僧オオオ!!`,
    `天国をあじわいながら地獄へ落ちるが`, `野郎ォ……誰だあ！！！`, `コカ城の盗賊だなあんた？`,
    `それじゃあんたらのボスに言伝頼まれてくれないかな？`), filtered `18` edge page numbers
    (`p016`/`p020`) and pure SFX (`p011` returned `[]`).
  - **In-app verification (`c2bd6564`)**: shelf menu *Prepare OCR (all pages)* showed live progress
    (`OCR 8/227` after 4 s) and cancelled back cleanly; *Re-run OCR on page* switched page 20 from
    *Offline OCR* to `20 / 227 · Lens`; *Readable (Light)* overlay and *Reader settings* (`Auto` /
    `Google Lens` / `On-device`) rendered cleanly; tapping `盗賊` near the right edge (`1610, 825`)
    and tapping the whitespace gap between columns inside the bubble (`1630, 800`) both opened the
    dictionary popup without turning pages, while tapping the empty left margin turned to page 21.
- Manga OCR engines vs hand-checked ground truth (2026-11-16, `tools/manga-eval`, 11 pages: One Piece
  v99 color 1370×2160 ×5, Berserk v1 844×1200 ×6; 99 dialogue/narration bubbles, SFX and
  punctuation-only bubbles excluded, scored punctuation-insensitive; best single block per bubble).
  On-device = Xiaomi Pad 7 `c2bd6564` via `/manga_ocr`, host = 16-core x86 CPU:

  | Engine | exact | CER ≤ 0.1 | bubble CER | char recall | ms/page (median) |
  | --- | --- | --- | --- | --- | --- |
  | mokuro 0.2.4 (desktop: comic-text-detector + manga-ocr) | 89 | 95 | 0.015 | 0.991 | ~7000 host |
  | manga-ocr on bubble-detector regions (host) | 88 | 92 | 0.032 | 0.993 | 1944 host |
  | PP-OCRv6_manga + region grouping (host prototype) | 88 | 88 | 0.040 | 0.987 | 264 host |
  | **Manga OCR on-device** (`engine=local`) | **84** | **87** | **0.044** | 0.986 | **696** (343–1530) |
  | Google Lens + region grouping (`lensreg`) | 71 | 75 | 0.128 | 0.967 | 1521 |
  | Google Lens + Manatan merge (0.8.0 default) | 65 | 69 | 0.150 | 0.949 | 1505 |
  | Google Lens at 3000 px upload | 67 | 69 | 0.143 | 0.951 | 1607 |
  | PP-OCRv6_manga + Manatan merge (no regions) | 72 | 72 | 0.144 | 0.975 | 270 host |
  | meikiocr vertical rec on PP line crops | 53 | 64 | 0.148 | 0.921 | 216 host |
  | ML Kit Japanese | 21 | 31 | 0.314 | 0.850 | 229 |

  The bubble detector alone (region grouping) is worth +6 bubbles on Lens and +16 on PP lines; the
  0.8.0 furigana filter dropped thin kana columns next to kanji (あれ?, ウイルスを, うわー). Device
  stage times: regions 170–195 ms, PP det 82–146 ms, rec 425–650 ms. The FP16 exports broke on the
  Pad 7 (one blob for a whole page, rec 3.4 s) while the same files ran fine on the x86 host — the
  app downloads FP32. *Prepare OCR for all pages* with Manga OCR: 227 Berserk pages in < 105 s
  (~500 % CPU), then a tap on 頼 highlighted 頼ん and opened 頼む.
- Manga sound effects (2026-11-27, Xiaomi Pad 7 `c2bd6564`, `engine=local`, `SKIP_SFX=1 score.py`):
  on the 11 GT pages, noise blocks (matching no dialogue bubble) went 28 → 5. Exact 84/99, bubble CER
  0.044 and char recall 0.986 did not change. Every flagged block lay outside the bubble
  detector's regions and was kana-only (ドドドォン, ガタァアン, ボソ, single-kana fragments). The 5
  left are inside regions (わああああ, グオォオ, a split いけま/あ〜れ〜). Held-out check on 12 One
  Piece v100 pages (p020…p175, never used for tuning): 42 of 152 blocks flagged, 0 of them matching
  any block mokuro read (1,068 mokuro characters). Lettering checked by eye on Berserk p90 at tablet
  size and at S24 size (`wm size 1080x2340`, density 480): Paper patches vanish into white bubbles,
  vertical ー/…/small kana/`!!` set correctly, and taps open the word under the re-lettered glyph.
  Text sheet (Pad 7 portrait): the top-bar `Tт` button opens it half-way with the page visible
  above; switching Ink → Paper and size 120 → 100 % redrew the page under the sheet at once, Back
  closed only the sheet, and *Edit boxes* entered box editing and closed it.
- Manga page filter and AI upscaling (2026-11-16, `tools/manga-eval/enhance_bench.py`, Xiaomi Pad 7
  `c2bd6564` via `/manga_enhance`). Quality: the 11 eval pages shrunk 2× (box), blurred (σ 0.6) and
  saved as JPEG q80, then scaled back to full size on the device and compared with the original
  (luma; edge sharpness = mean Sobel gradient on the original's strongest 10 % edges, output ÷
  original). Tone filters (*soft/crisp/strong*) change paper/ink levels on purpose, which PSNR/SSIM
  count as error:

  | Method | PSNR (dB) | SSIM | Edge sharpness |
  | --- | --- | --- | --- |
  | bilinear (what the reader drew before) | 18.06 | 0.712 | 0.355 |
  | Lanczos-3, anti-ringing | 18.85 | 0.745 | 0.429 |
  | Lanczos + CAS 0.6, sharpen before resize | 19.59 | 0.772 | 0.507 |
  | Lanczos + CAS 0.6, sharpen after resize | 19.28 | 0.761 | 0.471 |
  | *Soft* | 19.51 | 0.771 | 0.495 |
  | *Crisp* | 19.64 | 0.781 | 0.524 |
  | *Strong* | 19.31 | 0.780 | 0.557 |
  | Lanczos + CAS + AI (Anime4K Restore-M + x2-M) | 20.92 | 0.816 | 0.694 |
  | **Crisp + AI** (default) | 20.79 | **0.819** | **0.710** |

  The AI rows are with the 0.9.1 halo fix. 0.9.0 drew thin white rims beside dark lines on real
  pages (a Black Jack close-up at phone size; the averaged scores didn't show it): Lanczos only
  clamped ringing when growing, and the AI page is shrunk to the screen, plus the CNN itself
  overshoots. Now the resampler clamps in both directions and no AI pixel may be brighter than its
  2×2 source pixels. A two-sided AI clamp also removed the rims but cost SSIM 0.820 → 0.805 and edge
  sharpness 0.73 → 0.64 (deblurred lines are rightly darker than the blurred source); the one-sided
  clamp keeps 0.819 / 0.71.

  Host-only (numpy, same weights): Anime4K x2 alone S/M/L/VL 19.80/19.77/19.84/19.90 dB, SSIM
  0.778–0.788 (the bigger nets barely help); *Restore-M + x2-VL* 20.95 / 0.815 — M is kept, half the
  cost. Speed (median ms of 3, after warm-up; target = the page fit in a portrait slot):

  | Page | Slot | bilinear | Soft | Crisp | Strong | Crisp + AI |
  | --- | --- | --- | --- | --- | --- | --- |
  | Berserk 844×1200, mono | Pad 7 2136×3037 | 22 | 152 | 155 | 153 | 827 |
  | Berserk 844×1200, mono | S24 1080×1536 | 8 | 91 | 85 | 85 | 712 |
  | One Piece 1370×2160, colour | Pad 7 2030×3200 | 22 | 753 | 753 | 745 | 3542 |
  | One Piece 1370×2160, colour | S24 1080×1703 | 10 | 371 | 380 | 373 | 376 (no AI: shrinks) |

  Before tuning, *Crisp* took 550 ms (mono) / 2100 ms (colour): float CAS with a division per sample,
  clamped kernel indices per tap and 4 threads; integer CAS, precomputed indices, all cores and
  sharpening on the smaller of the two images brought it to 150 / 690 ms. The AI step runs in
  256 px tiles (16 px halo): a whole 1370×2160 page in one ONNX run used several GB and was killed
  on the 13 GB host. In the reader the next pages are prepared ahead (+1, +2, −1; a page turn cancels
  the rest): after the first page every turn showed the finished AI page at once (one AI run per
  turn in the background, logcat `DSM-Enhance`). The cache keys on sampled pixels, not the Bitmap —
  the reader and the prefetcher decoded the same page twice and never shared a cached result.

## Video player and subtitle sync (Xiaomi Pad 7, 2026-11-28)

Test media: *Mirai Sentai Timeranger* ep 20, 21 and 24 (640×480 H.264 + AAC 48 kHz `.mkv`, about
24 min each) with the broadcast's Japanese closed captions (`.srt`), from Google Drive.

| What | Result |
| --- | --- |
| Open → first frame (resume at 2:30) | ~0.4 s; `hwdec=mediacodec` |
| libass font setup at open | 1.1 s → 0.16 s (cached `fonts.conf`; libmpv needs `config=yes` to read it) |
| Process CPU while playing (`top`, of 800 %) | 80 % → ~55 % once per-frame positions stopped recomposing the UI (main thread 28 % → 11 %) |
| Speech detection for sync, whole episode | MediaCodec AAC decode 120–163 s (software Codec2 component, one binder trip per frame) → headless mpv 2.3 s decode, 2.5 s with the VAD |
| *Sync to audio* in the app, ep 24 | 3.1 s; offset −46.120 s (host ground truth: −46.1 s) |
| Sentence clip for a card (2.4 s of audio) | 622 ms (MediaCodec) |
| *+ Anki* from a subtitle word to a note in AnkiDroid | 4.5 s, including word audio; fields verified with `/anki_notes` |
| Drive import of 2 episodes (616 MB) through the Drive app picker | ~1 min, subtitles paired |

Sync accuracy, host evaluation (`tools/sub-sync-eval`, ep 24): median / p90 start error in
seconds against hand-checked ground truth.

| Case | DSM | alass | ffsubsync |
| --- | --- | --- | --- |
| Real captions | 0.02 / 0.02 | 0.74 / 11.5 | 0.36 / 0.36 |
| −83 s shift | 0.02 | 19.5 | 139.7 |
| PAL speed-up | 0.03 | 0.74 / 11.5 | 106.6 |
| +90 s gap | 0.12 | 0.85 / 11.5 | 118.6 |
| Broadcast, 3 offsets | 0.05 / 0.15 | 15.5 / 24.0 | 144.1 / 231.7 |
| 90 s cut | 0.01 / 0.15 | 4.7 / 80.1 | 60.6 / 151.2 |

Against 20 hand-checked speech onsets the median error is 0.32 s. That is how far the captions
themselves lead the speech, which no shift can remove.

## One-tap dictionaries, Supaidex and descriptions (Xiaomi Pad 7 `c2bd6564`, 2026-12-15)

Installed the debug APK over the existing app (`adb install -r`, data preserved),
opened **Settings → Dictionaries** and validated the new entries on the tablet:

- **Supaidex row**: shown for Japanese with the full FOSS/AI-generated/learner
  description and `(~37 MB)`. Tapped **Install**: download from
  `https://wilsonnet.github.io/supaidex/supaidex-full.zip` (39,287,863 bytes) and import
  completed with logcat `DSM-Import: installed Supaidex: 437367 terms` (0 kanji).
  After import `/dicts` reports `Supaidex`, revision `2026.12.15.2`, `enabled: true`,
  `priority: 17` (above `JMnedict` at 18), `language: ja`; the UI shows
  `Imported "Supaidex" (437367 terms, 0 kanji)` and the row switches to **Installed**.
- **Lookup works**: `/lookup?word=柿` returns 12 terms; `/popup.html?word=柿` contains
  the Supaidex entry (definition 秋に赤く熟す甘い果実。木になる果物。), `/lookup_bench`
  warm tap total ≈143 ms (wordAt 79 ms, lookup 12 ms, popup HTML 34 ms) with 19 dicts
  installed; spot-checked 掲示, 猫 and 約束 popup HTML also contain Supaidex entries.
- **Descriptions**: all 45 descriptions rewritten user-first (what the dictionary gives
  you, then caveats) and capped at **2 lines with ellipsis** (`maxLines = 2`,
  `TextOverflow.Ellipsis`) in both the empty-state card and *Add more dictionaries*;
  verified on the tablet at standard font after reinstall: Jitendex, Supaidex, JMdict,
  KANJIDIC, Kanjium, Pixiv Light and the rest render compact two-line rows, with key
  info and size visible; also checked English, German and French lists render (language
  switched back to `ja`). `RecommendedMatchTest` asserts no dictionary has a blank
  description (2 tests pass).
- Tablet left on the Dictionaries screen, unlocked: `stay_on_while_plugged_in=15`,
  `screen_off_timeout=2147483647` (user asked to keep it unlocked).

## Release v0.18.0 smoke test (Xiaomi Pad 7 `c2bd6564`, 2026-12-15)

Tag `v0.18.0` pushed; Release workflow success; GitHub release published with
`droid-sentence-miner-v0.18.0.apk` (214,832,064 bytes, `versionName=0.18.0`,
`versionCode=145`). Installed the release APK next to the dev build (accepted HyperOS
USB install prompt) and smoke-tested the fresh release app:

- First run shows the language screen and the new interactive Home setup guide (`0 / 4`);
  *Settings → Dictionaries* shows Supaidex in *Recommended dictionaries* with its 2-line
  description and **Install** button.
- Tapped **Install** on Supaidex: downloaded and imported 437,367 terms; row switched to
  **Installed** and the dictionary appeared in *Dictionaries installed*.
- *Home → Test OCR & lookup → Built-in sample*: ML Kit fallback read 46 words in 494 ms;
  downloaded meikiocr (31 MB), then the sample read 44 words in 320 ms with ONNX Runtime
  active under R8 (no crash). Tapped matched word 走れ → imperative lookup popup showed
  Supaidex definitions (足を速く動かして、前に進む。 / 車や電車が…), tags, examples,
  Close / + Anki / edit buttons.
- After the smoke test uninstalled **only** the release package
  (`pm uninstall io.github.wilsonnet.droidsentenceminer`); dev app
  (`io.github.wilsonnet.droidsentenceminer.debug`) remains installed with Supaidex
  (437,367 terms, enabled). Tablet left unlocked (`stay_on_while_plugged_in=15`,
  `screen_off_timeout=2147483647`).

## Ebook reader gestures (Xiaomi Pad 7 `c2bd6564`, WebView 159, 2026-12-17)

Books: 吾輩は猫である (296,309 characters, tategaki) and Alice's Adventures in Wonderland
(123,531, horizontal). Frame times are `requestAnimationFrame` deltas recorded over DevTools
(`localabstract:webview_devtools_remote_<pid>`) during `adb shell input swipe`.

- **Drag**: strip moved by `scrollLeft` — no frame over 40 ms during drags in either direction
  (120 Hz, 8–9 ms frames). The first attempt (a `transform` on `#book`) got no frame for ~18 s
  after the first move.
- **Turn decisions** (`input swipe`, page 3): 700 px in 300 ms → next page; 300 px in 700 ms →
  springs back; 100 px in 80 ms (flick) → next; reverse 700 px → previous; 700 px in 1200 ms →
  next; DOWN, 1 s hold, then drag → next page, no selection, no popup.
- **Edge**: pulling back on the first page moves the page 42 CSS px for a 600 px drag and springs
  back.
- **Pinch** (`/ebook?pinch=`): 27 → 34 (×1.25), 34 → 20 (×0.6), 20 → 26 (×1.3); after each
  relayout the saved character is on screen. Scroll mode: same, position kept.
- **Layout**: vertical relayout 187–192 ms with `column-wrap` vs 250–292 ms with the old stacked
  columns; open (`R.timings`): load 5,824 → 115 ms, index 67–75 ms, fonts 425–831 ms.
- Tap on a word still opens the lookup popup (先達, highlighted).

### Tap → popup (same day)

Stage times from temporary `SystemClock.uptimeMillis` logs (touch-up → JS bridge → word found →
popup lookup → popup HTML → popup `onPageFinished`), 吾輩は猫である at size 44, five taps each.
`/lookup_bench` on one tapped paragraph (242 characters, word まま): `wordAt` 709 ms warm; on 48
characters around the tap 208 ms, 32 characters 150 ms.

| Build | word found after touch-up | popup page loaded after touch-up |
| --- | --- | --- |
| Whole paragraph (before) | ~700 ms | ~1,000 ms (adb tap → popup text, ~1.1 s) |
| `TapWindow` (32 chars) + `wordAt` | 200–290 ms | 430–560 ms |
| + `wordAtTap` (stops at the tap) | 95–200 ms | 460–700 ms |
| + lookup from finger-down (100 ms press) | 11–29 ms | 300–610 ms (median ~340) |

What is left is the popup itself (window + composition 50–100 ms, HTML 40–210 ms, page load
60–240 ms), shared with the manga reader and the other popups.

## Videos on the computer (Xiaomi Pad 7 `c2bd6564` + Thorium on Linux, 2027-01-01)

Test files: 24-minute HEVC Main10 MKVs with Opus English (default) and Japanese tracks. The subtitle was synthetic: our own
Japanese sentences on the episode's real line times, shifted by +2.3 s.

| What | Result |
| --- | --- |
| Opening an episode / the 105-minute film | 0.28 s / 0.25 s, Japanese track picked |
| Playback | full speed, 0 dropped frames |
| Seek | 43–553 ms |
| One line's audio on the tablet / its picture (1920×1080) | 752 ms / 801 ms, for a line the video wasn't at |
| *Sync to audio* | offset −2.22 s found in 7.9 s (expected −2.3 s) |
| Layouts | tablet upright; 360 dp phone size upright and sideways |

Jimaku, with the user's key: the sheet was filled in with *Jujutsu Kaisen*, episode 1; the season has its own entry (*第2期*) to tap, which
listed 5 of 173 files. The Amazon file loaded 379 lines, and *Sync to audio* moved them by +0.10 s in 8.0 s.

A card for 崩れる, added with *+ Anki* to the *DSM* test deck (Anime Cards): in AnkiDroid after about 2.3 s, with word, pitch graph, reading,
glossary, sentence, word audio (local), the line's audio (`.m4a`) and the picture (`.jpg`) filled.
