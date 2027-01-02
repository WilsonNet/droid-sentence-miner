import {
  AppendOnlyStreamTarget,
  EncodedAudioPacketSource,
  type EncodedPacket,
  EncodedPacketSink,
  EncodedVideoPacketSource,
  type InputAudioTrack,
  Mp4OutputFormat,
  Output,
} from "mediabunny";
import type { Media } from "./media.ts";

const AHEAD_SECONDS = 30;
const BEHIND_SECONDS = 20;
const FRAGMENT_SECONDS = 1;
const WAIT_MS = 250;

/** A change of position or track makes the feed in progress obsolete. */
class Replaced extends Error {}

/**
 * Plays one video track with the chosen audio track. Browsers only play a file's default audio (an
 * English dub, often) and can't switch, so the packets of the two tracks are repackaged, not
 * re-encoded, and fed to the video element as they are needed.
 */
export class Playback {
  readonly #media: Media;
  readonly #video: HTMLVideoElement;
  readonly #onError: (error: unknown) => void;
  #audioIndex: number;
  #source: MediaSource | null = null;
  #buffer: SourceBuffer | null = null;
  #feed = 0;
  #url = "";

  constructor(
    video: HTMLVideoElement,
    media: Media,
    audioIndex: number,
    onError: (error: unknown) => void,
  ) {
    this.#video = video;
    this.#media = media;
    this.#audioIndex = audioIndex;
    this.#onError = onError;
  }

  get audioIndex(): number {
    return this.#audioIndex;
  }

  get audioTrack(): InputAudioTrack | undefined {
    return this.#media.audio[this.#audioIndex];
  }

  async open(atSeconds: number): Promise<void> {
    const mime = await this.#mime();
    const source = new MediaSource();
    this.#source = source;
    const opened = new Promise((resolve) => {
      source.addEventListener("sourceopen", resolve, { once: true });
    });
    this.#url = URL.createObjectURL(source);
    this.#video.src = this.#url;
    await opened;
    source.duration = this.#media.durationSeconds;
    this.#buffer = source.addSourceBuffer(mime);
    this.#video.addEventListener("seeking", this.#onSeeking);
    this.#video.currentTime = atSeconds;
    this.#start(atSeconds);
  }

