import { Browser, clock, progressBar, progressText, rowOf } from "./browser.ts";
import { forget, placeOf, recentFolders, remember, type Watched, watched } from "./history.ts";
import { setIcon } from "./icons.ts";
import {
  type Episode,
  episodesOf,
  type Found,
  fromDrop,
  fromInput,
  stem,
  subtitlesOf,
} from "./library.ts";
import { type Command, type Cue, Link } from "./link.ts";
import { type AudioTrackInfo, cutAudio, type Media, openMedia, preferredAudio } from "./media.ts";
import { Playback } from "./playback.ts";

const IDLE_MS = 2500;
const STATE_EVERY_MS = 1000;
const KEEP_ALIVE_EVERY = 5;
const SKIP_SECONDS = 5;
const PICTURE_MAX_HEIGHT = 1080;
const SEEK_STEPS = 1000;
const PERCENT = 100;
const RECENT_COUNT = 4;

const el = <T extends HTMLElement = HTMLElement>(id: string) => document.getElementById(id) as T;
const video = el<HTMLVideoElement>("video");
const seekBar = el<HTMLInputElement>("seek");
const volumeBar = el<HTMLInputElement>("volume");
const audioMenu = el<HTMLSelectElement>("audio");
const captions = el("captions");
const playlist = el("playlist");
const files = el<HTMLInputElement>("files");
const folder = el<HTMLInputElement>("folder");

let episodes: Episode[] = [];
let current = -1;
let media: Media | null = null;
let playback: Playback | null = null;
let cues: Cue[] = [];
let areSubtitlesShown = true;
let languages: string[] = [];
let opening = 0;
// The video to go on with once its folder is picked again.
let wanted: Watched | null = null;

const browser = new Browser(
  { back: el<HTMLButtonElement>("up"), heading: el("folder-name"), items: el("items") },
  (index) => open(index, true),
);

// The tablet

const link = new Link(obey, (isConnected) => {
  el("device").textContent = isConnected ? "Tablet connected" : "Tablet not connected";
  el("device").toggleAttribute("data-connected", isConnected);
  if (isConnected) {
    reportPlaylist();
    reportVideo();
    reportState();
  }
});

function obey(command: Command): void {
  switch (command.cmd) {
    case "hello":
      languages = command.languages;
      el("subtitle").lang = languages[0] ?? "";
      break;
    case "play":
      play();
      break;
    case "pause":
      video.pause();
      break;
    case "seek":
      seekTo(command.ms / 1000);
      break;
    case "open":
      open(command.index, true);
      break;
    case "audio":
      switchAudio(command.index);
      break;
    case "volume":
      video.volume = command.value;
      video.muted = false;
      break;
    case "subtitles":
      if (command.video === episodes[current]?.file.name) {
        cues = command.cues;
        showSubtitle();
      }
      break;
    case "showSubtitles":
      setSubtitlesShown(command.shown);
      break;
    case "clip":
      answer(command.id, () => clip(command.fromMs / 1000, command.toMs / 1000));
      break;
    case "episodeAudio":
      answer(command.id, () => clip(0, Number.POSITIVE_INFINITY));
      break;
    case "frame":
      answer(command.id, () => frameAt(command.atMs / 1000));
      break;
    case "replaced":
      notify(
        "The tablet now controls a player opened in another tab. Reload this page to use this one.",
      );
      break;
    default:
  }
}

async function answer(id: string, make: () => Promise<Blob>): Promise<void> {
  try {
    await link.answer(id, await make());
  } catch (error) {
    link.send({ event: "failed", id, message: messageOf(error) });
  }
}

async function clip(from: number, to: number): Promise<Blob> {
  const track = playback?.audioTrack;
  if (!track) {
    throw new Error("this video has no sound");
  }
  const { bytes, extension } = await cutAudio(track, from, to);
  return new Blob([bytes], { type: `audio/${extension}` });
}

