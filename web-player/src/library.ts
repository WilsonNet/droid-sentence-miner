const VIDEO = /\.(?:mkv|mp4|m4v|webm|mov|ts|m2ts)$/i;
const SUBTITLE = /\.(?:srt|ass|ssa|vtt)$/i;
const EXTENSION = /\.[^.]+$/;
const SEPARATOR = " - ";

/** A file and where it was found. */
export interface Found {
  file: File;
  /** The folders down to it, inside the picked one. */
  path: readonly string[];
  /** The picked folder, empty for a loose file. */
  root: string;
}

/** A video of the playlist. */
export interface Episode {
  file: File;
  /** `path` as one text. */
  folder: string;
  /** What the list shows: the name without extension, and without the part every name in the folder shares. */
  label: string;
  path: readonly string[];
  root: string;
  /** The subtitle file lying next to it, if one has its name. */
  subtitle: File | null;
}

/** Videos in natural order (2 before 10), each with the subtitle that has its name. */
export function episodesOf(found: readonly Found[]): Episode[] {
  const order = new Intl.Collator(undefined, { numeric: true, sensitivity: "base" });
  const videos = found
    .filter(({ file }) => VIDEO.test(file.name))
    .map((video) => ({ ...video, folder: video.path.join(" / ") }))
    .sort((a, b) => order.compare(a.folder, b.folder) || order.compare(a.file.name, b.file.name));
  const subtitles = found.filter(({ file }) => SUBTITLE.test(file.name));
  const names = Map.groupBy(videos, ({ folder }) => folder);
  return videos.map(({ file, folder, path, root }) => {
    const shared = sharedPrefix((names.get(folder) ?? []).map((video) => stem(video.file.name)));
    return {
      file,
      folder,
      label: stem(file.name).slice(shared),
      path,
      root,
      subtitle: subtitleFor(file, folder, subtitles),
    };
  });
}

/** The subtitle files among `found`, for a drop that has no video. */
export function subtitlesOf(found: readonly Found[]): File[] {
  return found.map(({ file }) => file).filter((file) => SUBTITLE.test(file.name));
}

export function stem(name: string): string {
  return name.replace(EXTENSION, "");
}

// `Show - S01E02.ja.srt` belongs to `Show - S01E02.mkv`; the same folder comes first.
function subtitleFor(video: File, folder: string, subtitles: readonly Found[]): File | null {
  const name = stem(video.name).toLowerCase();
  const matches = subtitles.filter(({ file }) => {
    const other = stem(file.name).toLowerCase();
    return other === name || other.startsWith(`${name}.`);
  });
  return (matches.find((match) => match.path.join(" / ") === folder) ?? matches[0])?.file ?? null;
}

// How many characters all names share, up to a ` - `: "Show - S01E01 - Title" → after "Show - ".
function sharedPrefix(names: readonly string[]): number {
  const [first, ...rest] = names;
  if (first === undefined || rest.length === 0) {
    return 0;
  }
  let length = first.length;
  for (const name of rest) {
    let i = 0;
    while (i < length && name[i] === first[i]) {
      i += 1;
    }
    length = i;
  }
  const at = first.slice(0, length).lastIndexOf(SEPARATOR);
  return at < 0 ? 0 : at + SEPARATOR.length;
}

/** Files of a file or folder input. */
export function fromInput(files: FileList): Found[] {
  return Array.from(files, (file) => ({ file, ...placeIn(file.webkitRelativePath) }));
}

/** Files of a drop, folders included. */
export async function fromDrop(data: DataTransfer): Promise<Found[]> {
  const entries = Array.from(data.items, (item) => item.webkitGetAsEntry()).filter(
    (entry) => entry !== null,
  );
  const nested = await Promise.all(entries.map(walk));
  return nested.flat();
}

async function walk(entry: FileSystemEntry): Promise<Found[]> {
  if (entry instanceof FileSystemFileEntry) {
    const file = await new Promise<File>((resolve, reject) => {
      entry.file(resolve, reject);
    });
    return [{ file, ...placeIn(entry.fullPath.slice(1)) }];
  }
  if (!(entry instanceof FileSystemDirectoryEntry)) {
    return [];
  }
  const reader = entry.createReader();
  const children: FileSystemEntry[] = [];
  // A reader answers at most 100 entries at a time, and an empty list at the end.
  for (let isMore = true; isMore; ) {
    const batch = await new Promise<FileSystemEntry[]>((resolve, reject) => {
      reader.readEntries(resolve, reject);
    });
    children.push(...batch);
    isMore = batch.length > 0;
  }
  const nested = await Promise.all(children.map(walk));
  return nested.flat();
}

// "Show/Season 2/a.mkv" → root "Show", path ["Season 2"].
function placeIn(relative: string): Pick<Found, "path" | "root"> {
  const [root = "", ...path] = relative.split("/").slice(0, -1);
  return { path, root };
}
