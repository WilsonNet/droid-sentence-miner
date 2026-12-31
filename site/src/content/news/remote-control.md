---
title: "Watch on the big screen, mine from the couch."
date: 2026-12-31
draft: true
summary: "Netflix plays on the computer through asbplayer. Your phone or tablet shows its lines: tap a word for the definition, jump to any line, and send the card to Anki without getting up."
teaser: "control Netflix on the computer from your phone"
points:
  - title: "Every line in your hand."
    copy: "The current line is large on top and the whole episode is below it. Tap a time to play from there."
  - title: "Watch without subtitles."
    copy: "Keep them off on the big screen and read a line on the phone only when you miss it."
  - title: "Cards with the real audio and picture."
    copy: "asbplayer records the line on the computer, and the card goes to Anki on your phone or tablet."
images:
  - src: ../../assets/screenshots/remote-lines.jpg
    alt: "The remote control on a phone: the current line on top, the list of lines, and the playback controls at the bottom."
  - src: ../../assets/screenshots/remote-lookup.jpg
    alt: "Tapping 咲いている in the current line opens 咲く with its pitch accent, frequency and definition."
guide:
  label: "Set up the remote"
  path: docs/guides/remote-control/
credit:
  kind: "Lines"
  title: "蜘蛛の糸"
  url: "https://www.aozora.gr.jp/cards/000879/card92.html"
  terms: "by Akutagawa Ryūnosuke, public domain."
---

Streaming apps on Android let no other app record their audio or take a screenshot, so a card from Netflix used to have neither. [asbplayer](https://github.com/asbplayer/asbplayer) can record both in the computer's browser. The new remote connects to it over your home network.

You find it in **More**, the tab that used to be *Settings*. All the settings are still there, below it.

## What you need

- asbplayer 1.25 in the computer's browser, on the same network as the phone or tablet.
- One click on asbplayer's toolbar icon in the video's tab, so the browser lets it record.
- For play/pause and for hiding the subtitles on the computer, our build of asbplayer for now. We [proposed both commands](https://github.com/asbplayer/asbplayer/pull/1672) to asbplayer itself.
