import { watched } from "./history.ts";
import { icon } from "./icons.ts";
import type { Episode } from "./library.ts";

const PERCENT = 100;

/** The list beside the picture: the opened folder, one level at a time, with what was watched. */
export class Browser {
  readonly #items: HTMLElement;
  readonly #back: HTMLButtonElement;
  readonly #heading: HTMLElement;
  readonly #onOpen: (index: number) => void;
  #episodes: readonly Episode[] = [];
  #current = -1;
  #path: readonly string[] = [];

  constructor(
    { items, back, heading }: { back: HTMLButtonElement; heading: HTMLElement; items: HTMLElement },
    onOpen: (index: number) => void,
  ) {
    this.#items = items;
    this.#back = back;
    this.#heading = heading;
    this.#onOpen = onOpen;
    back.append(icon("back"));
    back.addEventListener("click", () => this.#go(this.#path.slice(0, -1)));
  }

  /** Shows the folder of episode `current`. */
  show(episodes: readonly Episode[], current: number): void {
    this.#episodes = episodes;
    this.#current = current;
    this.#path = episodes[current]?.path ?? [];
    this.draw();
    this.#items.querySelector('[aria-current="true"]')?.scrollIntoView({ block: "nearest" });
  }

  draw(): void {
    const depth = this.#path.length;
    const inside = [...this.#episodes.entries()].filter(([, { path }]) =>
      this.#path.every((name, level) => path[level] === name),
    );
    const folders = Map.groupBy(
      inside.filter(([, { path }]) => path.length > depth),
      ([, { path }]) => path[depth] ?? "",
    );
    const videos = inside.filter(([, { path }]) => path.length === depth);
    this.#heading.textContent = this.#path.at(-1) ?? (this.#episodes[0]?.root || "Videos");
    this.#back.hidden = depth === 0;
    this.#items.replaceChildren(
      ...Array.from(folders, ([name, entries]) =>
        this.#folderRow(
          name,
          entries.map(([, episode]) => episode),
        ),
      ),
      ...videos.map(([index, episode]) => this.#videoRow(index, episode)),
    );
  }

  #go(path: readonly string[]): void {
    this.#path = path;
    this.draw();
    this.#items.scrollTop = 0;
    this.#items.querySelector("button")?.focus({ preventScroll: true });
  }

  #folderRow(name: string, episodes: readonly Episode[]): HTMLElement {
    const done = episodes.filter(({ file }) => watched(file)?.isDone).length;
    const count = episodes.length === 1 ? "1 video" : `${episodes.length} videos`;
    const row = rowOf(name, done > 0 ? `${done} of ${count} watched` : count);
    row.classList.add("folder");
    row.toggleAttribute(
      "data-playing",
      episodes.includes(this.#episodes[this.#current] as Episode),
    );
    row.prepend(icon("folder"));
    row.append(icon("forward"));
    row.addEventListener("click", () => this.#go([...this.#path, name]));
    return row;
  }

  #videoRow(index: number, { file, label }: Episode): HTMLElement {
    const known = watched(file);
    const isPlaying = index === this.#current;
    const row = rowOf(label, known && !isPlaying ? progressText(known) : "");
    row.title = file.name;
    row.ariaCurrent = isPlaying ? "true" : null;
    if (known && !(known.isDone || isPlaying)) {
      row.append(progressBar(known));
    }
    row.addEventListener("click", () => this.#onOpen(index));
    return row;
  }
}

/** A row with a name and a quiet line under it. */
export function rowOf(name: string, detail: string): HTMLButtonElement {
  const row = document.createElement("button");
  row.type = "button";
  const text = document.createElement("span");
  text.textContent = name;
  if (detail !== "") {
    const small = document.createElement("small");
    small.textContent = detail;
    text.append(small);
  }
  row.append(text);
  return row;
}

export function progressText({
  duration,
  isDone,
  seconds,
}: {
  duration: number;
  isDone: boolean;
  seconds: number;
}): string {
  return isDone ? "Watched" : `${clock(seconds)} of ${clock(duration)}`;
}

export function progressBar({
  duration,
  seconds,
}: {
  duration: number;
  seconds: number;
}): HTMLElement {
  const bar = document.createElement("i");
  bar.className = "progress";
  bar.style.setProperty("--done", `${(seconds / duration) * PERCENT}%`);
  return bar;
}

export function clock(seconds: number): string {
  const total = Math.max(Math.floor(seconds), 0);
  const two = (value: number) => String(value).padStart(2, "0");
  const hours = Math.floor(total / 3600);
  const minutes = Math.floor(total / 60) % 60;
  return hours > 0
    ? `${hours}:${two(minutes)}:${two(total % 60)}`
    : `${minutes}:${two(total % 60)}`;
}
