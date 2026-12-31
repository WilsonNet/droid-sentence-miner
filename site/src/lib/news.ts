import { type CollectionEntry, getCollection } from "astro:content";
import { repoUrl, withBase } from "./url.ts";

const FIRST = "999";
const dayFormat = new Intl.DateTimeFormat("en", { dateStyle: "long", timeZone: "UTC" });
const monthFormat = new Intl.DateTimeFormat("en", {
  month: "long",
  timeZone: "UTC",
  year: "numeric",
});

/** Newest first. Two releases of one day are ordered by version; a draft has none yet and leads. */
function newestFirst(first: CollectionEntry<"news">, second: CollectionEntry<"news">): number {
  const days = second.data.date.getTime() - first.data.date.getTime();
  if (days !== 0) {
    return days;
  }
  return (second.data.version ?? FIRST).localeCompare(first.data.version ?? FIRST, "en", {
    numeric: true,
  });
}

export type NewsPost = CollectionEntry<"news">;

export interface NewsMonth {
  name: string;
  posts: NewsPost[];
}

export const newsUrl = withBase("news/");

export function postUrl(post: NewsPost): string {
  return withBase(`news/${post.id}/`);
}

export function postDay(post: NewsPost): string {
  return dayFormat.format(post.data.date);
}

export function releaseUrl(version: string): string {
  return `${repoUrl}/releases/tag/v${version}`;
}

/** Every post, newest first. Drafts are only there while developing. */
export async function getNews(): Promise<NewsPost[]> {
  const posts = await getCollection("news", (post) => import.meta.env.DEV || !post.data.draft);
  return posts.sort(newestFirst);
}

export function byMonth(posts: readonly NewsPost[]): NewsMonth[] {
  const months: NewsMonth[] = [];
  for (const post of posts) {
    const name = monthFormat.format(post.data.date);
    const last = months.at(-1);
    if (last?.name === name) {
      last.posts.push(post);
    } else {
      months.push({ name, posts: [post] });
    }
  }
  return months;
}
