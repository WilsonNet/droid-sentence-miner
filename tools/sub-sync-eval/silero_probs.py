"""Silero VAD v6 speech probabilities at 100 Hz for a 16 kHz mono s16le PCM file.

Writes one float32 per 10 ms frame (little-endian), the format SubSyncEvalTest reads as
DSM_SYNC_SPEECH, so the sync engine can be scored with Silero instead of the built-in VAD.
Runs the model as B parallel streams (each with its own state), like the app would.

    python silero_probs.py ep24.pcm silero_vad_16k_op15.onnx ep24.silero.f32
"""

import sys
import time

import numpy as np
import onnxruntime as ort

CHUNK = 512
CONTEXT = 64
RATE = 16000
FRAME = 160


def main() -> None:
    pcm_path, model_path, out_path = sys.argv[1], sys.argv[2], sys.argv[3]
    streams = int(sys.argv[4]) if len(sys.argv) > 4 else 16
    audio = np.fromfile(pcm_path, dtype="<i2").astype(np.float32) / 32768.0
    opts = ort.SessionOptions()
    opts.intra_op_num_threads = 1
    sess = ort.InferenceSession(model_path, opts, providers=["CPUExecutionProvider"])
    chunks = (len(audio) + CHUNK - 1) // CHUNK
    per_stream = (chunks + streams - 1) // streams
    padded = np.zeros(per_stream * streams * CHUNK, dtype=np.float32)
    padded[: len(audio)] = audio
    # stream s covers chunks [s*per_stream, (s+1)*per_stream)
    data = padded.reshape(streams, per_stream, CHUNK)
    state = np.zeros((2, streams, 128), dtype=np.float32)
    context = np.zeros((streams, CONTEXT), dtype=np.float32)
    sr = np.array(RATE, dtype=np.int64)
    probs = np.zeros((streams, per_stream), dtype=np.float32)
    t0 = time.time()
    for k in range(per_stream):
        x = np.concatenate([context, data[:, k, :]], axis=1)
        out, state = sess.run(None, {"input": x, "state": state, "sr": sr})
        probs[:, k] = out[:, 0]
        context = x[:, -CONTEXT:]
    elapsed = time.time() - t0
    chunk_probs = probs.reshape(-1)[:chunks]
    frames = len(audio) // FRAME
    centers = (np.arange(frames) * FRAME + FRAME / 2) / CHUNK
    idx = np.clip(centers.astype(int), 0, chunks - 1)
    np.asarray(chunk_probs[idx], dtype="<f4").tofile(out_path)
    print(f"silero: {chunks} chunks in {elapsed:.2f} s ({streams} streams, 1 thread)")


if __name__ == "__main__":
    main()
