"""Score synced subtitles against the ground truth.

    python score.py <work dir> [cases.tsv] [hand_gt.tsv]

For every case in <work dir>/cases.tsv and every method with an output (out/<case>.<method>.srt:
kotlin, alass, ffsubsync), prints the median / p90 absolute start error against gt.srt (all lines)
and the share of lines within 0.5 s; for the cases built from the real captions also against the
ASR onsets (asr_onsets.tsv, ~136 lines) and the hand-verified lines (data/gt_lines.tsv).
Outputs are matched to gt.srt by line text in order, so cases with removed lines score too.
"""

import difflib
import os
import re
import sys

import importlib.util

spec = importlib.util.spec_from_file_location("make_cases", os.path.join(os.path.dirname(os.path.abspath(__file__)), "make_cases.py"))
mc = importlib.util.module_from_spec(spec)
spec.loader.exec_module(mc)

METHODS = ["kotlin", "alass", "ffsubsync"]


def key(text):
    return re.sub(r"\s+", "", text)


def matched(out, gt):
    sm = difflib.SequenceMatcher(None, [key(c[2]) for c in out], [key(c[2]) for c in gt], autojunk=False)
    pairs = []
    for block in sm.get_matching_blocks():
        for k in range(block.size):
            pairs.append((block.a + k, block.b + k))
    return pairs


def stats(errors):
    if not errors:
        return "      -"
    e = sorted(abs(x) for x in errors)
    med = e[len(e) // 2]
    p90 = e[min(len(e) - 1, int(len(e) * 0.9))]
    within = sum(1 for x in e if x <= 0.5) / len(e)
    signed = sorted(errors)[len(errors) // 2]
    return f"{med:6.2f} {p90:7.2f} {within * 100:5.0f}% {signed:+6.2f}"


def main():
    work = sys.argv[1]
    cases = sys.argv[2] if len(sys.argv) > 2 else "cases.tsv"
    hand_path = sys.argv[3] if len(sys.argv) > 3 else os.path.join(os.path.dirname(os.path.abspath(__file__)), "data", "gt_lines.tsv")
    gt = mc.load_srt(os.path.join(work, "gt.srt"))
    onsets = {}
    asr_path = os.path.join(work, "asr_onsets.tsv")
    if os.path.exists(asr_path):
        for line in open(asr_path, encoding="utf-8"):
            f = line.rstrip("\n").split("\t")
            onsets[int(f[0])] = float(f[2])
    hand = {}
    if os.path.exists(hand_path):
        for line in open(hand_path, encoding="utf-8"):
            if line.startswith("#") or not line.strip():
                continue
            f = line.rstrip("\n").split("\t")
            hand[int(f[0])] = float(f[1])
    print(f"{'case':22s} {'method':10s} | vs gt.srt: |med|  p90 <=0.5s  bias | vs ASR onsets              | vs hand GT")
    for row in open(os.path.join(work, cases), encoding="utf-8"):
        if row.startswith("#") or not row.strip():
            continue
        name = row.split("\t")[0]
        for method in METHODS:
            path = os.path.join(work, "out", f"{name}.{method}.srt")
            if not os.path.exists(path):
                continue
            out = mc.load_srt(path)
            pairs = matched(out, gt)
            err_gt = [(out[a][0] - gt[b][0]) / 1000 for a, b in pairs]
            err_asr = [out[a][0] / 1000 - onsets[b] for a, b in pairs if b in onsets]
            err_hand = [out[a][0] / 1000 - hand[b] for a, b in pairs if b in hand]
            print(f"{name:22s} {method:10s} | {stats(err_gt)} | {stats(err_asr)} | {stats(err_hand)}")


if __name__ == "__main__":
    main()
