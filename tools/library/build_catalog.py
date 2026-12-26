#!/usr/bin/env python3
"""Builds the Public Library catalogs (app/src/main/assets/library/<lang>.json) from the hand-written seeds.

For every curated book of tools/library/seed/<lang>.json it
  1. resolves the book at its source (Aozora Bunko work id + XHTML URL from the official index,
     Project Gutenberg id with a downloadable EPUB through Gutendex, or a Wikisource page),
  2. downloads the text once into the cache folder,
  3. measures it: length, sentence length, vocabulary coverage (spaced languages: share of words
     among the 3,000 most common, from wordfreq) or kanji load (Japanese: kanji share, kanji
     beyond JLPT N3, old kana orthography from the index),
and writes the catalog the app bundles and the site serves.

  python3 build_catalog.py --lang ja --cache /tmp/library-cache [--kanji kanji.json]

Needs `pip install wordfreq` for spaced languages and, for Japanese, a kanji JSON with JLPT levels
(github.com/davidluzgouveia/kanji-data `kanji.json`). Never edit the generated catalogs by hand:
change the seed and rerun.
"""

import argparse
import csv
import hashlib
import html
import io
import json
import re
import sys
import time
import urllib.parse
import urllib.request
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
SEED_DIR = ROOT / "tools" / "library" / "seed"
OUT_DIR = ROOT / "app" / "src" / "main" / "assets" / "library"
UA = "DroidSentenceMiner-catalog/1.0 (+https://github.com/WilsonNet/droid-sentence-miner)"
AOZORA_INDEX = "https://www.aozora.gr.jp/index_pages/list_person_all_extended_utf8.zip"
CATALOG_VERSION = 1


def fetch(url, cache, name, binary=False, timeout=90):
    path = cache / name
    if not path.exists():
        req = urllib.request.Request(url, headers={"User-Agent": UA})
        for attempt in range(3):
            try:
                with urllib.request.urlopen(req, timeout=timeout) as r:
                    path.write_bytes(r.read())
                break
            except Exception as e:  # noqa: BLE001 - retry any network failure
                if attempt == 2:
                    raise
                print(f"  retry {url}: {e}", file=sys.stderr)
                time.sleep(3)
        time.sleep(0.5)
    data = path.read_bytes()
    return data if binary else data.decode("utf-8", errors="replace")


def digest(text):
    return hashlib.sha1(text.encode()).hexdigest()[:12]


def head_ok(url):
    req = urllib.request.Request(url, method="HEAD", headers={"User-Agent": UA})
    try:
        with urllib.request.urlopen(req, timeout=60) as r:
            return r.status == 200
    except Exception:  # noqa: BLE001
        return False


# ---------- Aozora Bunko ----------

def aozora_rows(cache):
    raw = fetch(AOZORA_INDEX, cache, "aozora-index.zip", binary=True)
    with zipfile.ZipFile(io.BytesIO(raw)) as z:
        name = next(n for n in z.namelist() if n.endswith(".csv"))
        text = z.read(name).decode("utf-8-sig")
    return list(csv.DictReader(io.StringIO(text)))


def resolve_aozora(book, author, rows):
    full = author.get("aozoraName", author["name"])
    want = book.get("sourceId")
    matches = [
        r for r in rows
        if r["役割フラグ"] == "著者" and r["作品著作権フラグ"] == "なし"
        and (r["作品ID"].lstrip("0") == str(want) if want else
             r["作品名"] == book["title"] and (r["姓"] + r["名"]) == full)
        and r["XHTML/HTMLファイルURL"]
    ]
    if not matches:
        return None
    # Prefer modern orthography when the same work exists twice.
    matches.sort(key=lambda r: (r["文字遣い種別"] != "新字新仮名", r["作品ID"]))
    r = matches[0]
    return {
        "sourceId": r["作品ID"].lstrip("0"),
        "url": r["XHTML/HTMLファイルURL"].replace("http://", "https://"),
        "card": r["図書カードURL"].replace("http://", "https://"),
        "orthography": r["文字遣い種別"],
        "aozoraTitle": r["作品名"],
    }


