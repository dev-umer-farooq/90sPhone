#!/usr/bin/env bash
# Sends your family's own, optional material to the phone: names, photos, recorded phrases.
#
#   scripts/family.sh [folder]      folder defaults to ./my-family
#
# Layout of the folder (every part is optional; see my-family.example):
#   family.json                 child's name, the people to "call", time limits
#   faces/<person>.jpg          a photo per person, named like the person
#   voices/<person>/*.m4a       that person's recorded clips, any number; calls and chat take turns
#
# Everything goes into the app's private storage. Nothing is uploaded anywhere.
source "$(dirname "$0")/_common.sh"
need_phone
SRC="${1:-$ROOT/my-family}"
[ -d "$SRC" ] || { echo "No folder at $SRC. Copy my-family.example to my-family and edit it." >&2; exit 1; }

STAGE="$(mktemp -d)"
trap 'rm -rf "$STAGE"' EXIT
# File names become lower case with underscores, the way the app looks them up.
norm() { printf '%s' "$1" | tr '[:upper:]' '[:lower:]' | sed -E 's/[^a-z0-9]+/_/g; s/^_+//; s/_+$//'; }

[ -f "$SRC/family.json" ] && cp "$SRC/family.json" "$STAGE/family.json"
if [ -d "$SRC/faces" ]; then
  mkdir -p "$STAGE/faces"
  for f in "$SRC"/faces/*; do
    [ -f "$f" ] || continue
    base="$(basename "$f")"; ext="$(printf '%s' "${base##*.}" | tr '[:upper:]' '[:lower:]')"
    case "$ext" in jpg|jpeg|png|webp) cp "$f" "$STAGE/faces/$(norm "${base%.*}").$ext" ;; esac
  done
fi
if [ -d "$SRC/voices" ]; then
  for d in "$SRC"/voices/*/; do
    [ -d "$d" ] || continue
    person="$(norm "$(basename "$d")")"
    mkdir -p "$STAGE/voices/$person"
    for f in "$d"*; do
      [ -f "$f" ] || continue
      base="$(basename "$f")"; ext="$(printf '%s' "${base##*.}" | tr '[:upper:]' '[:lower:]')"
      case "$ext" in m4a|mp3|ogg|wav|aac) cp "$f" "$STAGE/voices/$person/$(norm "${base%.*}").$ext" ;; esac
    done
  done
fi

if [ -z "$(ls -A "$STAGE")" ]; then echo "Nothing to send: $SRC has no family.json, faces or voices."; exit 0; fi
adb shell run-as "$PKG" mkdir -p files/family
# COPYFILE_DISABLE stops macOS tar from adding hidden "._" files.
(cd "$STAGE" && COPYFILE_DISABLE=1 tar -cf - .) | adb exec-in run-as "$PKG" tar -xf - -C files/family
adb shell am start -n "$PKG/.EntryActivity" >/dev/null
echo "Sent to the phone:"
(cd "$STAGE" && find . -type f | sed 's#^\./#  #' | sort)