// The picture at a moment: the one on screen when it is that moment, else a short trip there and back.
async function frameAt(seconds: number): Promise<Blob> {
  const from = video.currentTime;
  const isTrip = seconds >= 0 && Math.abs(from - seconds) > 0.05;
  if (isTrip) {
    await seeked(seconds);
  }
  const scale = Math.min(PICTURE_MAX_HEIGHT / video.videoHeight, 1);
  const canvas = document.createElement("canvas");
  canvas.width = Math.round(video.videoWidth * scale);
  canvas.height = Math.round(video.videoHeight * scale);
  canvas.getContext("2d")?.drawImage(video, 0, 0, canvas.width, canvas.height);
  if (isTrip) {
    await seeked(from);
  }
  const picture = await new Promise<Blob | null>((resolve) => {
    canvas.toBlob(resolve, "image/jpeg", 0.9);
  });
  if (!picture) {
    throw new Error("no picture");
  }
  return picture;
}

async function seeked(seconds: number): Promise<void> {
  const arrived = new Promise((resolve) => {
    video.addEventListener("seeked", resolve, { once: true });
  });
  video.currentTime = seconds;
  await arrived;
}

function reportPlaylist(): void {
  const items = episodes.map(({ file, folder: group, label }) => ({
    folder: group,
    label,
    name: file.name,
  }));
  link.send({ event: "playlist", index: current, items });
}

function reportVideo(): void {
  const episode = episodes[current];
  if (episode && media && playback) {
    link.send({
      audio: media.audioInfo.map(({ language, name }) => ({ language, name })),
      audioIndex: playback.audioIndex,
      event: "video",
      name: episode.file.name,
    });
  }
}

function reportState(): void {
  if (media) {
    link.send({
      durationMs: Math.round(media.durationSeconds * 1000),
      event: "state",
      paused: video.paused,
      positionMs: Math.round(video.currentTime * 1000),
      volume: video.muted ? 0 : video.volume,
    });
  }
}

// Opening

function use(found: readonly Found[]): void {
  const next = episodesOf(found);
  const [subtitle] = subtitlesOf(found);
  const playing = episodes[current];
  if (next.length > 0) {
    keepPlace();
    closeVideo();
    episodes = next;
    current = -1;
    setListOpen(next.length > 1);
    const isResuming = wanted !== null;
    open(startIn(next), isResuming);
    wanted = null;
  } else if (subtitle && playing) {
    sendSubtitle(playing, subtitle, true);
  } else if (found.length > 0) {
    notify(
      subtitle
        ? "Open the video first, then drop its subtitles."
        : "No video in there. MKV, MP4, WebM and MOV files work.",
    );
  }
}

// The video asked for, else the one after the last finished, or the last left half-way.
function startIn(list: readonly Episode[]): number {
  const asked = list.findIndex(({ file }) => file.name === wanted?.name);
  if (asked >= 0) {
    return asked;
  }
  let last = -1;
  let at = 0;
  for (const [index, { file }] of list.entries()) {
    const known = watched(file);
    if (known && known.at > at) {
      last = index;
      at = known.at;
    }
  }
  const episode = list[last];
  const isDone = episode !== undefined && watched(episode.file)?.isDone === true;
  return Math.min(Math.max(isDone ? last + 1 : last, 0), list.length - 1);
}

async function open(index: number, isAutoplay: boolean): Promise<void> {
  const episode = episodes[index];
  if (!episode) {
    return;
  }
  opening += 1;
  const turn = opening;
  keepPlace();
  closeVideo();
  current = index;
  document.body.dataset["screen"] = "playing";
  document.title = stem(episode.file.name);
  el("title").textContent = stem(episode.file.name);
  notify("");
  setLoading(true);
  drawPlaylist();
  reportPlaylist();
  try {
    const opened = await openMedia(episode.file);
    if (turn !== opening) {
      opened.close();
      return;
    }
    media = opened;
    playback = new Playback(video, opened, preferredAudio(opened.audioInfo, languages), fail);
    await playback.open(placeOf(episode.file));
    drawAudio(opened.audioInfo, playback.audioIndex);
    drawTime();
    reportVideo();
    reportState();
    if (episode.subtitle) {
      sendSubtitle(episode, episode.subtitle, false);
    }
    if (isAutoplay) {
      play();
    }
  } catch (error) {
    if (turn === opening) {
      fail(error);
    }
  }
}

