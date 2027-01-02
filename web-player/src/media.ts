import {
  ALL_FORMATS,
  BlobSource,
  BufferTarget,
  EncodedAudioPacketSource,
  EncodedPacketSink,
  Input,
  type InputAudioTrack,
  type InputVideoTrack,
  MkvOutputFormat,
  OggOutputFormat,
  Output,
} from "mediabunny";

/** One audio track of a file, as shown in the track menus. */
export interface AudioTrackInfo {
  /** ISO 639-2 code, `und` when the file doesn't say. */
  language: string;
  name: string;
}

/** An opened video file. Only the parts being played are read from disk. */
export interface Media {
  audio: InputAudioTrack[];
  audioInfo: AudioTrackInfo[];
  close: () => void;
  durationSeconds: number;
  file: File;
  video: InputVideoTrack;
}

/** A piece of audio as a small file the tablet can decode. */
export interface AudioFile {
  bytes: Uint8Array<ArrayBuffer>;
  extension: "mka" | "ogg";
}

export async function openMedia(file: File): Promise<Media> {
  const input = new Input({ formats: ALL_FORMATS, source: new BlobSource(file) });
  try {
    const video = await input.getPrimaryVideoTrack();
    if (!video) {
      throw new Error("no video track");
    }
    const audio = await input.getAudioTracks();
    const audioInfo = await Promise.all(
      audio.map(async (track) => ({
        language: await track.getLanguageCode(),
        name: (await track.getName()) ?? "",
      })),
    );
    const durationSeconds =
      (await input.getDurationFromMetadata()) ?? (await input.computeDuration());
    return {
      audio,
      audioInfo,
      close: () => input.dispose(),
      durationSeconds,
      file,
      video,
    };
  } catch (error) {
    input.dispose();
    throw error;
  }
}

/** Index of the track in the study language, or the first one. */
export function preferredAudio(tracks: readonly AudioTrackInfo[], languages: readonly string[]) {
  const found = tracks.findIndex((track) => languages.includes(track.language));
  return Math.max(found, 0);
}

/** Copies `track` between two times without re-encoding: a line for a card, or the whole episode. */
export async function cutAudio(
  track: InputAudioTrack,
  fromSeconds: number,
  toSeconds: number,
): Promise<AudioFile> {
  const codec = await track.getCodec();
  const decoderConfig = await track.getDecoderConfig();
  if (!(codec && decoderConfig)) {
    throw new Error("unknown audio format");
  }
  const isOgg = codec === "opus" || codec === "vorbis";
  const target = new BufferTarget();
  const output = new Output({
    format: isOgg ? new OggOutputFormat() : new MkvOutputFormat(),
    target,
  });
  const source = new EncodedAudioPacketSource(codec);
  output.addAudioTrack(source);
  await output.start();
  const sink = new EncodedPacketSink(track);
  const first = (await sink.getPacket(fromSeconds)) ?? (await sink.getFirstPacket());
  if (first) {
    for await (const packet of sink.packets(first)) {
      if (packet.timestamp >= toSeconds) {
        break;
      }
      const timestamp = Math.max(packet.timestamp - Math.max(first.timestamp, 0), 0);
      await source.add(packet.clone({ timestamp }), { decoderConfig });
    }
  }
  await output.finalize();
  if (!target.buffer) {
    throw new Error("no audio there");
  }
  return { bytes: new Uint8Array(target.buffer), extension: isOgg ? "ogg" : "mka" };
}
