#!/usr/bin/env bash
# Copies videos from a folder on the computer to the phone's "My videos".
#
#   scripts/videos.sh <folder>            copy as they are
#   scripts/videos.sh <folder> --shrink   first make phone-sized copies (needs ffmpeg);
#                                         a 4K clip becomes about a tenth of its size and
#                                         plays smoothly on a modest phone
#
# Your originals on the computer are never changed.
source "$(dirname "$0")/_common.sh"
need_phone
SRC="${1:-}"; [ -d "$SRC" ] || { echo "Usage: scripts/videos.sh <folder> [--shrink]" >&2; exit 1; }
DEST=/sdcard/Movies/90sPhone
adb shell mkdir -p "$DEST"

send=()
if [ "${2:-}" = "--shrink" ]; then
  need ffmpeg "Install ffmpeg, or run without --shrink."
  OUT="$(mktemp -d)"; trap 'rm -rf "$OUT"' EXIT
  while IFS= read -r -d '' f; do
    name="$(basename "${f%.*}").mp4"
    ffmpeg -v error -y -i "$f" \
      -vf "scale='if(gt(iw,ih),min(1280,iw),-2)':'if(gt(iw,ih),-2,min(1280,ih))',fps=30,format=yuv420p" \
      -c:v libx264 -preset veryfast -crf 23 -maxrate 3500k -bufsize 7000k \
      -c:a aac -b:a 128k -ac 2 -movflags +faststart -map_metadata -1 "$OUT/$name" </dev/null \
      && send+=("$OUT/$name") || echo "Skipped (could not convert): $f"
  done < <(find "$SRC" -maxdepth 1 -type f \( -iname '*.mp4' -o -iname '*.mov' -o -iname '*.mkv' -o -iname '*.webm' -o -iname '*.m4v' -o -iname '*.3gp' -o -iname '*.avi' \) -print0)
else
  while IFS= read -r -d '' f; do send+=("$f"); done < <(find "$SRC" -maxdepth 1 -type f \( -iname '*.mp4' -o -iname '*.mov' -o -iname '*.mkv' -o -iname '*.webm' -o -iname '*.m4v' -o -iname '*.3gp' -o -iname '*.avi' \) -print0)
fi

[ "${#send[@]}" -gt 0 ] || { echo "No videos found in $SRC."; exit 0; }
for f in "${send[@]}"; do adb push "$f" "$DEST/" >/dev/null; done
echo "Copied ${#send[@]} video(s) to $DEST."