function closeVideo(): void {
  playback?.close();
  media?.close();
  playback = null;
  media = null;
  cues = [];
  showSubtitle();
}

function fail(error: unknown): void {
  setLoading(false);
  const name = episodes[current]?.file.name ?? "this video";
  notify(
    `This browser can't play ${name} (${messageOf(error)}). Chrome, Thorium or Edge play the most formats.`,
  );
}

async function sendSubtitle(episode: Episode, file: File, isPicked: boolean): Promise<void> {
  try {
    await link.subtitle(episode.file.name, file, isPicked);
  } catch (error) {
    notify(`Couldn't send ${file.name} to the tablet: ${messageOf(error)}.`);
  }
}

function keepPlace(): void {
  const episode = episodes[current];
  if (episode && media) {
    const { file, folder: group, root } = episode;
    remember(file, {
      duration: media.durationSeconds,
      folder: group,
      root,
      seconds: video.currentTime,
    });
  }
}

// Playing

async function play(): Promise<void> {
  try {
    await video.play();
  } catch (error) {
    if (error instanceof DOMException && error.name === "NotAllowedError") {
      notify("Click the picture once: the browser starts no sound before that.");
    }
  }
}

function togglePlay(): void {
  if (video.paused) {
    play();
  } else {
    video.pause();
  }
}

function seekTo(seconds: number): void {
  if (media) {
    video.currentTime = Math.min(Math.max(seconds, 0), media.durationSeconds - 0.1);
    reportState();
  }
}

async function switchAudio(index: number): Promise<void> {
  try {
    await playback?.setAudio(index);
    audioMenu.value = String(playback?.audioIndex ?? 0);
    reportVideo();
  } catch (error) {
    fail(error);
  }
}

function stepLine(direction: -1 | 1): void {
  const now = video.currentTime * 1000;
  const line =
    direction > 0
      ? cues.find(({ start }) => start > now + 50)
      : cues.findLast(({ start }) => start < now - 1000);
  if (line) {
    seekTo(line.start / 1000);
  }
}

// Drawing

function showSubtitle(): void {
  const now = video.currentTime * 1000;
  const lines = areSubtitlesShown ? cues.filter(({ end, start }) => now >= start && now < end) : [];
  const text = lines.map(({ text: line }) => line).join("\n");
  if (el("subtitle").textContent !== text) {
    el("subtitle").textContent = text;
  }
}

function followSubtitle(): void {
  showSubtitle();
  requestAnimationFrame(followSubtitle);
}

function setSubtitlesShown(isShown: boolean): void {
  areSubtitlesShown = isShown;
  captions.setAttribute("aria-pressed", String(isShown));
  setIcon(captions, isShown ? "captions" : "captionsOff");
  showSubtitle();
}

function drawTime(): void {
  const duration = media?.durationSeconds ?? 0;
  const fraction = duration > 0 ? video.currentTime / duration : 0;
  el("time").textContent = `${clock(video.currentTime)} / ${clock(duration)}`;
  seekBar.value = String(Math.round(fraction * SEEK_STEPS));
  seekBar.style.setProperty("--done", `${fraction * PERCENT}%`);
  seekBar.setAttribute("aria-valuetext", clock(video.currentTime));
}

function drawVolume(): void {
  const level = video.muted ? 0 : video.volume * PERCENT;
  volumeBar.value = String(level);
  volumeBar.style.setProperty("--done", `${level}%`);
  setIcon(el("mute"), level === 0 ? "muted" : "volume");
  el("mute").setAttribute("aria-pressed", String(level === 0));
}

