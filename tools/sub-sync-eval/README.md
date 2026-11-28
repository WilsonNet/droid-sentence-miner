# Subtitle sync evaluation

Host harness that scores the app's subtitle sync engine (`video/sync/`, `SubtitleSync`) against
ground truth and against [alass](https://github.com/kaegi/alass) 2.0.0 and
[ffsubsync](https://github.com/smacke/ffsubsync) 0.5.1. Nothing here runs in CI: the Kotlin
side is `SubSyncEvalTest`, which skips unless `DSM_SYNC_DIR` is set.

## Test media

Episode 24 of a tokusatsu series (24:07, AAC 48 kHz stereo) with the TV broadcast's closed
captions (`.srt`, 241 lines: half-width-kana speaker labels, `<…>` narration, `♬～` music lines,
BGM under most dialogue). The captions run to 24:50: they are 46.1 s late against this rip, a
**constant** offset (see below) — not the CM-break case one would expect. The media is the user's
and is not committed; ask for episodes 20–51 to extend the set.

## Ground truth

1. `asr_words.py` — faster-whisper `medium` word timestamps for the episode (~8 min on 12 CPU
   threads). `gt_align.py` aligns the caption text to the ASR text character by character
   (difflib over the whole episode, labels/punctuation dropped, katakana folded) and gives 136
   lines a spoken onset → `data/ep24_asr_onsets.tsv`. Median (onset − caption start) = −46.13 s,
   flat across the whole episode (no CM-length jumps), so the captions' true offset is −46.1 s and
   `gt.srt` = captions − 46.1 s.
2. **Hand ground truth** (`data/gt_lines.tsv`, 20 lines from 0:10 to 21:13): `gt_inspect.py`
   draws 3 s spectrograms around lines that start after a pause, with Silero's probability, the
   band energy and the ASR onset; the onset was read off the picture (first voiced harmonics /
   affricate burst, ±30 ms). Lines whose onset was ambiguous (whispered inner voice, a breath or SFX
   before the line, two speakers in one cue) were skipped. ASR onsets are within ±0.15 s of the
   hand ones except two at ±0.22 s (one more line, 1.2 s off where ASR skipped a shout, was left out as ambiguous). Per-line caption
   lead varies −0.7…+1.3 s around the constant offset, so even a perfect constant shift scores
   ~0.3 s median against speech onsets.

## Cases (`make_cases.py`)

From `gt.srt`: constant shifts (+7.3 s, −83.2 s), a PAL speed-up (×23.976/25 + 2 s), a 90 s gap
inserted at 7:00 (`gap90`), a broadcast-like file (+30 s, +90 s at 7:00, +60 s at 15:00), and 90 s
of video the subtitles lack at 11:00 (`cut90`, lines inside removed). Every case also runs in
reference mode against `asr_ref.srt` (ASR words grouped into 252 lines: correctly timed, different
line breaks, like another language's track). Plus the real captions, also with Silero VAD output as
the speech signal (`silero_probs.py`).

```bash
W=/path/to/work; mkdir -p $W
ffmpeg -i ep24.mkv -vn -ac 1 -ar 16000 -f s16le $W/audio.pcm
python asr_words.py $W/audio.pcm $W/words.json medium
python gt_align.py ep24.srt $W/words.json > $W/asr_onsets.tsv
python silero_probs.py $W/audio.pcm silero_vad_16k_op15.onnx $W/silero.f32
python make_cases.py $W ep24.srt $W/words.json -46.1
DSM_SYNC_DIR=$W ./gradlew :app:testDebugUnitTest --tests '*SubSyncEvalTest*'   # writes $W/out/*.kotlin.srt
./run_baselines.sh $W alass-linux64 venv/bin/ffsubsync
python score.py $W
```

`DSM_SYNC_CASES=other.tsv` runs another case list; a 6th column passes options
(`penalty=8,cheap=0.6,head=2000,refine=300,contrast=0.15,splits=1,gap=2000`) — that is how the
defaults below were tuned (`tune*.tsv`, 10–24 configurations × 9–11 cases).

## Results (defaults, host JVM, 2026-11-28)

Median / p90 absolute start error in seconds against `gt.srt` (sync error), and median against
the 20 hand-checked speech onsets.

| case | ours | alass | ffsubsync |
| --- | --- | --- | --- |
| real captions (audio) | **0.02 / 0.02**, hand 0.32 | 0.74 / 11.5, hand 0.98 | 0.36 / 0.36, hand 0.39 |
| −83.2 s shift | **0.02 / 0.02** | 19.5 / 34.5 | 139.7 / 140.3 |
| PAL speed-up | **0.03 / 0.03** (ratio 1.04271 found) | 0.74 / 11.5 | 106.6 / 154.4 |
| +90 s gap | **0.12 / 0.12** (split at the right line) | 0.85 / 11.5 | 118.6 / 119.2 |
| broadcast (3 offsets) | **0.05 / 0.15** | 15.5 / 24.0 | 144.1 / 231.7 |
| 90 s cut | **0.01 / 0.15** | 4.7 / 80.1 | 60.6 / 151.2 |
| reference: real | **0.02 / 0.02** | 0.52 / 0.52 | 0.40 / 0.40 |
| reference: broadcast | **0.08 / 0.17** | 0.42 / 0.59 | 89.1 / 148.6 |
| reference: 90 s cut | **0.24 / 0.55** | 0.46 / 0.75 | 0.75 / 91.3 |

alass splits the real (constant-offset) captions into four blocks −37.6 / −43.4 / −57.4 /
−46.8 s, 11 s off for a third of the lines; ffsubsync never splits and lands 0.36 s early.

Runtime per episode on the desktop: VAD 0.33–0.45 s for 24 min of 16 kHz PCM, sync 60–130 ms
(first run ~1 s with JIT warm-up). alass 0.4–0.5 s and ffsubsync 2.6 s per audio case, both
excluding their own audio decode.

## What the measurements decided

- **VAD: pure Kotlin `ModulationVad`, not Silero.** Plain speech-band energy is useless under BGM
  (frame AUC 0.62 vs Silero). Syllabic modulation of 5 band energies reaches AUC 0.84 vs Silero /
  0.77 vs ASR (Silero vs ASR: 0.80), and synced the real captions closer to the truth (0.02 s vs
  0.10 s with Silero probabilities). Silero costs 3.4 s single-thread on the desktop (16 batched
  streams; 6.9 s unbatched) plus ONNX + a 1.2 MB model (> the 1 MB asset limit, so a download).
  Silero's sharp onsets do pay off in per-line snapping (below).
- **Match only the first 2 s of each line** (`spanHeadMs`). Captions linger after the speech;
  matching whole spans pulled every method 0.4–0.6 s early (that is ffsubsync's 0.36 s).
- **Split penalty 8 s of matched speech, 0.6× at pauses ≥ 5 s.** 1.5–4 s produced spurious far
  splits (an ED block jumping +80 s); 12 was as good as 8.
- **Global stage at 25 Hz** (4× decimated) — 16× less FFT work, no accuracy change; the DP refines
  to 10 ms. Monotone constraint (a block may not start before the previous one ends) is what keeps
  short blocks from jumping.
- **Per-line onset snapping (`refineRadiusMs`) is off by default.** With Silero's signal it brings
  the hand-GT median from 0.33 to 0.07 s; with `ModulationVad` (smeared over 250–500 ms) only to
  0.24 s while moving 10 % of lines off the true offset. A sharp onset signal is future work.
- **Confidence** is the global correlation's peak-to-sidelobe ratio: high for one offset
  (0.47–0.67 audio, 0.76–1.0 reference), low (0–0.2) for correct multi-offset results, whose
  peaks split the correlation. Treat it as "how clear is one global offset".
- Reference mode can't place lines where the reference has none (the ASR reference lacks the
  cold open, so lines 0–22 got −41.9 instead of −46.1 s).
