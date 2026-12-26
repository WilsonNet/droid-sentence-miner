---
name: dsm-ocr-eval
description: Measure OCR accuracy of Droid Sentence Miner (meikiocr vs ML Kit, auto OCR line quality) with ground truth instead of eyeballing. Use when changing OCR engines, preprocessing, line tracking/consensus, or when a user reports wrong/broken text.
metadata:
  audience: developers
  project: droid-sentence-miner
---

# OCR evaluation

Scripts live in `tools/ocr-eval/`. Metric: character error rate (CER, edit distance /
ground-truth chars, punctuation and spaces ignored) and exact-line rate. Always compare engines
on the **same crops**.

## Data sets

1. **Unbiased (preferred)** — burn a real subtitle file onto real footage; ground truth is exact:
   ```bash
   yt-dlp --write-subs --sub-langs ja --sub-format vtt --skip-download -o subs URL
   yt-dlp -f "bv*[height<=1080][ext=mp4]" --download-sections "*0:10-4:10" -o clip.mp4 URL
   python3 tools/ocr-eval/burn_subs.py clip.mp4 subs.ja.vtt 10 out/   # bandsA (outlined), bandsB (boxed), gt.json
   ```
   Used: `gM7sP8vT40o` (manual JA subs).
2. **Real hardsubs** — `yt-dlp` a hardsub video (`MH6JpXmv4zI`, 2:30–6:30), `ffmpeg -vf fps=1`,
   crop the bottom 22 %, ground truth by hand. Subtitles may contain the creator's own typos
   (年李, すこい清掃か): ground truth is what is on screen. Hand GT for that exact extraction
   (`ffmpeg -i clip.mp4 -vf "fps=1,crop=iw:ih*0.22:0:ih*0.78" frames/f%03d.png`, 240 frames, 235
   with a subtitle, 121 distinct lines) is committed: `tools/ocr-eval/data/MH6JpXmv4zI_2m30_gt.json`
   (+ `_uncertain.json`: mostly a two-row caption's top row clipped by the band).

## Engines

```bash
# desktop reference (onnxruntime): models from huggingface rtr46/meiki.text.detect.v0 + meiki.txt.recognition.v0
python3 tools/ocr-eval/run_meiki.py MODELS out/bandsA meiki_A.json
# on device, through the debug API (meiki or mlkit); stop auto OCR first, it shares the engine
adb push out/bandsA/. /sdcard/Android/data/io.github.wilsonnet.droidsentenceminer.debug/files/omA/
python3 tools/ocr-eval/run_device.py omA out/bandsA dev_meiki_A.json meiki
python3 tools/ocr-eval/score.py out/gt.json desktop=meiki_A.json device=dev_meiki_A.json
```

`score.py` also reports multi-frame fusion (medoid / ROVER per on-screen line, frames named
`fNNN` consecutively).

## Speed (on the phone, never on the desktop)

`/ocr_bench` times each stage on device; `tools/ocr-eval/bench_device.py` alternates configs
with cool-downs (the S24+ throttles 135 → 186 ms within minutes of back-to-back runs, so
sequential A-then-B runs lie). Push sets to `files/bench/<set>/`; a 40-frame subset
(`h40` = every 6th hardsub frame) is enough for timing.

Galaxy S24+, 1920×238 bands, 4 threads (2026-10-24):

| Config | total | det prep | det run | rec run |
| --- | --- | --- | --- | --- |
| original 960×544 detector, heap input buffers | 135 ms | 11.4 | 100 | 21 |
| + reused direct input buffers | 129 ms | 7.3 | 98 | 21 |
| + detector cut 960×160 | 76 ms | 8.4 | 34 | 31* |
| + any-width recognizer | 67 ms | 8.5 | 34 | 22 |

\* mean over frames incl. 2-line ones; rows are separate alternating runs. Accuracy: bandsA/B
CER identical (0.24 / 0.16 %); hardsub (new GT) 2.62 → 2.68 % CER, 10 frames better / 10
worse — the same spread as the original on a 1-px-shifted or JPEG-q95 copy of the frame. Live
YouTube auto OCR (portrait player, area over the subtitle band, same 4 min twice, switched with
`/ocr_bench?variants=`): 214 → 80 ms per read (`/state.autoOcr.ocrMsAvg`), 111 lines / 102
exact both; line scoring = closest GT line per logged line.

Dead ends on S24+ (idle/YouTube): XNNPACK EP 2× slower (only Conv/MatMul, no GridSample); thread affinity to the big
cores, `allow_spinning=0` and 2/3/5/6/8 threads all slower (also with 4 busy loops pinned to the
big cores: 4 threads 232 ms, 6 → 266, 3 → 325, 2 → 357); NNAPI is deprecated and lacks
GridSample/TopK; Exynos 2400 NPU has no public path.

Xiaomi Pad 7 (`c2bd6564`, Snapdragon 7+ Gen 3, 4× Cortex-X4 + 3× A720 + 1× A520) while Nightshade
runs live in DroidDeck (`Nightshade.exe` ~75–82 % CPU, `surfaceflinger` ~36 %, `gamescope` ~18 %),
2272×427 dialogue crops (`l=0.17, t=0.70, r=0.88, b=0.90`, `detHeight=224`, 2026-10-25):

| Config | wall mean | wall p90 | det run | rec run | DSM CPU ms/ocr (`/proc/pid/stat`) |
| --- | --- | --- | --- | --- | --- |
| original 960×544 + 960×32, 4 threads, spin=1 | 196 ms | 225 ms | 137 ms | 51 ms | 768 CPU-ms |
| cuts, 4 threads, spin=1 | 122 ms | 150 ms | 67 ms | 47 ms | 493 CPU-ms |
| cuts, 3 threads, spin=1 | 114 ms | 137 ms | 66 ms | 42 ms | 376 CPU-ms |
| cuts, 2 threads, spin=1 | 125 ms | 171 ms | 75 ms | 44 ms | 293 CPU-ms |
| cuts, 4 threads, `allow_spinning=0` | 130 ms | 147 ms | 74 ms | 50 ms | 350 CPU-ms |
| cuts, 2 threads, `allow_spinning=0` | 152 ms | 186 ms | 94 ms | 51 ms | 296 CPU-ms |
| cuts, 1 thread, `allow_spinning=0` | 167 ms | 250 ms | 109 ms | 52 ms | 205 CPU-ms |

- **Live Auto OCR in Nightshade** (9-line scene replayed deterministically via Quicksave/Quickload,
  see `dsm-navigation`): original `t=4, spin=1` = **185 ms** (`ocrMsAvg`), cuts `t=4, spin=1` =
  **114 ms**, cuts `t=2, allow_spinning=0` = **116 ms** (all 9 lines logged in every run, 0 %
  Japanese character difference between original and cuts).
- **Live Auto OCR in YouTube app** (`MH6JpXmv4zI` fullscreen `3200×2136`, area `l=0.06, t=0.68, r=0.94, b=0.92` = `2816×513`, `detHeight=224`, 25 s active segment replayed from `2:42`, ~62 OCR runs = 2.5 OCRs/s because the video background moves behind hardsubs):

  | Config | Live `ocrMsAvg` | `ocrRuns` (25 s) | `lines` | Total DSM CPU (25 s) | Continuous CPU % | CPU ms/ocr |
  | --- | --- | --- | --- | --- | --- | --- |
  | original 960×544, 4 threads, `spin=1` | 159 ms | 62 | 12 | 43.34 s | 173.4 % | 699 CPU-ms |
  | cuts, 4 threads, `spin=1` | 93 ms | 61 | 10 | 27.73 s | 110.9 % | 455 CPU-ms |
  | **cuts, 3 threads, `allow_spinning=0` (default)** | **93 ms** | **63** | **12** | **19.61 s** | **78.4 %** | **311 CPU-ms** |
  | cuts, 2 threads, `allow_spinning=0` | 97 ms | 63 | 12 | 17.76 s | 71.0 % | 282 CPU-ms |

- **Static-screen CPU & GC churn fix** (`ScreenCaptureManager.pollRegionCrops`, `FrameSignature.of(image, region)`):
  throttling `ImageReader` acquisitions to `MIN_ACQUIRE_INTERVAL_MS = 100L`, computing
  `FrameSignature` directly on the `Image` RGBA `ByteBuffer` without allocating a `Bitmap`, and
  converting the full-screen screenshot `Bitmap` only on `Event.Started` reduced DSM's idle CPU on a
  static Nightshade dialogue line (under 60–144 Hz `gamescope`) from **26.5–44.4 % CPU** (~150 MB/s
  GC sawtooth) to **5.0 % CPU** (0 MB/s churn).

## Results so far (Galaxy S24+, 2026-10-18)

| Set | ML Kit CER / exact | meikiocr CER / exact |
| --- | --- | --- |
| Hardsub vlog, 229 frames (hand GT) | 9.6 % / 48 % | 2.9 % / 82 % (device 3.0 %) |
| Burned subs, bold outlined, 102 | 4.6 % / 60 % | 0.24 % / 97 % (device identical) |
| Burned subs, boxed, 102 | 0.65 % / 92 % | 0.16 % / 98 % (device identical) |

- The 320×192 detector is 3× faster than 960×544 but worse on busy frames (3.3 % vs 2.9 % CER) —
  kept the 960×544 with height cuts (`160..448`).
- Mixing ML Kit votes into the consensus did not help (its errors outnumber meiki's).
- `OcrTextFixes` (一 after kana → ー): hardsub set meiki 2.97 → 2.84 % CER, ML Kit 9.60 → 9.41 %.
- Live auto OCR, hardsub vlog, meiki: 84 lines, 0 dups, 69 exact, 1.9 % CER vs hand GT. Left:
  repeated digits merged by the recognizer's overlap NMS (4407 → 407), occasional trailing ー.
- Scoring a live auto-OCR run: dump `/lines`, match each line's text to the closest
  ground-truth line (`score.lev` on `score.norm` text); a best match worse than 50 % CER = junk,
  two lines matching the same GT line = duplicate.

## Manga (`.cbz` reader) OCR

`tools/manga-eval/` scores whole manga pages per speech bubble against `data/gt.json` (99
hand-checked bubbles, One Piece v99 + Berserk v1; SFX excluded). The page images are not in the
repo: One Piece pages from the user's `~/ajatt/mokuro/one-piece/one-piece-99/` (042 064 086 103
150), Berserk pages 13 16 20 30 45 80 from the cbz in the app's `files/manga/`
(`adb exec-out run-as … cat` it), named `opNNN.jpg` / `bkNNN.jpg`.

```bash
# host engines (uv venv: onnxruntime opencv-python-headless numpy pyclipper pillow meikiocr)
python -I tools/manga-eval/run_ppmanga.py PP_DIR out/pp.json pages/*.jpg        # PP-OCRv6_manga lines (+glyphs)
python -I tools/manga-eval/run_bubbles.py det_s_int8.onnx out/regions.json pages/*.jpg
python -I tools/manga-eval/group_regions.py out/pp.json out/regions.json out/pp_reg.json   # app's grouping prototype
~/.local/share/pipx/venvs/mokuro/bin/python -I tools/manga-eval/run_mangaocr_regions.py out/regions.json pages out/mocr.json
mokuro --disable_confirmation=True pages                                         # desktop reference -> pages.mokuro
# device: pages into the app (run-as cp to files/manga-eval/), adb forward tcp:9099, then
python -I tools/manga-eval/run_device.py local out/dev_local.json "" op042 op064 … bk080   # engine=local|lens|lensreg|mlkit
MISSES=1 python -I tools/manga-eval/score.py tools/manga-eval/data/gt.json pages.mokuro out/dev_local.json
SKIP_SFX=1 python -I tools/manga-eval/score.py tools/manga-eval/data/gt.json out/dev_local.json   # as the reader shows it (sfx blocks hidden)
```

Sound effects (2026-11-27): `sfx` flags cut noise blocks 28 → 5 with exact/CER unchanged; held-out
check = 12 One Piece v100 pages scored against `one-piece-100.mokuro` (flagged blocks that match a
mokuro block = false positives; 0 of 42).

Results (2026-11-16, numbers in `docs/validation.md`): mokuro 89/99 exact, manga-ocr on bubble
regions 88, PP-OCRv6_manga + regions 88 host / 84 on the Pad 7 (~0.7 s/page), Lens + regions 71,
Lens + Manatan merge 65, meikiocr vertical rec 53, ML Kit 21. The GT was bootstrapped from mokuro's
output and corrected by eye, so mokuro's 89 is slightly flattered.

### Page filter / AI upscaling (display, not OCR)

```bash
# same pages in files/manga-eval/; quality = shrink 2x + blur + JPEG on the host, restore on device
python tools/manga-eval/enhance_bench.py quality PAGES_DIR OUT_DIR op042 … bk080   # PSNR/SSIM/edge per method
python tools/manga-eval/enhance_bench.py speed PAGES_DIR OUT_DIR bk013 op042 …     # ms at Pad 7 / S24 slot sizes
# Anime4K weights: shaders from github.com/bloc97/Anime4K (MIT) → text → ONNX (needs a venv with onnx)
python tools/manga-eval/anime4k_convert.py convert Anime4K_Upscale_CNN_x2_M.glsl x2_M.txt
venv/bin/python tools/manga-eval/anime4k_onnx.py app/src/main/assets/anime4k/restore_x2_M.onnx restore_M.txt x2_M.txt
venv/bin/python tools/manga-eval/anime4k_onnx.py --check OUT.onnx crop.png restore_M.txt x2_M.txt  # vs numpy
```

The scripts need numpy/Pillow/scipy from the user site (run without `-I`). Never run an ONNX
upscaler on a whole page on the host: intermediates for 1370×2160 took several GB and the
OOM killer took the terminal down — tile it (256 px + 16 px halo, as `PageUpscaler` does).
Results in `docs/validation.md`: Crisp + AI SSIM 0.820 vs bilinear 0.712, edge sharpness 2.06×;
Crisp 0.15 s / AI 0.83 s per mono page on the Pad 7.

## Manhwa / webtoon OCR

Join screenshots of a free episode into one tall strip, import it as a `.cbz` (`/manga_volume?import=`),
decode each strip (`/manga_volume?id=&page=&out=`) and read it with
`/manga_ocr?file=&engine=reader&mode=mlkit|lens`; compare blocks with hand-typed bubbles. Grouping, not
recognition, is what goes wrong: Lens's boxes are tight (stacked bubbles 0.8–1.4 rows apart), PaddleOCR's
are tall (0.3 apart, rows inside a bubble overlap), hence `MangaOcrGrouping.ROW_GAP` and
`ROW_GAP_TALL_BOXES`. They apply to Korean only (`hasSquareLetters`): on the French Pepper&Carrot the same cap
split 5 Lens bubbles, because boxes of Latin capitals are short. Recheck a French comic after any change.

## Latin-script / English OCR

English (and any Latin-script module) is scored with case and punctuation, because a lookup
needs `it's` vs `its` and word boundaries (WER) matter as much as letters (CER).

```bash
# 1. Test set: caption sentences drawn over real footage in 4 game/subtitle styles, exact GT
yt-dlp -f "bv*[height<=720][ext=mp4]" --download-sections "*1:00-5:00" -o ted.mp4 "https://www.youtube.com/watch?v=arj7oStGLkU"
yt-dlp --skip-download --write-auto-subs --sub-langs en --sub-format json3 -o ted "https://www.youtube.com/watch?v=arj7oStGLkU"
python3 tools/ocr-eval/gen_latin_set.py ted.mp4 ted.en.json3 en_set 80     # en_set/img/*.png + gt.json
# 2. Desktop PaddleOCR (venv: onnxruntime opencv-python-headless pyclipper pyyaml numpy)
python3 tools/ocr-eval/run_paddle.py PP-OCRv5_mobile_det_onnx PP-OCRv6_small_rec_onnx en_set/img out/paddle.json
# 3. Device, through the app's pipeline (Android 16: copy into files/ with run-as, see dsm-language)
curl -s "localhost:9099/language?set=en"
python3 tools/ocr-eval/run_device.py /data/user/0/io.github.wilsonnet.droidsentenceminer.debug/files/en_set en_set/img out/mlkit.json mlkit
python3 tools/ocr-eval/run_device.py /data/user/0/io.github.wilsonnet.droidsentenceminer.debug/files/en_set en_set/img out/paddle_dev.json paddle
python3 tools/ocr-eval/score_latin.py en_set/gt.json mlkit=out/mlkit.json paddle=out/paddle_dev.json
```

Model dirs are `PaddlePaddle/<name>_onnx` Hugging Face repos (`inference.onnx` + `inference.yml`).
Results (Xiaomi Pad 7, 80 frames, 2026-11-08): ML Kit 6.0 % CER / 12.2 % WER / 61 % exact /
420 ms; English pack (PP-OCRv5 det + PP-OCRv6 small rec) 3.7 % / 3.5 % / 86 % / 165 ms.
Desktop: v6 small 5.5/4.5, en_PP-OCRv5 4.6/4.6, v6 tiny 5.7/7.9, v5 det + v6 small rec 4.5/4.4
(most residual errors: slide text behind the caption). The GT uses auto captions, so sentences
are lower-case run-ons; that's fine for OCR scoring. For a live check, run auto OCR over the same
TED video with its manual English captions and compare `/lines` to `yt-dlp --write-subs` output
(20/20 exact with the caption area drawn tightly).