function drawAudio(tracks: readonly AudioTrackInfo[], index: number): void {
  const names = new Intl.DisplayNames(undefined, { fallback: "code", type: "language" });
  audioMenu.replaceChildren(
    ...tracks.map(({ language, name }, i) => {
      const spoken = language === "und" ? `Track ${i + 1}` : (names.of(language) ?? language);
      const isNameNew = name !== "" && !name.toLowerCase().includes(spoken.toLowerCase());
      return new Option(isNameNew ? `${spoken} (${name})` : spoken, String(i));
    }),
  );
  audioMenu.value = String(index);
  el("audio-box").hidden = tracks.length < 2;
}

function drawPlaylist(): void {
  browser.show(episodes, current);
  el<HTMLButtonElement>("previous").disabled = current <= 0;
  el<HTMLButtonElement>("next").disabled = current >= episodes.length - 1;
}

// What was watched in this browser. The page can't open a folder by itself, so it is picked again.
function drawRecent(): void {
  const recent = recentFolders(RECENT_COUNT);
  el("recent").hidden = recent.length === 0;
  el("recent-items").replaceChildren(
    ...recent.map((last) => {
      const where = [last.root, last.folder].filter((name) => name !== "").join(" / ");
      const detail = [where, progressText(last)].filter((text) => text !== "").join(" · ");
      const row = rowOf(stem(last.name), detail);
      if (!last.isDone) {
        row.append(progressBar(last));
      }
      row.addEventListener("click", () => {
        wanted = last;
        (last.root === "" ? files : folder).click();
      });
      return row;
    }),
  );
}

function isListOpen(): boolean {
  return !playlist.hasAttribute("hidden");
}

function setListOpen(isOpen: boolean): void {
  playlist.hidden = !isOpen;
  el("list").setAttribute("aria-expanded", String(isOpen));
}

function setLoading(isLoading: boolean): void {
  el("spinner").hidden = !isLoading;
}

function notify(message: string): void {
  const notice = el("notice");
  notice.hidden = message === "";
  const text = notice.querySelector("p");
  if (text) {
    text.textContent = message;
  }
}

function messageOf(error: unknown): string {
  return error instanceof Error ? error.message : String(error);
}

// The layer over the picture leaves when the mouse rests while playing.

let idleTimer = 0;

function wake(): void {
  clearTimeout(idleTimer);
  delete document.body.dataset["idle"];
  idleTimer = window.setTimeout(() => {
    if (!video.paused) {
      document.body.dataset["idle"] = "";
    }
  }, IDLE_MS);
}

async function toggleFullscreen(): Promise<void> {
  if (document.fullscreenElement) {
    await document.exitFullscreen();
  } else {
    await document.documentElement.requestFullscreen();
  }
}

// Wiring

const keys: Record<string, () => void> = {
  " ": togglePlay,
  a: () => stepLine(-1),
  ArrowLeft: () => seekTo(video.currentTime - SKIP_SECONDS),
  ArrowRight: () => seekTo(video.currentTime + SKIP_SECONDS),
  c: () => setSubtitlesShown(!areSubtitlesShown),
  d: () => stepLine(1),
  f: toggleFullscreen,
  l: () => setListOpen(!isListOpen()),
  m: () => {
    video.muted = !video.muted;
  },
  n: () => open(current + 1, true),
  p: () => open(current - 1, true),
};

document.addEventListener("keydown", (event) => {
  const target = event.target as HTMLElement;
  const isControl = target.matches("select") || (event.key === " " && target.matches("button"));
  const isSlider = target.matches("input[type=range]") && event.key.startsWith("Arrow");
  const action = keys[event.key];
  const hasModifier = event.ctrlKey || event.metaKey || event.altKey;
  if (action && media && !isControl && !isSlider && !hasModifier) {
    event.preventDefault();
    action();
  }
  wake();
});

