# Product

<!-- impeccable:product-schema 1 -->

## Platform

android

## Users

Language learners of every level who want to read native material in the language they study:
from a beginner opening *Alice's Adventures in Wonderland* (or something easier) to an advanced
reader taking on *Moby-Dick*. Japanese is the main study language; English, German and French are
supported. They read on a phone or a tablet (Xiaomi Pad 7, Galaxy phones), tap words to look them
up with Yomitan dictionaries, and mine sentences into Anki.

## Product Purpose

Droid Sentence Miner is a native Android sentence miner: OCR text from any app (games, video,
manga, ebooks), look words up, and mine them into Anki with the sentence, screenshot and audio.
The Public Library inside the Books tab lets a learner find a public-domain book in their study
language, download it in one tap as an EPUB, and start reading and mining right away. Success: a
learner who did not know what to read finds a book at their level and opens it in the reader.

## Positioning

The library is context-aware: it only shows books in the study language chosen in Settings, and
its curated picks are original works written in that language (never translations): the author's
own words, Jane Austen in English, Jules Verne in French, Natsume Sōseki in Japanese. Each pick
has a difficulty level, a summary in the target language and in English, and an author page.

## Operating Context

The reader is the app's ttsu-style EPUB/HTMLZ reader (vertical or horizontal, tap-to-look-up).
Sources are per language: Aozora Bunko for Japanese, Project Gutenberg and Wikisource for the
others. Books arrive as EPUB (converted on the device when the source offers only text/HTML).

## Capabilities and Constraints

- Curated catalog ships in the APK as JSON and is refreshed from the project's GitHub Pages site
  when online.
- Difficulty: an own 1–5 scale shown with the nearest CEFR (en/de/fr) or JLPT (ja) band.
- Curated picks lead; a search also queries each source's full catalog.
- Modular: one module per language and one per source.
- Strict linters (detekt allRules, ktlint_official, Compose rules, Android Lint as errors).
- Every feature is verified on a real device; no emulators.

## Brand Commitments

Name: Droid Sentence Miner (debug build "Droid Sentence Miner (Dev)"). Material 3 Compose app
with its own full color scheme (`ui/theme/Theme.kt`). No floating action buttons (rejected by the
user). Plain, factual copy.

## Evidence on Hand

Real books only: every curated pick must resolve to a real public-domain file at its source. No
invented summaries of books that do not exist, no fabricated ratings or reader counts.

## Product Principles

1. Originals only in the curated picks: learners read the author's own words.
2. The study language decides what is shown; nothing from other languages leaks in.
3. One tap from a pick to an open book.
4. Every level is served, beginners included.
5. Honest difficulty: levels are guidance with the reasons shown, not a promise.
