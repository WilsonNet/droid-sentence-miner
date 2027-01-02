/** A subtitle line; its times are milliseconds. */
export interface Cue {
  end: number;
  start: number;
  text: string;
}

/** What the tablet asks for. */
export type Command =
  | { cmd: "audio" | "open"; index: number }
  | { cmd: "clip"; fromMs: number; id: string; toMs: number }
  | { cmd: "episodeAudio"; id: string }
  | { atMs: number; cmd: "frame"; id: string }
  | { cmd: "hello"; languages: string[] }
  | { cmd: "pause" | "play" | "replaced" }
  | { cmd: "seek"; ms: number }
  | { cmd: "showSubtitles"; shown: boolean }
  | { cmd: "subtitles"; cues: Cue[]; video: string }
  | { cmd: "volume"; value: number };

/** What the page tells. */
export type Report =
  | {
      audio: { language: string; name: string }[];
      audioIndex: number;
      event: "video";
      name: string;
    }
  | { durationMs: number; event: "state"; paused: boolean; positionMs: number; volume: number }
  | { event: "failed"; id: string; message: string }
  | { event: "playlist"; index: number; items: { folder: string; label: string; name: string }[] };

const FIRST_RETRY_MS = 1000;
const LAST_RETRY_MS = 5000;

/** The connection to the tablet, which serves this page. It comes back by itself. */
export class Link {
  readonly #base = location.pathname.replace(/\/$/, "");
  readonly #onCommand: (command: Command) => void;
  readonly #onChange: (isConnected: boolean) => void;
  #socket: WebSocket | null = null;
  #retryMs = FIRST_RETRY_MS;
  #isReplaced = false;

  constructor(onCommand: (command: Command) => void, onChange: (isConnected: boolean) => void) {
    this.#onCommand = onCommand;
    this.#onChange = onChange;
  }

  open(): void {
    const socket = new WebSocket(`ws://${location.host}${this.#base}/ws`);
    this.#socket = socket;
    socket.addEventListener("open", () => {
      this.#retryMs = FIRST_RETRY_MS;
      this.#onChange(true);
    });
    socket.addEventListener("message", ({ data }) => {
      const command = JSON.parse(String(data)) as Command;
      // Another tab or browser took over: two players fighting for the remote help nobody.
      this.#isReplaced = command.cmd === "replaced";
      this.#onCommand(command);
    });
    socket.addEventListener("close", () => {
      this.#onChange(false);
      if (!this.#isReplaced) {
        setTimeout(() => this.open(), this.#retryMs);
        this.#retryMs = Math.min(this.#retryMs * 2, LAST_RETRY_MS);
      }
    });
  }

  send(report: Report): void {
    if (this.#socket?.readyState === WebSocket.OPEN) {
      this.#socket.send(JSON.stringify(report));
    }
  }

  /** Answers a request that wants a file. */
  async answer(id: string, body: Blob): Promise<void> {
    await this.#post(`answer?id=${encodeURIComponent(id)}`, body);
  }

  /** Hands a subtitle file to the tablet, which reads it and sends its lines back. */
  async subtitle(video: string, file: File, isPicked: boolean): Promise<void> {
    const query = new URLSearchParams({ name: file.name, picked: String(isPicked), video });
    await this.#post(`subtitle?${query}`, file);
  }

  async #post(path: string, body: Blob): Promise<void> {
    const response = await fetch(`${this.#base}/${path}`, { body, method: "POST" });
    if (!response.ok) {
      throw new Error(`the tablet answered ${response.status}`);
    }
  }
}
