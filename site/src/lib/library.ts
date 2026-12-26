// The public library's real catalogs, the same files the app bundles, so the numbers on the site
// can never drift from the app.
import de from "../../../app/src/main/assets/library/de.json" with { type: "json" };
import en from "../../../app/src/main/assets/library/en.json" with { type: "json" };
import fr from "../../../app/src/main/assets/library/fr.json" with { type: "json" };
import ja from "../../../app/src/main/assets/library/ja.json" with { type: "json" };
import ko from "../../../app/src/main/assets/library/ko.json" with { type: "json" };

interface CatalogAuthor {
  id: string;
  latin?: string;
  master?: boolean;
  name: string;
}

interface CatalogBook {
  author: string;
  latin?: string;
  level: number;
  source: string;
  title: string;
}

interface Catalog {
  authors: readonly CatalogAuthor[];
  books: readonly CatalogBook[];
}

const CEFR = ["A2", "B1", "B2", "C1", "C2"] as const;
const TOPIK = ["TOPIK 2", "TOPIK 3", "TOPIK 4", "TOPIK 5", "TOPIK 6"] as const;
const SOURCE_NAMES: Readonly<Record<string, string>> = {
  aozora: "Aozora Bunko",
  gutenberg: "Project Gutenberg",
  wikisource: "Wikisource",
};
const LEVEL_COUNT = 5;
const SAMPLES_PER_LEVEL = 3;

function authorName(catalog: Catalog, id: string): string {
  const author = catalog.authors.find((candidate) => candidate.id === id);
  return author?.latin ?? author?.name ?? id;
}

function summarize(
  code: string,
  name: string,
  bands: readonly string[],
  catalog: Catalog,
): LibraryLanguage {
  const levels = Array.from(
    { length: LEVEL_COUNT },
    (_, index) => catalog.books.filter((book) => book.level === index + 1).length,
  );
  const samples = Array.from({ length: LEVEL_COUNT }, (_, index) =>
    catalog.books
      .filter((book) => book.level === index + 1)
      .slice(0, SAMPLES_PER_LEVEL)
      .map((book) => `${book.title} (${authorName(catalog, book.author)})`),
  );
  const sourceIds = [...new Set(catalog.books.map((book) => book.source))];
  return {
    authors: catalog.authors.length,
    bands,
    books: catalog.books.length,
    code,
    levels,
    masters: catalog.authors
      .filter((author) => author.master === true)
      .map((author) => author.latin ?? author.name),
    name,
    samples,
    sources: sourceIds.map((id) => SOURCE_NAMES[id] ?? id).join(", "),
  };
}

/** One study language's shelf, summarized for the site. */
export interface LibraryLanguage {
  authors: number;
  bands: readonly string[];
  books: number;
  code: string;
  levels: readonly number[];
  masters: readonly string[];
  name: string;
  /** Up to three titles per level, easiest level first. */
  samples: readonly (readonly string[])[];
  sources: string;
}

/** The five levels, as the app names them. */
export const libraryLevels = [
  {
    description:
      "Children's stories, fables and picture books: short, simple sentences. Your first native book.",
    title: "Starter",
  },
  {
    description: "Short stories and children's classics: everyday words and a clear plot.",
    title: "Easy",
  },
  {
    description: "Popular novels and short stories for adults, with some literary words.",
    title: "Intermediate",
  },
  {
    description: "The great novels: long sentences, period vocabulary and a rich style.",
    title: "Advanced",
  },
  {
    description:
      "Classical style, dialect, verse or very long sentences: a challenge for native readers too.",
    title: "Expert",
  },
] as const;

export const libraryLanguages: readonly LibraryLanguage[] = [
  summarize("ja", "Japanese", ["N4", "N3", "N3–N2", "N2–N1", "N1+"], ja),
  summarize("en", "English", CEFR, en),
  summarize("de", "German", CEFR, de),
  summarize("fr", "French", CEFR, fr),
  summarize("ko", "Korean", TOPIK, ko),
];

export const libraryBookCount = libraryLanguages.reduce((sum, language) => sum + language.books, 0);
