#!/usr/bin/env bash
# Cut the real app take into the eight shots the launch film uses, as JPEG
# sequences at the film's own 1080x1920 / 30 fps. Remotion then renders a
# still per frame instead of seeking a video, which is ~10x faster and cannot
# drift: frame N of clip c1 is always the same pixel.
#
#   bash scripts/extract-clips.sh
#
# Source: video/onboarding_all.mp4 — 1440x3120, 30 fps, one continuous take.
# Crop: 1440x2560 at y=280 (the status bar), scaled to 1080x1920.
set -euo pipefail
cd "$(dirname "$0")/../.."
SRC=onboarding_all.mp4
OUT=remotion/public/app/clips

clip() { # name start duration
  mkdir -p "$OUT/$1"
  ffmpeg -y -v error -ss "$2" -t "$3" -i "$SRC" \
    -vf "crop=1440:2560:0:280,scale=1080:1920,fps=30" -q:v 3 \
    "$OUT/$1/f%04d.jpg"
}

clip c1 7.47 12.90   # chapter I — original, then translated
clip c2 25.60 13.45  # chapter IV — Spanish, karaoke
clip c3 43.00 7.85   # Japanese
clip c4 55.80 8.25   # French
clip c5 66.40 4.05   # waiter view
clip c6 72.20 6.75   # allergies, live French preview
clip c7 79.50 4.65   # the Spain travel pack
clip c8 84.20 3.65   # bon appétit → journal

for d in "$OUT"/c*; do printf '%s %s frames\n' "$(basename "$d")" "$(ls "$d" | wc -l | tr -d ' ')"; done
