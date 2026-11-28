#!/usr/bin/env bash
# Runs alass and ffsubsync on every case of <work dir>/cases.tsv (audio cases against
# <work dir>/audio.wav, reference cases against the reference srt) and logs wall time per run.
#
#   tools/sub-sync-eval/run_baselines.sh <work dir> <alass binary> <ffsubsync binary>
set -euo pipefail
WORK=$1
ALASS=$2
FFS=$3
[ -f "$WORK/audio.wav" ] || ffmpeg -v error -f s16le -ar 16000 -ac 1 -i "$WORK/audio.pcm" "$WORK/audio.wav"
: > "$WORK/baseline_times.tsv"
while IFS=$'\t' read -r name input mode extra _output _options; do
  case "$name" in ''|'#'*|*_silero) continue ;; esac
  if [ "$mode" = ref ]; then target=$extra; else target=$WORK/audio.wav; fi
  t0=$(date +%s%N)
  "$ALASS" "$target" "$input" "$WORK/out/$name.alass.srt" > "$WORK/out/$name.alass.log" 2>&1 || true
  t1=$(date +%s%N)
  "$FFS" "$target" -i "$input" -o "$WORK/out/$name.ffsubsync.srt" > "$WORK/out/$name.ffsubsync.log" 2>&1 || true
  t2=$(date +%s%N)
  printf '%s\talass=%dms\tffsubsync=%dms\n' "$name" $(((t1 - t0) / 1000000)) $(((t2 - t1) / 1000000)) | tee -a "$WORK/baseline_times.tsv"
done < "$WORK/cases.tsv"
