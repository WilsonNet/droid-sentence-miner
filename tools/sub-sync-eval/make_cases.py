"""Build the evaluation set: the real broadcast-caption case plus synthetic ones made from the
ground-truth-synced subtitle (tools/sub-sync-eval/README.md).

    python make_cases.py <work dir> <episode.srt> <words.json> <offset_s>

Writes into <work dir>: gt.srt (the episode's captions moved by the measured constant offset),
asr_ref.srt (ASR words grouped into lines: a correctly timed reference with different line
breaks, like another language's track), the perturbed inputs in cases/, and cases.tsv for
SubSyncEvalTest / run_baselines.sh. Each case's expected output is gt.srt.
"""

import json
import os
import re
import sys

FILM = 24000 / 1001


def load_srt(path):
    raw = open(path, encoding="utf-8-sig").read().replace("\r", "")
    cues = []
    for block in [b for b in raw.split("\n\n") if b.strip()]:
        lines = block.split("\n")
        for i, line in enumerate(lines):
            m = re.match(r"(\d+):(\d+):(\d+)[,.](\d+)\s*-->\s*(\d+):(\d+):(\d+)[,.](\d+)", line)
            if m:
                g = [int(x) for x in m.groups()]
                start = ((g[0] * 60 + g[1]) * 60 + g[2]) * 1000 + g[3]
                end = ((g[4] * 60 + g[5]) * 60 + g[6]) * 1000 + g[7]
                cues.append([start, end, "\n".join(lines[i + 1 :]).strip()])
                break
    return cues


def ts(ms):
    ms = max(0, int(round(ms)))
    return f"{ms // 3600000:02d}:{ms // 60000 % 60:02d}:{ms // 1000 % 60:02d},{ms % 1000:03d}"


def write_srt(path, cues):
    with open(path, "w", encoding="utf-8") as f:
        for i, (s, e, t) in enumerate(cues):
            f.write(f"{i + 1}\n{ts(s)} --> {ts(e)}\n{t}\n\n")


def shift_from(cues, index, delta):
    return [[s + delta, e + delta, t] if i >= index else [s, e, t] for i, (s, e, t) in enumerate(cues)]


def pause_after(cues, near_ms, min_gap=2500):
    """Index of the first cue after a pause >= min_gap closest to near_ms."""
    best = None
    for i in range(1, len(cues)):
        if cues[i][0] - cues[i - 1][1] >= min_gap and (best is None or abs(cues[i][0] - near_ms) < abs(cues[best][0] - near_ms)):
            best = i
    return best


def main():
    work, srt, words_path, offset_s = sys.argv[1], sys.argv[2], sys.argv[3], float(sys.argv[4])
    os.makedirs(os.path.join(work, "cases"), exist_ok=True)
    orig = load_srt(srt)
    gt = [[s + offset_s * 1000, e + offset_s * 1000, t] for s, e, t in orig]
    write_srt(os.path.join(work, "gt.srt"), gt)

    words = [w for w in json.load(open(words_path, encoding="utf-8")) if w["p"] >= 0.3]
    ref, cur = [], None
    for w in words:
        s, e = w["start"] * 1000, w["end"] * 1000
        if e - s > 1500:
            s = e - 400
        if cur and s - cur[1] < 500 and e - cur[0] < 6000:
            cur[1], cur[2] = e, cur[2] + w["word"]
        else:
            if cur:
                ref.append(cur)
            cur = [s, e, w["word"]]
    if cur:
        ref.append(cur)
    write_srt(os.path.join(work, "asr_ref.srt"), ref)

    k1 = pause_after(gt, 7 * 60_000)
    k2 = pause_after(gt, 15 * 60_000)
    k_cut = pause_after(gt, 11 * 60_000)
    cut_start = gt[k_cut][0]
    cut = [c for c in gt if c[0] < cut_start - 1000 or c[0] >= cut_start + 90_000]
    cut = [[s - 90_000, e - 90_000, t] if s >= cut_start else [s, e, t] for s, e, t in cut]
    synthetic = {
        "const_plus7": [[s + 7300, e + 7300, t] for s, e, t in gt],
        "const_minus83": [[s - 83200, e - 83200, t] for s, e, t in gt],
        "fps_pal": [[s * FILM / 25 + 2000, e * FILM / 25 + 2000, t] for s, e, t in gt],
        "gap90": shift_from(gt, k1, 90_000),
        "broadcast": [[s + 30_000, e + 30_000, t] for s, e, t in shift_from(shift_from(gt, k1, 90_000), k2, 60_000)],
        "cut90": cut,
    }
    rows = [
        "# name\tinput\tmode\textra\toutput\toptions",
        f"real\t{srt}\taudio\t-\t{work}/out/real.kotlin.srt\t",
        f"real_silero\t{srt}\taudio\t{work}/silero.f32\t{work}/out/real_silero.kotlin.srt\t",
        f"real_ref_asr\t{srt}\tref\t{work}/asr_ref.srt\t{work}/out/real_ref_asr.kotlin.srt\t",
    ]
    for name, cues in synthetic.items():
        path = os.path.join(work, "cases", f"{name}.srt")
        write_srt(path, cues)
        rows.append(f"{name}\t{path}\taudio\t-\t{work}/out/{name}.kotlin.srt\t")
        rows.append(f"{name}_ref_asr\t{path}\tref\t{work}/asr_ref.srt\t{work}/out/{name}_ref_asr.kotlin.srt\t")
    os.makedirs(os.path.join(work, "out"), exist_ok=True)
    with open(os.path.join(work, "cases.tsv"), "w", encoding="utf-8") as f:
        f.write("\n".join(rows) + "\n")
    print(f"gt offset {offset_s} s; gap90 at cue {k1}, broadcast gaps at {k1} and {k2}, cut90 at cue {k_cut}; {len(ref)} reference lines")


if __name__ == "__main__":
    main()
