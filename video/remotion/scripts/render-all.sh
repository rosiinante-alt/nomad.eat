#!/bin/bash
# Renders every GFX composition at 1080x1920 into out/, plus the offline-stamp
# PNG sequence used as an overlay. Idempotent: skips what already exists.
set -e
cd "$(dirname "$0")/.."
for c in Intro MultiLang DishSelection FirebaseArch ArchStrip StatCards CodeFlash EndCard Camera; do
  [ -f "out/$c.mp4" ] && { echo "skip $c"; continue; }
  npx remotion render src/index.ts "$c" "out/$c.mp4" | tail -1
done
mkdir -p stills
if ! ls stills/offline-stamp-*.png >/dev/null 2>&1; then
  npx remotion render src/index.ts OfflineStamp stills/offline-stamp-%04d.png --sequence --image-format=png | tail -1
fi
echo "GFX ready:"
ls -la out/*.mp4 stills/offline-stamp-0001.png 2>/dev/null