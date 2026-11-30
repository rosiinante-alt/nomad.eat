#!/usr/bin/env python3
"""
Regenerate app/src/main/assets/web/index.html from the built web bundle.

The build (ui/dist/client, or .output/public from older runs) is the
source of truth for the asset files; the HTML shell carries the hashed
filenames. We take the shell from the currently deployed index.html and swap in
the current hashes, replacing the Google Fonts link with the bundled
/fonts/fonts.css so the app works offline.
"""
import pathlib
import re
import shutil
import sys

ROOT = pathlib.Path(__file__).resolve().parent
# The android config (vite.config.android.ts) emits to dist/client; earlier
# runs of the hosting config emitted .output/public. Take whichever is newest.
CANDIDATES = [ROOT / "ui/dist/client", ROOT / "ui/.output/public"]
BUILD = max(
    (p for p in CANDIDATES if (p / "assets").is_dir()),
    key=lambda p: (p / "assets").stat().st_mtime,
    default=CANDIDATES[0],
)
ASSETS = ROOT / "app/src/main/assets/web"
TEMPLATE = ASSETS / "index.html"

public_assets = BUILD / "assets"
if not public_assets.is_dir():
    sys.exit(f"no build output at {public_assets} — run npm run build in web-ui")

names = sorted(p.name for p in public_assets.iterdir() if p.is_file())
by_kind = {}
for n in names:
    m = re.match(r"(index|routes|styles)-[A-Za-z0-9_-]+\.(js|css)", n)
    if m:
        by_kind[m.group(1)] = n
if not {"index", "routes", "styles"} <= set(by_kind):
    sys.exit(f"unexpected asset set: {names}")

if not TEMPLATE.is_file():
    sys.exit("no index.html shell to work from")
shell = TEMPLATE.read_text()

# Replace each hashed reference with the file the current build produced.
# The order matters: styles and routes first, then index.
for kind in ("styles", "routes", "index"):
    pattern = re.compile(rf"assets/{kind}-[A-Za-z0-9_-]+\.(js|css)")
    shell, n = pattern.subn(f"assets/{by_kind[kind]}", shell)
    if n == 0:
        sys.exit(f"no {kind} reference found in the shell — refusing to guess")

# Offline fonts: the bundled stylesheet stands in for the Google Fonts link.
shell = re.sub(
    r'<link rel="stylesheet" href="https://fonts\.googleapis\.com[^"]*"[^/]*/>',
    '<link rel="stylesheet" href="/fonts/fonts.css"/>',
    shell,
)

if "fonts.googleapis.com/css" in shell:
    sys.exit("Google Fonts link survived — index.html would need the network")

# Publish the built bundle into the app assets.
(ASSETS / "assets").mkdir(parents=True, exist_ok=True)
for p in public_assets.iterdir():
    if p.is_file():
        shutil.copy2(p, ASSETS / "assets" / p.name)

# Menu photos live under /menu-assets and are referenced by the bundle.
for src in (BUILD / "menu-assets",):
    if src.is_dir():
        shutil.copytree(src, ASSETS / "menu-assets", dirs_exist_ok=True)


# Drop stale asset files the new build no longer produces.
for p in (ASSETS / "assets").iterdir():
    if p.is_file() and p.name not in names:
        p.unlink()

TEMPLATE.write_text(shell)
print("index.html -> " + ", ".join(by_kind[k] for k in ("index", "routes", "styles")))
