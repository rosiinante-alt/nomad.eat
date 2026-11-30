# nomad.eat video kit

Code-driven production kit for the 3-minute hackathon demo. All vertical 1080×1920 @30fps.
Plan: `docs/VIDEO_PLAN.md` · Script: `docs/VIDEO_SCRIPT.md` · Devpost text: `docs/DEVPOST_SUBMISSION.md`.

## Runbook

```bash
# 1. Record phone footage into clips/ (names from docs/VIDEO_SCRIPT.md §8):
#    B-ROLL-01/02, APP-01…APP-10  (AirPods? no — internal audio for APP-07/08)
#    adb -s RZCX21GFMXR shell screenrecord --size 1080x1920 /sdcard/APP-01.mp4
#    Grab the freeze frame:  ffmpeg -ss <t> -i clips/APP-07.mp4 -frames:v 1 stills/APP-07.jpg

# 2. GFX segments (idempotent — skips existing renders)
bash scripts/render-all.sh

# 3. Narration (macOS say → 21 wavs + manifest + SRT; only after VO text edits)
node vo/gen-vo.mjs

# 4. Caption PNGs (Remotion stills, one per sentence; after manifest changes)
node caps.mjs

# 5. Inventory check (what's still missing)
node scripts/build.mjs --check

# 6. Assemble the final video (placeholders for anything missing)
node scripts/build.mjs
```

Output: `out/nomad-eat-demo.mp4` — hard 175s (2:55), fails loudly over 180s.

## Layout

| Path | What |
|---|---|
| `src/brand.ts` | pine `#1E3B2A` / gold `#C9A15E` tokens, 1080×1920, safe zones |
| `src/assets.ts` | asset map → `staticFile('assets/…')` + artboard ratios |
| `public/` | `assets` → symlink to `../assets` (the video asset kit), `sentences` → symlink to `vo/sentences`. This is `publicDir`, set in `remotion.config.ts` |
| `src/compositions/` | Intro, MultiLang, DishSelection, FirebaseArch, ArchStrip, StatCards, CodeFlash, EndCard, Camera, OfflineStamp (alpha mov), Caption |
| `scripts/edl.json` | the locked 175s timeline — segments map to script §5 beats |
| `scripts/build.mjs` | conform → concat → VO mix → caption overlay → final mux |
| `scripts/render-all.sh` | renders every GFX composition |
| `vo/` | `gen-vo.mjs`, `manifest.json` (VO in-points), `caps.json`, `captions.srt`, `mix.wav`, `sentences/` |
| `stills/` | caption PNGs + `APP-07.jpg` freeze frame |
| `clips/` | your recorded footage (gitignored) |
| `out/` | GFX renders + final MP4 |

## Gotchas (learned the hard way)

- GFX compositions load PNGs from `video/assets` through `src/assets.ts` + the
  `public/assets` symlink. Rebuilding the kit (`../assets/render.sh`) needs no
  Remotion change; just re-render the composition.
- `CodeFlash` shows the real `HybridAi.kt:107–123` snippet with line 119
  (`InferenceMode.ONLY_ON_DEVICE`) highlighted. `InferenceMode.PREFER_ON_DEVICE`,
  used in older docs and voiceover, does not exist in the app.
- This ffmpeg has **no drawtext/subtitles** (no libass/freetype) → captions are PNG stills via `overlay`.
- Caption overlay inputs need `-loop 1 -framerate 30 -t 175` or later overlays in the chain never fire.
- Per-segment `enable=between(t,…)` windows are **segment-local**, not timeline-absolute.
- `npx remotion still src/index.ts Cap out.png --props='{"text":"…"}'` renders caption cards.
- Alpha overlays: `--codec=prores --prores-profile=4444` (the stamp), composited with `format=rgba`.
- If a beat runs long in the edit, cut silence — never a feature; the montage is the shock absorber.