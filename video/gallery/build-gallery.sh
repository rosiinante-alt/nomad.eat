#!/bin/bash
# Build 3:2 gallery images for the project media upload form.
# Source: frames from video/nomad-eat-launch-2026.mp4 (1080x1920).
# Output: 1800x1200 JPEG, under 5 MB, cream brand paper background.
set -euo pipefail

cd "$(dirname "$0")"
F=_work/frames
OUT=upload
CREAM='#FBF5E9'
SHADOW='rgba(42,27,23,0.28)'

mkdir -p "$OUT"

pair() { # A B OUT
  magick -size 1800x1200 xc:"$CREAM" \
    \( -size 1800x1200 xc:none -fill "$SHADOW" -draw 'roundrectangle 243,60 867,1180 26,26' -blur 0x26 \) -compose over -composite \
    \( -size 1800x1200 xc:none -fill "$SHADOW" -draw 'roundrectangle 933,60 1557,1180 26,26' -blur 0x26 \) -compose over -composite \
    \( "$1" -resize x1110 \) -geometry +243+45 -compose over -composite \
    \( "$2" -resize x1110 \) -geometry +933+45 -compose over -composite \
    -strip -quality 92 -sampling-factor 4:2:0 "$3"
}

single() { # A OUT
  magick -size 1800x1200 xc:"$CREAM" \
    \( -size 1800x1200 xc:none -fill "$SHADOW" -draw 'roundrectangle 588,60 1212,1180 26,26' -blur 0x26 \) -compose over -composite \
    \( "$1" -resize x1110 \) -geometry +588+45 -compose over -composite \
    -strip -quality 92 -sampling-factor 4:2:0 "$2"
}

crop3x2() { # A Y OUT
  magick "$1" -crop 1080x720+0+"$2" +repage -resize 1800x1200 -unsharp 0x0.5+0.4+0.02 \
    -strip -quality 92 -sampling-factor 4:2:0 "$3"
}

pair   "$F/t18.jpg" "$F/u22.jpg" "$OUT/02-original-and-translated.jpg"
pair   "$F/t26.jpg" "$F/t30.jpg" "$OUT/03-every-dish-a-button.jpg"
pair   "$F/t38.jpg" "$F/t42.jpg" "$OUT/04-order-out-loud-spanish.jpg"
pair   "$F/w47.jpg" "$F/v57.jpg" "$OUT/05-japanese-and-french.jpg"
pair   "$F/t74.jpg" "$F/t64.jpg" "$OUT/06-allergies-and-waiter-view.jpg"
pair   "$F/t80.jpg" "$F/t84.jpg" "$OUT/07-travel-pack-and-journal.jpg"
pair   "$F/t88.jpg" "$F/s104.jpg" "$OUT/08-firebase-gateway.jpg"
pair   "$F/s100.jpg" "$F/s110.jpg" "$OUT/09-code-and-offline-ai.jpg"

crop3x2 "$F/t14.jpg"  560  "$OUT/01-hero-wordmark.jpg"
crop3x2 "$F/s120.jpg" 980 "$OUT/10-stats.jpg"
crop3x2 "$F/t132.jpg" 620  "$OUT/11-end-card.jpg"

ls -la "$OUT"
