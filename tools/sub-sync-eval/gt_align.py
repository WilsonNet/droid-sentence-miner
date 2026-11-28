"""Match subtitle text to ASR word timestamps: per cue, the media time its first characters are spoken.

    python gt_align.py ep24.srt ep24_words.json > ep24_asr_onsets.tsv

Both texts are normalized (NFKC, katakana → hiragana, punctuation/spaces/labels dropped) and
aligned character by character with difflib over the whole episode, so a line's characters map
to ASR characters in order. A cue gets an onset only when one of its first three characters
matched and the match run is at least 3 characters long. Columns: cue index, cue start (s), ASR
onset (s), offset (s), cue text.
"""

import difflib
import json
import re
import sys
import unicodedata

LABEL = re.compile(r"^[(（\[][^()（）\[\]]{1,16}[)）\]]")
DROP = re.compile(r"[\s、。！？!?…・「」『』()（）<>＜＞≪≫♪♬～〜ー\-―.,:;\"'“”]")


def norm(text: str) -> str:
    text = unicodedata.normalize("NFKC", text)
    lines = []
    for line in text.split("\n"):
        line = line.strip()
        while LABEL.match(line):
            line = LABEL.sub("", line, count=1).strip()
        lines.append(line)
    text = "".join(lines)
    text = "".join(chr(ord(c) - 0x60) if "ァ" <= c <= "ヶ" else c for c in text)
    return DROP.sub("", text)


def load_srt(path: str):
    raw = open(path, encoding="utf-8-sig").read().replace("\r", "")
    cues = []
    for block in [b for b in raw.split("\n\n") if b.strip()]:
        lines = block.split("\n")
        for i, line in enumerate(lines):
            m = re.match(r"(\d+):(\d+):(\d+)[,.](\d+)\s*-->\s*(\d+):(\d+):(\d+)[,.](\d+)", line)
            if m:
                g = [int(x) for x in m.groups()]
                start = g[0] * 3600 + g[1] * 60 + g[2] + g[3] / 1000
                end = g[4] * 3600 + g[5] * 60 + g[6] + g[7] / 1000
                cues.append((start, end, "\n".join(lines[i + 1 :])))
                break
    return cues


def char_times(words):
    chars, times = [], []
    for w in words:
        text = norm(w["word"])
        if not text:
            continue
        start, end = w["start"], w["end"]
        # Whisper stretches a segment's first word over the preceding silence: assume <= 0.2 s/char.
        if end - start > 0.2 * len(text):
            start = end - 0.2 * len(text)
        step = (end - start) / len(text)
        for k, c in enumerate(text):
            chars.append(c)
            times.append((start + k * step, w["p"]))
    return "".join(chars), times


def main() -> None:
    cues = load_srt(sys.argv[1])
    words = json.load(open(sys.argv[2], encoding="utf-8"))
    asr, times = char_times(words)
    sub_chars, owner = [], []
    for i, (_, _, text) in enumerate(cues):
        t = norm(text)
        sub_chars.extend(t)
        owner.extend([i] * len(t))
    sub = "".join(sub_chars)
    matcher = difflib.SequenceMatcher(None, sub, asr, autojunk=False)
    mapped = {}
    for block in matcher.get_matching_blocks():
        if block.size < 3:
            continue
        for k in range(block.size):
            mapped[block.a + k] = block.b + k
    first_char = {}
    for pos, cue in enumerate(owner):
        first_char.setdefault(cue, pos)
    for i, (start, _, text) in enumerate(cues):
        if i not in first_char:
            continue
        first = first_char[i]
        hit = next((p for p in range(first, first + 3) if p < len(owner) and owner[p] == i and p in mapped), None)
        if hit is None:
            continue
        t, p = times[mapped[hit]]
        if p < 0.3:
            continue
        # Back off by the characters before the matched one (~0.12 s each).
        onset = t - 0.12 * (hit - first)
        print(f"{i}\t{start:.3f}\t{onset:.3f}\t{onset - start:.3f}\t{text.replace(chr(10), ' / ')}")


if __name__ == "__main__":
    main()
