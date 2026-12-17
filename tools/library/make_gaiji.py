#!/usr/bin/env python3
"""Writes app/src/main/assets/library/jisx0213.tsv: JIS X 0213 plane-row-cell → Unicode.

Aozora Bunko marks characters outside JIS X 0208 as gaiji, e.g. ※（「てへん＋劣」、第3水準1-84-77）,
and its XHTML shows them as images with that text as alt. The converter (lang/ja/AozoraGaiji.kt)
turns them back into text with this table. Only cells that are not in JIS X 0208 are written
(levels 3 and 4); combining sequences are kept as written.

  python3 tools/library/make_gaiji.py
"""

from pathlib import Path

OUT = Path(__file__).resolve().parents[2] / "app" / "src" / "main" / "assets" / "library" / "jisx0213.tsv"


def char(plane, row, cell):
    if plane == 1:
        raw = bytes([0xA0 + row, 0xA0 + cell])
    else:
        raw = bytes([0x8F, 0xA0 + row, 0xA0 + cell])
    try:
        text = raw.decode("euc_jis_2004")
    except UnicodeDecodeError:
        return None
    return text if text and text != "\ufffd" else None


def in_jis0208(text):
    # euc_jp also encodes JIS X 0212 (3 bytes after 0x8F); only 2-byte codes are JIS X 0208.
    try:
        raw = text.encode("euc_jp")
    except UnicodeEncodeError:
        return False
    return len(raw) == 2 and raw[0] != 0x8F


def main():
    lines = []
    for plane in (1, 2):
        for row in range(1, 95):
            for cell in range(1, 95):
                text = char(plane, row, cell)
                if text and not (plane == 1 and in_jis0208(text)):
                    lines.append(f"{plane}-{row}-{cell}\t{text}")
    OUT.parent.mkdir(parents=True, exist_ok=True)
    OUT.write_text("\n".join(lines) + "\n", encoding="utf-8")
    print(f"{len(lines)} cells → {OUT} ({OUT.stat().st_size // 1024} KB)")


if __name__ == "__main__":
    main()
