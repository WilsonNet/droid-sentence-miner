#!/usr/bin/env bash
# detekt CLI (+ its ktlint wrapper and the Compose rules) on just the files you name: the same
# config and plugin versions as Gradle, in ~10 s instead of minutes. Syntax rules only (no type
# resolution); run ./gradlew detektDebug once at the end for the type-resolved rules.
#
#   tools/detekt.sh --fix FILE.kt ...   auto-correct (ktlint formatting) then report what is left
#   tools/detekt.sh FILE.kt ...         report only
#   tools/detekt.sh --changed [--fix]   every .kt file changed or added vs HEAD
# --fix skips files with baselined findings (legacy code): those get hand fixes only.
#
# Jars come from Maven Central into ~/.cache/dsm-detekt (versions from gradle/libs.versions.toml).
set -euo pipefail
ROOT=$(cd "$(dirname "$0")/.." && pwd)
CACHE=${XDG_CACHE_HOME:-$HOME/.cache}/dsm-detekt
JAVA=${JAVA_HOME:-$HOME/Android/tools/jdk-21.0.12.1+1}/bin/java
MAVEN=https://repo1.maven.org/maven2

version() { sed -n "s/^$1 = \"\(.*\)\"/\1/p" "$ROOT/gradle/libs.versions.toml"; }
DETEKT=$(version detekt)
COMPOSE=$(version composeRules)

fetch() { # group/path artifact version [classifier]
  local jar="$CACHE/$2-$3${4:+-$4}.jar"
  if [ ! -s "$jar" ]; then
    mkdir -p "$CACHE"
    curl -sSLf -o "$jar.part" "$MAVEN/$1/$2/$3/$2-$3${4:+-$4}.jar" && mv "$jar.part" "$jar"
  fi
  echo "$jar"
}

CLI=$(fetch dev/detekt detekt-cli "$DETEKT" all)
PLUGINS=(
  --plugins "$(fetch dev/detekt detekt-rules-ktlint-wrapper "$DETEKT")"
  --plugins "$(fetch io/nlopez/compose/rules detekt "$COMPOSE")"
  --plugins "$(fetch io/nlopez/compose/rules common-detekt "$COMPOSE")"
)

FIX=()
FILES=()
for arg in "$@"; do
  case "$arg" in
    --fix) FIX=(--auto-correct) ;;
    --changed)
      cd "$ROOT"
      while IFS= read -r f; do [ -f "$f" ] && FILES+=("$f"); done < <(
        { git diff --name-only HEAD; git ls-files --others --exclude-standard; } | grep '\.kt$' | sort -u)
      ;;
    *) FILES+=("$arg") ;;
  esac
done
[ ${#FILES[@]} -gt 0 ] || { echo "no .kt files given" >&2; exit 2; }

INPUT=()
for f in "${FILES[@]}"; do INPUT+=(--input "$(cd "$(dirname "$f")" && pwd)/$(basename "$f")"); done

cd "$ROOT"
run() {
  "$JAVA" -jar "$CLI" --config config/detekt/detekt.yml --build-upon-default-config --all-rules --baseline app/detekt-baseline.xml \
    "${PLUGINS[@]}" "${INPUT[@]}" "$@" 2>&1 | grep -E '\[[A-Za-z]+\]$|rror' | sed "s#$ROOT/##" | sort -u || true
}
# Auto-correct rewrites the files, then a clean pass lists what still needs a hand. Files with
# baselined findings are never auto-corrected: reformatting legacy code changes the baseline keys
# and resurfaces every old finding in it (dsm-lint skill) — fix those by hand.
if [ ${#FIX[@]} -gt 0 ]; then
  CLEAN=()
  for f in "${FILES[@]}"; do
    if grep -qF ":$(basename "$f"):" app/detekt-baseline*.xml; then
      echo "not auto-correcting $f (has baselined findings)" >&2
    else
      CLEAN+=(--input "$(cd "$(dirname "$f")" && pwd)/$(basename "$f")")
    fi
  done
  if [ ${#CLEAN[@]} -gt 0 ]; then
    "$JAVA" -jar "$CLI" --config config/detekt/detekt.yml --build-upon-default-config --all-rules \
      --baseline app/detekt-baseline.xml "${PLUGINS[@]}" "${CLEAN[@]}" --auto-correct > /dev/null 2>&1 || true
  fi
fi
OUT=$(run)
if [ -n "$OUT" ]; then echo "$OUT"; exit 1; fi
echo "detekt: clean (${#FILES[@]} files)"
