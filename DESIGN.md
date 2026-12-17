---
name: Droid Sentence Miner
description: Native Android sentence miner; the Public Library sets public-domain originals out as a five-level reading ladder.
colors:
  primary: "#1B5E4A"
  on-primary: "#FFFFFF"
  primary-container: "#B8EBD9"
  on-primary-container: "#0B201A"
  secondary: "#3E6B5D"
  secondary-container: "#CFE8DD"
  on-secondary-container: "#0A2019"
  tertiary: "#6B5E3E"
  on-tertiary: "#FFFFFF"
  tertiary-container: "#F4E2BB"
  on-tertiary-container: "#241A04"
  surface: "#F7FAF8"
  on-surface: "#171D1A"
  on-surface-variant: "#404945"
  surface-container-highest: "#DFE7E3"
  outline: "#707975"
  outline-variant: "#C0C9C4"
  dark-primary: "#4CD9B4"
  dark-on-primary: "#0B201A"
  dark-primary-container: "#194D3E"
  dark-tertiary: "#D8C6A0"
  dark-tertiary-container: "#534529"
  dark-surface: "#101613"
  dark-on-surface: "#DEE4E0"
typography:
  level-numeral:
    fontFamily: "FontFamily.Serif (platform serif)"
    fontSize: "44sp"
    fontWeight: 300
    lineHeight: "44sp"
  book-title-sheet:
    fontFamily: "FontFamily.Serif (platform serif)"
    fontSize: "24sp"
    fontWeight: 600
    lineHeight: "32sp"
  book-title-pick:
    fontFamily: "FontFamily.Serif (platform serif)"
    fontSize: "22sp"
    fontWeight: 600
    lineHeight: "28sp"
  jacket-title:
    fontFamily: "FontFamily.Serif (platform serif)"
    fontSize: "13dp"
    fontWeight: 600
    lineHeight: "15dp"
  jacket-author:
    fontFamily: "Platform sans"
    fontSize: "9dp"
    fontWeight: 400
    letterSpacing: "0.08em"
  page-title:
    fontFamily: "Platform sans"
    fontSize: "22sp"
    fontWeight: 700
    lineHeight: "28sp"
  title:
    fontFamily: "Platform sans"
    fontSize: "16sp"
    fontWeight: 500
    lineHeight: "24sp"
    letterSpacing: "0.15sp"
  body:
    fontFamily: "Platform sans"
    fontSize: "14sp"
    fontWeight: 400
    lineHeight: "20sp"
    letterSpacing: "0.25sp"
  body-small:
    fontFamily: "Platform sans"
    fontSize: "12sp"
    fontWeight: 400
    lineHeight: "16sp"
    letterSpacing: "0.4sp"
  label:
    fontFamily: "Platform sans"
    fontSize: "12sp"
    fontWeight: 500
    lineHeight: "16sp"
    letterSpacing: "0.5sp"
  caption:
    fontFamily: "Platform sans"
    fontSize: "11sp"
    fontWeight: 500
    lineHeight: "16sp"
    letterSpacing: "0.5sp"
rounded:
  frame: "2dp"
  jacket: "4dp"
  card: "16dp"
  pick: "20dp"
  full: "50%"
spacing:
  xxs: "4dp"
  xs: "6dp"
  sm: "8dp"
  md: "12dp"
  lg: "16dp"
  xl: "20dp"
  xxl: "24dp"
components:
  pick-card:
    backgroundColor: "{colors.primary-container}"
    textColor: "{colors.on-primary-container}"
    rounded: "{rounded.pick}"
    padding: "16dp"
  pick-jacket:
    backgroundColor: "{colors.surface}"
    textColor: "{colors.on-surface}"
    rounded: "{rounded.jacket}"
    width: "120dp"
    height: "180dp"
  jacket:
    rounded: "{rounded.jacket}"
    padding: "6dp"
    width: "96dp"
    height: "144dp"
  level-numeral:
    textColor: "{colors.primary}"
    typography: "{typography.level-numeral}"
  button-get:
    backgroundColor: "{colors.primary}"
    textColor: "{colors.on-primary}"
    rounded: "{rounded.full}"
    height: "40dp"
  button-open:
    backgroundColor: "{colors.secondary-container}"
    textColor: "{colors.on-secondary-container}"
    rounded: "{rounded.full}"
    height: "40dp"
  library-entry-card:
    backgroundColor: "{colors.primary-container}"
    textColor: "{colors.on-primary-container}"
    rounded: "{rounded.card}"
    padding: "14dp 16dp"
  monogram:
    rounded: "{rounded.full}"
    size: "56dp"
---

# Design System: Droid Sentence Miner

## Overview

**Creative North Star: "The Reading Ladder"**

A Material 3 Compose app in its own green scheme, where the Public Library is a ladder of five levels the learner climbs, not a store wall ranked by popularity. Each rung is announced by a large, light serif numeral in primary, then the level's name and its CEFR or JLPT band, one plain sentence of what to expect, and a row of books. The books have no cover art at their sources, so every one wears an authored typographic jacket: a serif title on one of the theme's tonal fills, framed by a thin rule, the author's surname at the foot. Japanese titles stand vertically, like a spine.