RUBY_RT = re.compile(r"<rp>.*?</rp>|<rt>.*?</rt>", re.S)
TAGS = re.compile(r"<[^>]+>")


def aozora_text(url, cache, work_id):
    raw = fetch(url, cache, f"aozora-{work_id}.html", binary=True)
    page = raw.decode("cp932", errors="replace")
    main = page.split('<div class="main_text">', 1)[-1].split('<div class="bibliographical_information">', 1)[0]
    main = RUBY_RT.sub("", main)
    return html.unescape(TAGS.sub("", main))


def measure_japanese(text, kanji_levels, orthography):
    body = re.sub(r"\s+", "", text)
    chars = len(body)
    kanji = [c for c in body if "\u4e00" <= c <= "\u9fff" or c == "々"]
    hard = [c for c in kanji if kanji_levels.get(c) not in (5, 4, 3)]
    sentences = [t for t in (re.sub(r"\s+", "", s) for s in re.split(r"[。！？!?\n]", text)) if len(t) > 1]
    return {
        "chars": chars,
        "kanjiShare": round(len(kanji) / max(chars, 1), 3),
        "hardKanjiShare": round(len(hard) / max(len(kanji), 1), 3),
        "sentenceLength": round(sum(map(len, sentences)) / max(len(sentences), 1), 1),
        "oldKana": "旧仮名" in orthography,
    }


# ---------- Project Gutenberg ----------

PG_CATALOG = "https://www.gutenberg.org/cache/epub/feeds/pg_catalog.csv.gz"


def gutenberg_rows(cache):
    import gzip
    raw = fetch(PG_CATALOG, cache, "pg_catalog.csv.gz", binary=True)
    text = gzip.decompress(raw).decode("utf-8")
    return {r["Text#"]: r for r in csv.DictReader(io.StringIO(text)) if r["Type"] == "Text"}


def norm(text):
    return re.sub(r"[^\w]+", " ", text.lower()).strip()


def resolve_gutenberg(book, author, lang, rows):
    want = book.get("sourceId")
    if want:
        candidates = [rows[want]] if want in rows else []
    else:
        title = norm(book.get("searchTitle", book["title"]))
        surname = norm(author["searchName"]).split(" ")[0]
        candidates = [
            r for r in rows.values()
            if lang in r["Language"].split("; ") and surname in norm(r["Authors"])
            and norm(r["Title"]).startswith(title)
        ]
        candidates.sort(key=lambda r: (norm(r["Title"]) != title, len(r["Title"]), int(r["Text#"])))
    for r in candidates:
        if lang not in r["Language"].split("; "):
            continue
        epub = f"https://www.gutenberg.org/ebooks/{r['Text#']}.epub3.images"
        if not head_ok(epub):
            continue
        return {"sourceId": r["Text#"], "gutenbergTitle": r["Title"].replace("\n", " "), "text": None, "epub": epub}
    return None


GUTENBERG_START = re.compile(r"\*\*\* ?START OF (THE|THIS) PROJECT GUTENBERG.*?\*\*\*", re.S | re.I)
GUTENBERG_END = re.compile(r"\*\*\* ?END OF (THE|THIS) PROJECT GUTENBERG", re.I)


def gutenberg_text(info, cache):
    gid = info["sourceId"]
    try:
        text = fetch(f"https://www.gutenberg.org/cache/epub/{gid}/pg{gid}.txt", cache, f"pg-{gid}.txt")
    except Exception:  # noqa: BLE001 - older books keep their text elsewhere
        text = fetch(f"https://www.gutenberg.org/ebooks/{gid}.txt.utf-8", cache, f"pg-{gid}.txt")
    start = GUTENBERG_START.search(text)
    end = GUTENBERG_END.search(text)
    return text[start.end() if start else 0: end.start() if end else len(text)]


# ---------- Wikisource ----------

def resolve_wikisource(book, lang):
    return {"sourceId": book["sourceId"]}


# Same rules as the app's Wikisource source (library/sources/Wikisource.kt, WikisourceHtml.kt).
WS_DROPPED = {"ws-noexport", "noprint", "headertemplate", "footertemplate", "mw-cite-backlink",
              "PageNumber", "pagenum", "reference", "toc", "licenseContainer", "licensetpl"}
