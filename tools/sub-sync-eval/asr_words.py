"""Transcribe a 16 kHz mono s16le PCM file with faster-whisper and dump word timestamps as JSON.

Used only to build ground truth for subtitle sync (tools/sub-sync-eval/README.md): ASR word
onsets are matched to subtitle text by gt_build.py. Usage:

    python asr_words.py ep24.pcm words.json [model]
"""

import json
import sys

import numpy as np
from faster_whisper import WhisperModel


def main() -> None:
    pcm_path, out_path = sys.argv[1], sys.argv[2]
    model_name = sys.argv[3] if len(sys.argv) > 3 else "small"
    audio = np.fromfile(pcm_path, dtype="<i2").astype(np.float32) / 32768.0
    model = WhisperModel(model_name, device="cpu", compute_type="int8", cpu_threads=12)
    segments, _ = model.transcribe(
        audio,
        language="ja",
        word_timestamps=True,
        vad_filter=False,
        condition_on_previous_text=False,
        beam_size=5,
    )
    words = []
    for seg in segments:
        for w in seg.words or []:
            words.append({"start": round(w.start, 3), "end": round(w.end, 3), "word": w.word, "p": round(w.probability, 3)})
        print(f"{seg.start:8.2f} {seg.text}", flush=True)
    with open(out_path, "w", encoding="utf-8") as f:
        json.dump(words, f, ensure_ascii=False)


if __name__ == "__main__":
    main()
