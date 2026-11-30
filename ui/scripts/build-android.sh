#!/bin/zsh
# Builds the web UI into a static SPA and installs it into the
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

# Install into the Android app assets. The menu photos live under
# public/menu-assets/ (a plain asset dir — aapt2 drops any leading "__").
APP_ASSETS="../../../app/src/main/assets/web"
rm -rf "$APP_ASSETS"
mkdir -p "$APP_ASSETS"
cp -R . "$APP_ASSETS/"
echo "installed $(du -sh "$APP_ASSETS" | cut -f1) into $APP_ASSETS"