# Korean pages end in a licence section; its box is dropped by class, its heading here.
WS_LICENCE = re.compile(r"<h2\b[^>]*>\s*(?:라이선스|저작권)\s*</h2>")
WS_OPEN = re.compile(r'<(div|span|sup|table|p|ul|ol|li)\b[^>]*\bclass="([^"]*)"[^>]*>')


def ws_drop(html):
    out, pos = [], 0
    while True:
        m = WS_OPEN.search(html, pos)
        while m and not (set(m.group(2).split()) & WS_DROPPED):
            m = WS_OPEN.search(html, m.end())
        if not m:
            out.append(html[pos:])
            return "".join(out)
        out.append(html[pos:m.start()])
        depth, end = 1, len(html)
        for t in re.finditer(r"<(/?)%s\b[^>]*?(/?)>" % m.group(1), html[m.end():]):
            depth += -1 if t.group(1) else (0 if t.group(2) else 1)
            if depth == 0:
                end = m.end() + t.end()
                break
        pos = end


def ws_text(page):
    page = re.sub(r"<(style|script)\b.*?</\1>", "", page, flags=re.S)
    return html.unescape(re.sub(r"<[^>]+>", " ", WS_LICENCE.sub("", ws_drop(page))))


def ws_subpages(html, page):
    prefix = page.replace(" ", "_") + "/"
    links = []
    for m in re.finditer(r'href="/wiki/([^"#?]+)"', html):
        t = urllib.parse.unquote(m.group(1))
        if t.startswith(prefix):
            t = t.replace("_", " ")
            if t not in links:
                links.append(t)
    whole = [t for t in links if t.rsplit("/", 1)[-1].lower() == "texte entier"]
    return whole[:1] or links


def ws_page(lang, title, cache):
    url = (f"https://{lang}.wikisource.org/w/api.php?action=parse&prop=text&format=json&formatversion=2"
           f"&redirects=1&disableeditsection=1&page={urllib.parse.quote(title)}")
    return json.loads(fetch(url, cache, f"wsp-{lang}-{digest(title)}.json"))["parse"]["text"]


def wikisource_text(info, lang, cache):
    main = ws_page(lang, info["sourceId"], cache)
    texts = []
    if len(ws_text(main).split()) >= 1000:
        texts.append(ws_text(main))
    for sub in ws_subpages(main, info["sourceId"])[:400]:
        html = ws_page(lang, sub, cache)
        deeper = ws_subpages(html, sub)
        if len(ws_text(html).split()) < 400 and deeper:
            texts += [ws_text(ws_page(lang, d, cache)) for d in deeper]
        else:
            texts.append(ws_text(html))
    return "\n".join(texts) or ws_text(main)


# ---------- spaced languages ----------

WORD = re.compile(r"[^\W\d_]+(?:['’][^\W\d_]+)?", re.U)


def is_common(word, lang, common):
    if lang == "ko":  # Particles and endings are glued on, and the list has stems: 학교에서 counts by 학교.
        return any(word[:end] in common for end in range(len(word), 1, -1)) or len(word) == 1 and word in common
    return word in common or word.split("'")[-1] in common or word.split("’")[-1] in common


def measure_spaced(text, lang, common):
    words = WORD.findall(text)
    lowered = [w.lower() for w in words]
    sentences = [s for s in re.split(r"[.!?…]+[\"'»”)]?\s", text) if WORD.search(s)]
    covered = sum(is_common(w, lang, common) for w in lowered)
    return {
        "words": len(words),
        "sentenceLength": round(len(words) / max(len(sentences), 1), 1),
        "coverage": round(covered / max(len(words), 1), 3),
    }