  /** Switches the audio track at the current position. */
  async setAudio(index: number): Promise<void> {
    if (index === this.#audioIndex || !this.#media.audio[index]) {
      return;
    }
    this.#audioIndex = index;
    this.#feed += 1;
    const buffer = this.#buffer;
    if (buffer) {
      await settled(buffer);
      buffer.changeType(await this.#mime());
      await this.#clear(buffer);
      this.#start(this.#video.currentTime);
    }
  }

  close(): void {
    this.#feed += 1;
    this.#video.removeEventListener("seeking", this.#onSeeking);
    this.#video.removeAttribute("src");
    this.#video.load();
    URL.revokeObjectURL(this.#url);
    this.#source = null;
    this.#buffer = null;
  }

  readonly #onSeeking = () => {
    const at = this.#video.currentTime;
    if (!isBuffered(this.#video, at)) {
      this.#start(at);
    }
  };

  async #mime(): Promise<string> {
    const codecs = [await this.#media.video.getCodecParameterString()];
    if (this.audioTrack) {
      codecs.push(await this.audioTrack.getCodecParameterString());
    }
    const mime = `video/mp4; codecs="${codecs.filter((codec) => codec).join(", ")}"`;
    if (codecs.includes(null) || !MediaSource.isTypeSupported(mime)) {
      throw new Error(
        `unsupported format: ${codecs.map((codec) => codec ?? "unknown").join(", ")}`,
      );
    }
    return mime;
  }

  #start(atSeconds: number): void {
    this.#feed += 1;
    const feed = this.#feed;
    this.#run(atSeconds, feed).catch((error: unknown) => {
      if (!(error instanceof Replaced) && feed === this.#feed) {
        this.#onError(error);
      }
    });
  }

  async #clear(buffer: SourceBuffer): Promise<void> {
    await settled(buffer);
    if (buffer.buffered.length > 0) {
      buffer.remove(0, Number.POSITIVE_INFINITY);
      await settled(buffer);
    }
  }

  async #run(atSeconds: number, feed: number): Promise<void> {
    const source = this.#source;
    const buffer = this.#buffer;
    if (!(source && buffer)) {
      return;
    }
    const check = () => {
      if (feed !== this.#feed) {
        throw new Replaced();
      }
    };
    await settled(buffer);
    check();
    await this.#clear(buffer);
    check();
    const output = new Output({
      format: new Mp4OutputFormat({
        fastStart: "fragmented",
        minimumFragmentDuration: FRAGMENT_SECONDS,
      }),
      target: new AppendOnlyStreamTarget(
        new WritableStream({
          write: async (chunk) => {
            check();
            await append(buffer, chunk);
            await this.#trim(buffer, check);
          },
        }),
      ),
    });
    await this.#copy(output, atSeconds, check);
    await output.finalize();
    check();
    await settled(buffer);
    if (source.readyState === "open") {
      source.endOfStream();
    }
  }

  // Waits while enough is buffered ahead, and drops what was watched a while ago.
  async #trim(buffer: SourceBuffer, check: () => void): Promise<void> {
    while (bufferedEnd(buffer) > this.#video.currentTime + AHEAD_SECONDS) {
      await new Promise((resolve) => setTimeout(resolve, WAIT_MS));
      check();
    }
    const old = this.#video.currentTime - BEHIND_SECONDS;
    if (buffer.buffered.length > 0 && buffer.buffered.start(0) < old - BEHIND_SECONDS) {
      await settled(buffer);
      check();
      buffer.remove(0, old);
      await settled(buffer);
    }
  }

  // Interleaves the packets of both tracks from the key frame before `atSeconds` to the end.
  async #copy(output: Output, atSeconds: number, check: () => void): Promise<void> {
    const { video } = this.#media;
    const videoCodec = await video.getCodec();
    const videoConfig = await video.getDecoderConfig();
    const videoSink = new EncodedPacketSink(video);
    const key = (await videoSink.getKeyPacket(atSeconds)) ?? (await videoSink.getFirstKeyPacket());
    if (!(videoCodec && videoConfig && key)) {
      throw new Error("unreadable video track");
    }
    const videoOut = new EncodedVideoPacketSource(videoCodec);
    output.addVideoTrack(videoOut);
    const audio = this.audioTrack;
    const audioCodec = await audio?.getCodec();
    const audioConfig = await audio?.getDecoderConfig();
    const audioOut = audioCodec ? new EncodedAudioPacketSource(audioCodec) : null;
    if (audioOut) {
      output.addAudioTrack(audioOut);
    }
    await output.start();
    check();
    const videoPackets = videoSink.packets(key);
    const audioSink = audio ? new EncodedPacketSink(audio) : null;
    const firstAudio = await audioSink?.getPacket(key.timestamp);
    const audioPackets = audioSink?.packets(firstAudio ?? undefined);
    let nextVideo = await take(videoPackets);
    let nextAudio = await take(audioPackets);
    try {
      while (nextVideo || nextAudio) {
        check();
        const isVideoTurn =
          nextVideo !== null && (!nextAudio || nextVideo.timestamp <= nextAudio.timestamp);
        if (isVideoTurn && nextVideo) {
          await videoOut.add(nextVideo, { decoderConfig: videoConfig });
          nextVideo = await take(videoPackets);
        } else if (nextAudio && audioOut) {
          await audioOut.add(nextAudio, audioConfig ? { decoderConfig: audioConfig } : {});
          nextAudio = await take(audioPackets);
        }
      }
    } finally {
      await videoPackets.return();
      await audioPackets?.return();
    }
  }
}

async function take(
  packets: AsyncGenerator<EncodedPacket, void, unknown> | undefined,
): Promise<EncodedPacket | null> {
  const next = await packets?.next();
  return next?.value ?? null;
}

function isBuffered(video: HTMLVideoElement, at: number): boolean {
  const ranges = video.buffered;
  for (let i = 0; i < ranges.length; i += 1) {
    if (at >= ranges.start(i) && at < ranges.end(i)) {
      return true;
    }
  }
  return false;
}

function bufferedEnd(buffer: SourceBuffer): number {
  const ranges = buffer.buffered;
  return ranges.length > 0 ? ranges.end(ranges.length - 1) : 0;
}

async function settled(buffer: SourceBuffer): Promise<void> {
  while (buffer.updating) {
    await new Promise((resolve) => {
      buffer.addEventListener("updateend", resolve, { once: true });
    });
  }
}

async function append(buffer: SourceBuffer, chunk: Uint8Array): Promise<void> {
  await settled(buffer);
  const failed = new Promise<never>((_, reject) => {
    buffer.addEventListener("error", () => reject(new Error("the browser refused the video")), {
      once: true,
    });
  });
  buffer.appendBuffer(chunk.slice());
  await Promise.race([settled(buffer), failed]);
}
