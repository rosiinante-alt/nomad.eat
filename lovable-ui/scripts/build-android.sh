#!/bin/zsh
# Builds the Lovable frontend into a static SPA and installs it into the
# Android app's assets. The frontend source is untouched; this only changes
# the build target (SPA + self-hosted fonts) for the on-device WebView.
set -e
cd "$(dirname "$0")/.."

npx vite build --config vite.config.android.ts

cd dist/client
# SPA entry: TanStack emits the shell as _shell.html; the WebView loads index.html.
mv _shell.html index.html
# Self-hosted fonts (no network dependency for the bistro typography).
python3 - <<'EOF'
import re
html = open("index.html").read()
html = re.sub(r'<link rel="stylesheet" href="https://fonts\.googleapis\.com[^>]*>',
              '<link rel="stylesheet" href="/fonts/fonts.css"/>', html)
open("index.html", "w").write(html)
EOF

# Install into the Android app assets.
# NOTE: aapt2 silently drops asset dirs whose name starts with "__" (like
# __l5e), so the images are installed as l5e-assets/ and the native handler
# remaps /__l5e/* -> l5e-assets/*. The URL the frontend sees is unchanged.
APP_ASSETS="../../../app/src/main/assets/web"
rm -rf "$APP_ASSETS"
mkdir -p "$APP_ASSETS"
cp -R . "$APP_ASSETS/"
rm -rf "$APP_ASSETS/__l5e"
if [ -d "__l5e" ]; then
  mkdir -p "$APP_ASSETS/l5e-assets"
  cp -R __l5e/. "$APP_ASSETS/l5e-assets/"
fi
echo "installed $(du -sh "$APP_ASSETS" | cut -f1) into $APP_ASSETS"
