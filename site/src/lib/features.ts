import type { IconName } from "./icons.ts";

/** A feature with its own page: linked from the header, the landing page and every other feature page. */
export interface FeaturePage {
  blurb: string;
  icon: IconName;
  name: string;
  slug: string;
}

export const featurePages: readonly FeaturePage[] = [
  {
    blurb:
      "PC visual novels in DroidDeck, any game or video: tap the line, mine it with the voice.",
    icon: "scan",
    name: "Games and video",
    slug: "games-and-video",
  },
  {
    blurb: "Free classics in your study language, graded in five levels, one tap to read.",
    icon: "library",
    name: "Public library",
    slug: "public-library",
  },
  {
    blurb: "EPUB books in vertical or horizontal text, and photos of paper pages.",
    icon: "book",
    name: "Ebooks and books",
    slug: "ebook-reader",
  },
  {
    blurb: "Every speech bubble is text you can tap, read by OCR on your phone.",
    icon: "layers",
    name: "Manga reader",
    slug: "manga-reader",
  },
  {
    blurb: "Your episodes with tappable subtitles, audio cut per line and sync in seconds.",
    icon: "subtitles",
    name: "Video player",
    slug: "video-player",
  },
];
