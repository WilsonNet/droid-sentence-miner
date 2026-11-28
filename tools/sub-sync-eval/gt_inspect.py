"""Render spectrogram panels around candidate line onsets for hand verification.

    python gt_inspect.py <audio.pcm> <silero.f32> <asr_onsets.tsv> <out dir> [count] [cue,cue,...]

Picks lines spread over the episode that start after a pause (Silero < 0.25 for the 0.7 s before
the ASR onset), and draws for each a 3 s spectrogram (0–4 kHz) with the speech-band energy,
Silero's probability and the ASR onset (dashed). The onset is then read off the picture: the
first frame where voiced energy (harmonics) starts — see README.md, "Hand ground truth".
"""

import os
import sys

import matplotlib

matplotlib.use("Agg")
import matplotlib.pyplot as plt
import numpy as np

RATE = 16000


def main():
    pcm, silero, onsets_path, out = sys.argv[1:5]
    count = int(sys.argv[5]) if len(sys.argv) > 5 else 24
    x = np.fromfile(pcm, dtype="<i2").astype(np.float32) / 32768
    sil = np.fromfile(silero, dtype="<f4")
    rows = [line.rstrip("\n").split("\t") for line in open(onsets_path, encoding="utf-8")]
    cands = []
    for r in rows:
        i, onset = int(r[0]), float(r[2])
        a, b = int((onset - 0.8) * 100), int((onset - 0.1) * 100)
        if a > 0 and sil[a:b].mean() < 0.25:
            cands.append((i, onset, r[4]))
    step = max(1, len(cands) // count)
    picked = cands[::step][:count]
    if len(sys.argv) > 6:
        wanted = {int(c) for c in sys.argv[6].split(",")}
        picked = [(int(r[0]), float(r[2]), r[4]) for r in rows if int(r[0]) in wanted]
    os.makedirs(out, exist_ok=True)
    for page in range(0, len(picked), 4):
        fig, axes = plt.subplots(4, 1, figsize=(14, 16))
        for ax, (i, onset, text) in zip(axes, picked[page : page + 4]):
            t0 = onset - 1.5
            seg = x[int(t0 * RATE) : int((t0 + 3) * RATE)]
            ax.specgram(seg, NFFT=512, Fs=RATE, noverlap=448, cmap="magma", vmin=-110, vmax=-30)
            ax.set_ylim(0, 4000)
            ax.axvline(1.5, color="cyan", ls="--", lw=1)
            frames = np.arange(int(t0 * 100), int((t0 + 3) * 100))
            ax.plot(frames / 100 - t0, sil[frames] * 3500, color="lime", lw=1.5)
            band = np.array([np.sqrt(np.mean(x[f * 160 : f * 160 + 160] ** 2)) for f in frames])
            ax.plot(frames / 100 - t0, 20 * np.log10(band + 1e-6) * 40 + 4000, color="white", lw=1)
            ax.set_xticks(np.arange(0, 3.01, 0.1))
            ax.set_xticklabels([f"{t0 + t:.1f}" if k % 5 == 0 else "" for k, t in enumerate(np.arange(0, 3.01, 0.1))])
            ax.grid(axis="x", color="gray", alpha=0.4)
            ax.set_title(f"cue {i}  ASR onset {onset:.2f}", fontsize=10)
        fig.tight_layout()
        fig.savefig(os.path.join(out, f"page{page // 4:02d}.png"), dpi=70)
        plt.close(fig)
    for i, onset, text in picked:
        print(f"{i}\t{onset:.2f}\t{text}")


if __name__ == "__main__":
    main()