def suggest_level(lang, m):
    """A first guess from the numbers alone; the seed's level (reviewed by readers) wins."""
    if lang == "ko":  # No cuts yet: the report only shows the numbers.
        return None, None
    if lang == "ja":
        score = m["hardKanjiShare"] * 6 + m["kanjiShare"] * 6 + m["sentenceLength"] / 30
        score += 1.2 if m["oldKana"] else 0
        score += 0.6 if m["chars"] > 150_000 else (0.3 if m["chars"] > 40_000 else 0)
        cuts = [3.7, 4.2, 4.7, 5.3]
    else:
        score = (1 - m["coverage"]) * 20 + m["sentenceLength"] / 10
        score += 0.6 if m["words"] > 120_000 else (0.3 if m["words"] > 30_000 else 0)
        cuts = [4.2, 5.0, 5.8, 6.8]
    return 1 + sum(score > c for c in cuts), round(score, 2)


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--lang", required=True)
    ap.add_argument("--cache", required=True)
    ap.add_argument("--kanji")
    ap.add_argument("--report", action="store_true", help="print measured vs. seeded levels")
    args = ap.parse_args()
    cache = Path(args.cache)
    cache.mkdir(parents=True, exist_ok=True)
    seed = json.loads((SEED_DIR / f"{args.lang}.json").read_text(encoding="utf-8"))
    authors = {a["id"]: a for a in seed["authors"]}
    rows = aozora_rows(cache) if args.lang == "ja" else None
    pg_rows = gutenberg_rows(cache) if args.lang != "ja" else None
    kanji_levels = {}
    if args.lang == "ja":
        kanji_levels = {k: v.get("jlpt_new") for k, v in json.loads(Path(args.kanji).read_text()).items()}
    common = set()
    if args.lang != "ja":
        from wordfreq import top_n_list
        common = set(top_n_list(args.lang, 3000))

    books, missing = [], []
    for book in seed["books"]:
        author = authors[book["author"]]
        source = book.get("source", "aozora" if args.lang == "ja" else "gutenberg")
        try:
            if source == "aozora":
                info = resolve_aozora(book, author, rows)
                if info:
                    text = aozora_text(info["url"], cache, info["sourceId"])
                    metrics = measure_japanese(text, kanji_levels, info["orthography"])
            elif source == "gutenberg":
                info = resolve_gutenberg(book, author, args.lang, pg_rows)
                if info:
                    metrics = measure_spaced(gutenberg_text(info, cache), args.lang, common)
            else:
                info = resolve_wikisource(book, args.lang)
                metrics = measure_spaced(wikisource_text(info, args.lang, cache), args.lang, common)
        except Exception as e:  # noqa: BLE001
            print(f"! {book['id']}: {e}", file=sys.stderr)
            info = None
        if not info:
            missing.append(book["id"])
            continue
        guess, score = suggest_level(args.lang, metrics)
        out = {k: v for k, v in book.items() if k not in ("searchTitle", "sourceId", "source")}
        out["source"] = source
        out["sourceId"] = info["sourceId"]
        if source == "aozora":
            out["url"] = info["url"]
        # Hangul words carry their particles and endings, so a share of common words would read as far too hard.
        out["metrics"] = {k: v for k, v in metrics.items() if args.lang != "ko" or k != "coverage"}
        books.append(out)
        if args.report:
            mark = "" if guess in (None, book["level"]) else f"  (measured {guess}, score {score})"
            where = info.get("gutenbergTitle") or info.get("aozoraTitle") or ""
            print(f"{book['level']} {book['id']:22} {where[:40]:40} {json.dumps(metrics, ensure_ascii=False)}{mark}")

    used = {b["author"] for b in books}
    catalog = {
        "version": CATALOG_VERSION,
        "revision": time.strftime("%Y%m%d"),
        "language": args.lang,
        "authors": [a for a in seed["authors"] if a["id"] in used],
        "books": books,
    }
    for a in catalog["authors"]:
        a.pop("searchName", None)
        a.pop("aozoraName", None)
    OUT_DIR.mkdir(parents=True, exist_ok=True)
    (OUT_DIR / f"{args.lang}.json").write_text(
        json.dumps(catalog, ensure_ascii=False, indent=1) + "\n", encoding="utf-8")
    print(f"{args.lang}: {len(books)} books, {len(catalog['authors'])} authors; missing: {missing}")


if __name__ == "__main__":
    main()
