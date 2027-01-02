const KEY = "history";
const MAX_VIDEOS = 1000;
const STARTED_SECONDS = 10;
const DONE_FRACTION = 0.93;

/** How far a video was watched. Kept in this browser: each computer has its own videos. */
export interface Watched {
  /** When, in milliseconds since 1970. */
  at: number;
  duration: number;
  folder: string;
  isDone: boolean;
  name: string;
  /** The picked folder it was in, empty for a loose file. */
  root: string;
  seconds: number;
}

/** What identifies a video: its path isn't known to the page, and may change. */
export type VideoKey = Pick<File, "name" | "size">;

let videos: Record<string, Watched> = read();

// Another tab may have written since.
window.addEventListener("storage", ({ key }) => {
  if (key === KEY) {
    videos = read();
  }
});

/** What was watched of `file`, null for nothing. */
export function watched(file: VideoKey): Watched | null {
  return videos[keyOf(file)] ?? null;
}

/** Where to go on in `file`: the start when it is new or finished. */
export function placeOf(file: VideoKey): number {
  const known = watched(file);
  return known && !known.isDone ? known.seconds : 0;
}

/** Notes where `file` is now. The first seconds of a video not watched before don't count. */
export function remember(file: VideoKey, place: Omit<Watched, "at" | "isDone" | "name">): void {
  const before = watched(file);
  if (place.seconds < STARTED_SECONDS && !before) {
    return;
  }
  const isAtEnd = place.seconds > place.duration * DONE_FRACTION;
  // Opening a finished video again doesn't make it unfinished until some of it was watched.
  const isStillDone = before?.isDone === true && place.seconds < STARTED_SECONDS;
  videos[keyOf(file)] = {
    ...place,
    at: isStillDone ? before.at : Date.now(),
    isDone: isAtEnd || isStillDone,
    name: file.name,
  };
  const newest = Object.entries(videos).sort(([, a], [, b]) => b.at - a.at);
  videos = Object.fromEntries(newest.slice(0, MAX_VIDEOS));
  write();
}

/** The last video of each folder watched, newest first. */
export function recentFolders(count: number): Watched[] {
  const newest = Object.values(videos).sort((a, b) => b.at - a.at);
  const seen = new Set<string>();
  const last = newest.filter((video) => {
    const group = video.root || video.name;
    const isFirst = !seen.has(group);
    seen.add(group);
    return isFirst;
  });
  return last.slice(0, count);
}

/** Forgets everything. */
export function forget(): void {
  videos = {};
  write();
}

function keyOf({ name, size }: VideoKey): string {
  return `${name}:${size}`;
}

function read(): Record<string, Watched> {
  try {
    return JSON.parse(localStorage.getItem(KEY) ?? "{}");
  } catch {
    return {};
  }
}

function write(): void {
  try {
    localStorage.setItem(KEY, JSON.stringify(videos));
  } catch {
    // The browser keeps nothing (private window, full storage): this visit still works.
  }
}
