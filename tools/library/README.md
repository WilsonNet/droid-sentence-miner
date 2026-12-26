# Public Library catalogs

The Public Library (Books tab) shows a curated, graded shelf of public-domain books written in the
study language. Each language has one catalog, `app/src/main/assets/library/<lang>.json`. It is
bundled in the APK and served by the site at
`https://wilsonnet.github.io/droid-sentence-miner/library/<lang>.json`. The app refreshes it once a
day and keeps it only if its `revision` is newer. `site/package.json`'s `library` script copies the
assets into `site/public/library/` on every site build.

Never edit a generated catalog by hand. Change the seed and rerun the builder.

## Files

- `seed/<lang>.json`: the hand-written curation. Authors (`id`, `name`, `searchName`, `born`,
  `died`, `master`, `bio`, optional `bioEn`) and books (`id`, `title`, `author`, `genre`, `level`
  1–5, optional `pick`, `summary` in the language, `summaryEn`, optional `source` + `sourceId`;
  Japanese also `reading` and `latin`).
- `build_catalog.py`: resolves every book at its source, downloads the text once into `--cache`,
  measures it and writes the catalog.
- `make_gaiji.py`: builds `assets/library/jisx0213.tsv` (Aozora gaiji `1-84-77` → Unicode).

## Run

```bash
python3 -m venv venv && venv/bin/pip install wordfreq
venv/bin/python tools/library/build_catalog.py --lang fr --cache /tmp/libcache --report
# Japanese also needs the kanji JLPT data (github.com/davidluzgouveia/kanji-data kanji.json):
venv/bin/python tools/library/build_catalog.py --lang ja --cache /tmp/libcache --kanji kanji.json --report
```

`--report` prints measured against seeded levels. A book the builder cannot resolve is reported
as missing; fix its `sourceId` or drop it. Then run `LibraryCatalogTest`.

## Sources

- **Aozora Bunko** (ja): the official CSV index (`list_person_all_extended_utf8.zip`). Only works
  marked 著作権なし. XHTML files are cp932.
- **Project Gutenberg** (en, de, fr): Gutendex resolves the id and its EPUB. Some old books have no
  EPUB (404); pick another edition.
- **Wikisource** (de, fr, ko; answers 429 when asked in parallel, so go one page at a time): the parse API
  (`api.php?action=parse&prop=text&formatversion=2&page=`). Never use ws-export: it answered 503
  or timed out after 3 minutes. `sourceId` is the page title; subpages are followed in link order.

## Curation rules

- Originals in the language only. Never translations.
- Every language has its masters (`master: true`, shown first) and women authors at every level
  they exist.
- All five levels must have books (the test checks it). Level 1 is "your first native book"
  (picture books, fables), level 5 is a challenge for native readers too.
- Levels come from the measured numbers plus judgement. A cheap model (sonnet) reviewed every book
  per language: give it the metrics, summaries and the level descriptions, and apply only the moves
  you agree with.
- The measured guess runs high for German and French (compounds and inflected forms fall outside
  the 3,000 most common words) and for very short picture books and rhymes. There, judge a new
  book against the books already at each level, not by the raw score.
- Korean has no coverage figure: particles are glued to words, so a common-word share means nothing.
  Levels are set by hand from sentence length and the text itself.
- Aim for at least 100 books per language, spread over all five levels. Easy texts are the
  scarce ones: picture books, folk tales, fables and school readers (McGuffey, Fick's *Hin und
  Her*, Bruno's *Le Tour de la France par deux enfants*).
- Copyright: public domain where the author died at least 71 years ago (life + 70). A language can
  set `LibraryProfile.homeLastDeathYear` when its home country differs: Japan is life + 50 for
  authors who died by 1967, so Aozora's 小川未明, 江戸川乱歩 and 谷崎潤一郎 stay, with a note
  in the sheet. Korea is life + 50 for authors who died by 1962.
