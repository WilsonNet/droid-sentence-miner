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

<!-- impeccable:design-map -->
Name: Droid Sentence Miner
Colors: primary: primary #1B5E4A; secondary: secondary #3E6B5D; tertiary: tertiary #6B5E3E; neutral: surface #F7FAF8; primary: primary-container #B8EBD9; primary: dark-primary #4CD9B4 (+7 more in the sidecar)
Fonts: FontFamily.Serif (platform serif) (level-numeral, book-title-sheet, book-title-pick, jacket-title); Platform sans (jacket-author, page-title, title, body, body-small, label, caption)
Type sizes: level-numeral 44sp, book-title-sheet 24sp, book-title-pick 22sp, jacket-title 13dp, jacket-author 9dp, page-title 22sp, title 16sp, body 14sp, body-small 12sp, label 12sp, caption 11sp
Spacing: xxs 4dp, xs 6dp, sm 8dp, md 12dp, lg 16dp, xl 20dp, xxl 24dp
Radius: frame 2dp, jacket 4dp, card 16dp, pick 20dp, full 50%
North Star: "The Reading Ladder"
Rules:
- The Every Role Rule. The scheme sets every Material role in both modes; a role left out falls back to baseline purple.
- The One Filled Card Rule. On the library home, today's pick is the only primaryContainer surface.
- The Jacket Rotation Rule. A jacket's fill is a stable pick, by the book's id hash, among six pairs: primaryContainer, tertiaryContainer, secondaryContainer, surfaceContainerHighest, primary and tertiary, each with its matching on-color.
- The Picture Type Rule. Type on jackets and monograms is part of the image: it is sized in dp, so font scale never overflows the jacket.
- The Whole Word Rule. A title never breaks mid-word.
- The Unbroken Band Rule. "Level · band" labels in the LevelLine join with non-breaking spaces, so at large font scales they wrap whole, never "Advanced ·" / "C1".
Elevation:
- Jacket lift (Material shadowElevation 1dp): every jacket, to separate it from a fill of the same tone.
- Bottom sheet: Material's ModalBottomSheet defaults for the book sheet.
Don't:
- Don't add floating action buttons.
- Don't fill shelves, headers or author rows with containers; they sit on the surface.
- Don't repeat the title under a jacket that already shows it whole.
- Don't use invented cover art, ratings, reader counts or popularity ordering.
- Don't let a role fall back to Material's baseline purple.
- Don't add shadows beyond the jacket's 1dp lift.
Do:
- Do give every book a typographic jacket from the six-pair rotation, keyed by book id.
- Do size jacket and monogram type in dp, and set the jacket's content description to "title, author".
- Do shrink titles so the longest word fits (7.5 / longest word length on jackets) instead of breaking it.
- (+4 more)
Components (12): Typographic Jacket (signature), Pick Card, Shelf Book, Buttons, Monogram, Book Sheet, Chips and Search, Typographic Jacket, Level Header, Get Button, Open Button, Level Line
Full: .impeccable/design-full.md (read a section when you need its detail)
