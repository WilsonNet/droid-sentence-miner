---
version: 1
slug: "web-player-src-index-html"
primary_target: "web-player/src/index.html"
related_targets: []
---

# Web player (page the app serves to the computer's browser)

Scope: one page, served by the app on the local network, that plays local video files on the computer and is driven from the tablet or phone. Mode: Operate. Audience and principles: PRODUCT.md.
Job: drop an episode or a folder, press play, put the keyboard away; reading, lookup and cards happen on the tablet.
Proof: the user's own files and their real names; the tablet's real connection state.
Constraints: plain http on the LAN (no secure-context APIs), one self-contained file, no network requests but the tablet; palette = the app's dark scheme (ui/theme/Theme.kt); keyboard reachable; no FABs.

## Direction contract

THESIS: The picture is the page. Everything else is a thin layer that leaves when the mouse rests; it refuses the media-centre look of cards, posters and panels.

OWN-WORLD: The app's dark green-black surface (#101613) around the picture, its mint (#4CD9B4) only for the played part, the current episode and the primary button; system sans with Japanese faces; thin round line icons drawn in one stroke.

STORY: The viewer sees where to drop files and whether the tablet is connected. A file plays at once in the study language's audio. A folder becomes a list beside the picture, grouped by its subfolders, with the shared part of the names removed. Problems name the file and the way out.

FIRST VIEWPORT: Empty: one sentence at the optical centre, Choose folder (mint) and Choose videos beside it, the tablet's state under them; the whole window is the drop target. Playing: full-bleed picture, title and tablet state on the top edge, subtitle low over the picture, seek bar spanning the bottom edge with one row of controls under it; the episode list docks at the right, pushing the picture rather than covering it.

FORM: Bare player with a docked list. seed: none (pinned): "it can be minimalistic i believe, it probably should have playlist support in case someone select a folder"

FINISH: "unreviewed and undocumented is unfinished; this build ends with the finish review, the verdict, DESIGN.md, and every shipping raster carrying its provenance"