for (const name of ["pointermove", "pointerdown"]) {
  document.addEventListener(name, wake);
}

for (const name of ["play", "pause", "seeked", "volumechange"]) {
  video.addEventListener(name, reportState);
}
video.addEventListener("play", () => {
  setIcon(el("play"), "pause");
  el("play").ariaLabel = "Pause";
  wake();
});
video.addEventListener("pause", () => {
  setIcon(el("play"), "play");
  el("play").ariaLabel = "Play";
  keepPlace();
  wake();
});
video.addEventListener("timeupdate", drawTime);
video.addEventListener("seeking", drawTime);
video.addEventListener("volumechange", drawVolume);
video.addEventListener("waiting", () => setLoading(true));
for (const name of ["canplay", "playing", "seeked"]) {
  video.addEventListener(name, () => setLoading(false));
}
video.addEventListener("ended", () => open(current + 1, true));
video.addEventListener("error", () => {
  if (playback) {
    fail(new Error(video.error?.message || "the picture can't be decoded"));
  }
});
video.addEventListener("click", togglePlay);
video.addEventListener("dblclick", toggleFullscreen);

el("play").addEventListener("click", togglePlay);
el("previous").addEventListener("click", () => open(current - 1, true));
el("next").addEventListener("click", () => open(current + 1, true));
el("fullscreen").addEventListener("click", toggleFullscreen);
el("list").addEventListener("click", () => setListOpen(!isListOpen()));
captions.addEventListener("click", () => setSubtitlesShown(!areSubtitlesShown));
el("mute").addEventListener("click", () => {
  video.muted = !video.muted;
});
seekBar.addEventListener("input", () => {
  seekTo((Number(seekBar.value) / SEEK_STEPS) * (media?.durationSeconds ?? 0));
});
volumeBar.addEventListener("input", () => {
  video.muted = false;
  video.volume = Number(volumeBar.value) / PERCENT;
});
audioMenu.addEventListener("change", () => switchAudio(Number(audioMenu.value)));
document.addEventListener("fullscreenchange", () => {
  setIcon(el("fullscreen"), document.fullscreenElement ? "fullscreenExit" : "fullscreen");
});
el("notice")
  .querySelector("button")
  ?.addEventListener("click", () => notify(""));

el("pick-files").addEventListener("click", () => files.click());
for (const id of ["pick-folder", "add-folder"]) {
  el(id).addEventListener("click", () => folder.click());
}
el("forget").addEventListener("click", () => {
  forget();
  drawRecent();
});
for (const input of [files, folder]) {
  input.addEventListener("change", () => {
    use(fromInput(input.files ?? new DataTransfer().files));
    input.value = "";
  });
  input.addEventListener("cancel", () => {
    wanted = null;
  });
}

document.addEventListener("dragover", (event) => {
  event.preventDefault();
  el("drop").hidden = false;
});
document.addEventListener("dragleave", (event) => {
  el("drop").hidden = event.relatedTarget === null;
});
document.addEventListener("drop", async (event) => {
  event.preventDefault();
  el("drop").hidden = true;
  if (event.dataTransfer) {
    use(await fromDrop(event.dataTransfer));
  }
});
window.addEventListener("pagehide", keepPlace);

let ticks = 0;
setInterval(() => {
  ticks += 1;
  if (!video.paused || ticks % KEEP_ALIVE_EVERY === 0) {
    reportState();
  }
  // A closed laptop tells nobody: the place is kept while it plays.
  if (!video.paused && ticks % KEEP_ALIVE_EVERY === 0) {
    keepPlace();
  }
}, STATE_EVERY_MS);

setIcon(el("previous"), "previous");
setIcon(el("play"), "play");
setIcon(el("next"), "next");
setIcon(el("list"), "list");
setIcon(el("fullscreen"), "fullscreen");
setSubtitlesShown(true);
drawRecent();
drawVolume();
el("device").textContent = "Connecting to the tablet";
link.open();
followSubtitle();