The page is quiet on purpose. Everything sits on the bare surface except one thing: today's pick, the single filled card, whose jacket turns to the surface tone so it reads as the hero against the green. Copy is plain and factual; levels are guidance with the measured reasons shown, never ratings or popularity counts.

Rejected: an undifferentiated cover grid, invented cover art, floating action buttons, and Material's baseline purple leaking into any role.

**Key Characteristics:**
- One green scheme with every Material role set, light and dark.
- Typographic jackets in rotating tonal fills, never images.
- Serif for book voices (titles, numerals, monograms); platform sans for the interface.
- Flat tonal layering; the jacket's 1dp shadow is the only lift.
- Type that is part of a picture is sized in dp; interface type follows the user's font scale.

## Colors

A forest green brand over a faintly green-grey paper surface, with an olive and cream tertiary that gives the jacket rotation its warmth.

### Primary
- **Forest Green** (#1B5E4A light, #4CD9B4 mint in dark): Get buttons, level numerals, the author link in the book sheet, level pips, "All n" text buttons. In dark it becomes the brightest jacket fill.
- **Pale Jade** (#B8EBD9 light, #194D3E dark): the primaryContainer. Fills today's pick card and the Books tab's "Public library" entry card; also one of the jacket fills.

### Secondary
- **Sage** (#3E6B5D; container #CFE8DD light, #38504A dark): selected segmented button and filled tonal buttons (Open), one jacket fill.

### Tertiary
- **Olive** (#6B5E3E light, #D8C6A0 dark) and **Cream** (#F4E2BB light, #534529 dark): jacket fills that keep a shelf from reading as all green.

### Neutral
- **Paper** (#F7FAF8 light, #101613 dark): background and surface; the pick card's jacket.
- **Ink** (#171D1A light, #DEE4E0 dark): body text. **Muted Ink** (#404945 / #BFC9C4): level descriptions, shelf captions, author years, the source note.
- **Grey Board** (#DFE7E3 / #2A3330): surfaceContainerHighest, the neutral jacket fill.

### Named Rules
**The Every Role Rule.** The scheme sets every Material role in both modes; a role left out falls back to baseline purple. Keep secondaryContainer visibly distinct from surfaceContainerHighest, or tonal buttons vanish on cards.

**The One Filled Card Rule.** On the library home, today's pick is the only primaryContainer surface. Shelves, headers and author rows sit on the bare surface.

**The Jacket Rotation Rule.** A jacket's fill is a stable pick, by the book's id hash, among six pairs: primaryContainer, tertiaryContainer, secondaryContainer, surfaceContainerHighest, primary and tertiary, each with its matching on-color. Monograms use the same rotation keyed by author id.

## Typography

**Display Font:** `FontFamily.Serif`, the platform serif (Noto Serif / Noto Serif CJK on Android). It carries book voices: jacket titles, the pick and sheet titles, level numerals, monograms and author names on author pages. No Latin book face is bundled yet (APK size); this is an open item, not a rule.
**Body Font:** the platform sans through Material 3's default type scale (Roboto, or the vendor face such as MiSans on HyperOS).

### Hierarchy
- **Level numeral** (Light 300, 44sp, line height 44sp, primary): the rung marker at the left of each level header. Only use.
- **Book title, sheet** (SemiBold 600 serif, headlineSmall 24sp): the book sheet and author page headings.
- **Book title, pick** (SemiBold 600 serif, titleLarge 22sp): today's pick.
- **Page title** (Bold 700, titleLarge 22sp): library top bar.
- **Title** (Medium 500, titleMedium 16sp): "Today's pick", "Level · band" in headers, "Authors".
- **Body** (14sp) and **Body small** (12sp): summaries, level expectations, reasons, the source note.
- **Label** (Medium 500, labelMedium 12sp): the LevelLine and author names under monograms. **Caption** (labelSmall 11sp): shelf captions and author years.
- **Jacket title** (SemiBold 600 serif, 13dp on a 15dp line at the 96dp jacket, scaled with jacket width) and **jacket author** (9dp, 0.08em tracking, surname only).

### Named Rules
**The Picture Type Rule.** Type on jackets and monograms is part of the image: it is sized in dp, so font scale never overflows the jacket. Its content description carries the title and author for accessibility.

**The Whole Word Rule.** A title never breaks mid-word. Horizontal jacket titles shrink by 7.5 divided by the longest space-separated word's length (capped at 1); author names under monograms by 9 over the longest word. Up to five title lines, then ellipsis.

**The Unbroken Band Rule.** "Level · band" labels in the LevelLine join with non-breaking spaces, so at large font scales they wrap whole, never "Advanced ·" / "C1".

## Layout

Single scrolling column (`LazyColumn`, 32dp bottom padding) with horizontally scrolling shelves (`LazyRow`). Page gutters are 16dp; shelf rows inset 16dp with 12dp between jackets; each shelf sits 20dp below the previous one; the source note sits 28dp below the authors.

Home order, top to bottom: top bar (back, title with a count subtitle, search), "Today's pick" heading, the pick card, levels 1 to 5 (each showing up to 12 books, "All n" opens the level page), the authors row, the source note. The authors row comes after the ladder: the ladder is the page's argument.

Level pages are an adaptive grid (cells at least 100dp, 12dp across, 16dp down) with genre filter chips. Author pages and search results are list rows with a 56dp jacket, title, level line and a Get button. On tablets (at least 600dp wide and 540dp tall) navigation moves to a rail and the shelves run wider; the same components are used.

Spacing rhythm: 4, 6, 8, 12, 16, 20, 24dp.

## Elevation & Depth

Flat with tonal layering. Depth comes from container tones (surface, primaryContainer, the tonal jacket fills), not shadows.

**Shadow Vocabulary**
- **Jacket lift** (Material `shadowElevation` 1dp): every jacket, to separate it from a fill of the same tone.
- **Bottom sheet**: Material's `ModalBottomSheet` defaults for the book sheet. No other shadows.

## Shapes

Soft but bookish. Jackets are near-rectangles (4dp radius) at a 2:3 ratio, with an inner frame rule (1dp, content color at 35% alpha, 2dp radius) inset 6dp at the 96dp size, scaled with width. Cards round more: 16dp for the Books tab entry card, 20dp for the pick card. Buttons, segmented buttons and chips keep Material's pill shapes. Monograms and level pips are circles.

## Components

### Typographic Jacket (signature)
*A book cover made only of type.* 2:3, 96dp wide on shelves and level grids, 112dp in the book sheet, 120dp on the pick card, 56dp in list rows; all inner measures scale by width over 96. Horizontal: title at the top, centered, serif SemiBold; surname at the foot. Vertical (Japanese): title one character per line in the right column (at most 9 characters), author in a thinner column to its left aligned to the bottom; ー, —, …, 、, 。, 「 and 」 are swapped for their upright vertical forms.

### Pick Card
*The one filled card.* primaryContainer, 20dp radius, 16dp padding, 16dp horizontal and 8dp vertical margin. Row: 120dp jacket in surface/onSurface (inverted against the green), then serif title, author, LevelLine in onPrimaryContainer, and the Get button. Below: the summary (English when present), two lines. The whole card opens the book sheet.

### Level Header (ladder rung)
Numeral (see typography), 14dp gap, then "Level · band" in titleMedium, the one-line expectation in bodySmall Muted Ink, and an "All n" text button at the end. Below it, the row of jackets.

### Shelf Book
96dp column: jacket, then a caption in labelSmall Muted Ink showing only the author's full name, one line. The title appears above it (labelLarge, two lines) only when a vertical jacket cuts it, that is, a title over 9 characters.

### Level Pips and Level Line
Five 6dp circles, 3dp apart, filled in primary up to the level and at 22% alpha after it; content description "Level n of 5". The LevelLine puts the pips and "Name · band" (labelMedium) 8dp apart.

### Buttons
- **Get**: Material filled Button (primary/onPrimary, pill, 40dp) with an 18dp download icon. **Retry** is the same with a refresh icon.
- **Open**: FilledTonalButton (secondaryContainer) with a book icon, once the book is on the device.
- **Downloading**: disabled OutlinedButton with a 16dp, 2dp-stroke progress ring and "n %" or "Preparing".
- **All n** and **Source page**: TextButtons.

### Monogram
Author initial in serif SemiBold at 42% of the circle's size, on the jacket rotation. 56dp in the authors row (84dp cell, name in fitted labelMedium over two lines, years in labelSmall), 72dp on the author page.

### Public Library Entry Card
On the Books tab: primaryContainer, 16dp radius, padding 14dp by 16dp, a 28dp library icon, "Public library" in titleMedium, one bodySmall line, a chevron.

### Book Sheet
ModalBottomSheet, fully expanded, 24dp side and bottom padding, 16dp between blocks: 112dp jacket beside the serif title, author link (titleSmall, primary), length line; the Get row; the summary in the target language (bodyLarge) and in English (bodyMedium, Muted Ink); "Why level" with the measured reasons.

### Chips and Search
Genre filters are Material FilterChips, 8dp apart, "All" first. Search uses an OutlinedTextField.

## Do's and Don'ts

### Do:
- **Do** give every book a typographic jacket from the six-pair rotation, keyed by book id.
- **Do** size jacket and monogram type in dp, and set the jacket's content description to "title, author".
- **Do** shrink titles so the longest word fits (7.5 / longest word length on jackets) instead of breaking it.
- **Do** mark each rung with the 44sp Light serif numeral in primary.
- **Do** join "Level · band" with non-breaking spaces.
- **Do** keep today's pick the only primaryContainer card on the library home, its jacket in surface.
- **Do** set every Material role when touching the theme, in light and dark.

### Don't:
- **Don't** add floating action buttons.
- **Don't** fill shelves, headers or author rows with containers; they sit on the surface.
- **Don't** repeat the title under a jacket that already shows it whole.
- **Don't** use invented cover art, ratings, reader counts or popularity ordering.
- **Don't** let a role fall back to Material's baseline purple.
- **Don't** add shadows beyond the jacket's 1dp lift.
