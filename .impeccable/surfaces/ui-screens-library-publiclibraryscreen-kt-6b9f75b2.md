---
version: 1
slug: "ui-screens-library-publiclibraryscreen-kt-6b9f75b2"
primary_target: "app/src/main/java/io/github/wilsonnet/droidsentenceminer/ui/screens/library/PublicLibraryScreen.kt"
related_targets: []
---

# Public Library (Books tab)

Scope: the Public Library inside the Books tab (segmented with My books), its level pages, book sheet, author pages and search. Mode: Operate. Audience and principles: PRODUCT.md.
Job: find a public-domain original at my level in my study language, get it in one tap, open it.
Proof: real books only, each resolved at its source; levels measured from the text and reviewed, with the reasons shown.
Constraints: Material 3 in the app's green theme (ui/theme/Theme.kt); no FABs; strict detekt/ktlint/Compose rules; phone + Pad 7 rail layout.

## Direction contract

THESIS: The library is a ladder of five levels the learner climbs, not a store grid ranked by popularity; it refuses the category default of one undifferentiated cover wall.

OWN-WORLD: The app's green Material scheme. Books have no cover art at their sources, so every book wears an authored typographic jacket in the theme's tonal set (deep green, primary, secondary, tertiary olive, tertiaryContainer cream), serif title, vertical title for Japanese; level numbers are light-weight display numerals in primary; difficulty is five pips.

STORY: The learner sees today's pick and the five shelves, recognises their level, taps a jacket, reads the summary in the target language and in English with the measured reasons for its level, taps Get, then Open. Masters lead to author pages listing their works from easiest to hardest. Search covers the picks and the whole source catalog.

FIRST VIEWPORT: Top: My books / Public library segmented button and a search icon button. A primary-filled pick card with its jacket at left, title, author, level pips and a Get button. Below: shelf 1 header (big numeral, level name, CEFR/JLPT band, "All n"), a horizontal row of jackets; shelf 2 begins above the fold.

FORM: Level ladder; position 2 of the dealt structures; seed:ecd30620721636be.

FINISH: "unreviewed and undocumented is unfinished; this build ends with the finish review, the verdict, DESIGN.md, and every shipping raster carrying its provenance"
