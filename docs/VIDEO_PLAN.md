# nomad.eat — Hackathon Video Plan (ASAP)

**Script:** [VIDEO_SCRIPT.md](./VIDEO_SCRIPT.md) — read that for *what* the video says; this doc is *how we ship it*.

## The clock

| | |
|---|---|
| Now | Mon Nov 30, ~08:30 IST / Sun Nov 29, ~19:00 PT |
| **Deadline** | **Mon Nov 30, 2:00 PM PT** (Tue 01:30 IST) — Devpost |
| Submit target | Mon 11:00 PT / Mon 23:30 IST (**3h before the deadline**) |
| Total runway | ~17.5h |

Everything is sequenced so you are never waiting on me, and I am never waiting on you.

## Phase plan

| Phase | When (IST) | When (PT) | Owner | Output |
|---|---|---|---|---|
| **P0** Build & verify on device | 08:30–10:30 | 19:00–21:00 | You (commands below) | Verified badges (✈ + ☁), working TTS/STT, printed menu prop |
| **P1** Production kit | 09:00–14:00 | 19:30–01:30 | Me | `video/` template kit, VO track, ffmpeg pipeline, Devpost text |
| **P2** Record | 14:00–16:00 | 01:30–03:30 | You | 13 clips per script §8 |
| **P3** Edit & review | 16:00–21:00 | 03:30–08:30 | Me + one review pass from you | Final 2:55 MP4 |
| **P4** Publish & submit | 21:00–23:00 | 08:30–10:30 | You (upload) | Public YouTube link + Devpost entry submitted |

## P0 — Build & verify (do first, ~2h)

Why first: the video is only footage — if the app misbehaves on the demo device, no edit saves it. These are acceptance gates, not chores.

```bash
# 0.1  Web UI → WebView bundle (the APK embeds this)
cd lovable-ui && npm run build

# 0.2  Confirm the bundle actually landed where the WebView loads it
ls -la ../app/src/main/assets/web/index.html   # expect today's date

# 0.3  Build the APK (homebrew JDK — no system java on this Mac)
cd .. && JAVA_HOME=/opt/homebrew/opt/openjdk ./gradlew :app:assembleDebug

# 0.4  Install — keep data so the App Check debug token survives
export PATH=$PATH:~/Library/Android/sdk/platform-tools
adb -s RZCX21GFMXR install -r app/build/outputs/apk/debug/app-debug.apk
```

**Skip 0.2–0.4 if nothing in `lovable-ui/src` changed since the current install** — check with `git status`. The device already runs a build from today 07:55 (HEAD = commit `0a881b1`, 07:39), so the likely answer is "only reinstall if the web bundle is stale."

Then the five acceptance gates, in order (each is cheap; stop and fix on failure):

1. **✈ Offline decode.** Settings → model status must read **Available** (if Downloadable: connect Wi-Fi once, tap download). Airplane mode ON → open the Tokyo menu via camera scan of the print, or gallery → dish pills appear, badge reads **"Offline · on-device"**.
2. **☁ Cloud decode.** Airplane OFF, same printed menu, fresh scan (delete it from the journal first) → badge reads **"Cloud"**. *If this fails: the 07:42 reinstall minted a new debug token.* Fix: `adb logcat | grep -i "app check"` → the app prints its debug token → register it in Firebase console → App Check → repeat gate 2. Budget 30 min; this is the single console-side risk.
3. **Speak works.** Cart the three Beat-C dishes → **Speak my order** → Japanese TTS audible, karaoke text advancing. (Commit `8ddcb9c` fixed Samsung silence; if silent, the installed build predates it — rebuild/install and retest.)
4. **Listen works.** Hold-to-listen, speak the scripted waiter line (§8 of the script) → English + reply chips.
5. **Print prop.** Tokyo menu printed on A4, photographed from ~30 cm: decode produces pills. If glare kills it, reprint matte or use gallery import (fallback is in the script's contingency table).

**Do not record anything before all five gates pass.** Gates 1–2 are the pass/fail evidence for requirement #5; gates 3–4 are the app's differentiator.

## P1 — Production kit (me, runs in parallel with your P0)

On "skills/extensions/templates": there is no video skill in this harness (I checked the tool catalog — browser/opencode/report only), so we own the template layer. It lands as code, versioned, re-renderable — better than an After Effects template you'd hand-tweak under deadline:

```
video/                        # new, additive — nothing in app/ or lovable-ui/ touched
├── remotion/                 # code-driven video = our template kit (React → MP4)
│   ├── compositions/         # Intro, Scan, Voice, Hybrid, Impact, Outro (one per beat)
│   └── components/           # BadgeChip, ArchStrip (vertical), CodeFlash, StatCards,
│                             # MenuMontage, EndCard, CaptionTrack, SafeZones
├── brand.ts                  # pine #1E3B2A · gold #C9A15E · cream (from assets/brand)
├── vo/                       # narration wav (macOS `say`) + per-beat cut points
└── scripts/                  # ffmpeg: conform, mix, captions, final mux
```

**Format: 1080×1920 vertical (9:16).** The phone screen *is* the video — clips play full-bleed; GFX layers into the top/bottom safe zones (captions bottom third, badges top). All diagrams are redesigned vertical: the architecture strip is a stacked flow (OCR → Nano/cloud → Room → TTS/STT, top to bottom), the code flash is a single centred card, stat cards stack in a column, end card is a vertical lockup. This is the native format for app demos on judges' phones.

Pipeline: `conform` (phone clip → 1080×1920, 30fps, full-bleed) → `mix` (VO + internal audio from APP-07/08, loudness-normalized) → `overlay` (GFX segments + caption PNGs from `caps.mjs` + the alpha offline-stamp) → `export` 1080×1920 h264, **hard 2:55**.

Note: this Mac's ffmpeg (9.0.2, homebrew) has **no drawtext/subtitles filter** (no libass/freetype), so captions are Remotion-rendered transparent PNG stills composited with the plain `overlay` filter (`vo/captions.srt` still exists — upload it to YouTube for its own captions track). Everything is EDL-driven: `scripts/edl.json` (locked 175s) + `vo/manifest.json` (VO in-points) + `vo/caps.json` (caption windows) → `node scripts/build.mjs`. Missing clips fall back to pine placeholders so the whole pipeline runs before record day.

VO: your voice if you'll record ~4 minutes of narration (best); otherwise macOS `say -v Samantha` as a clean fallback. Music: optional quiet bed, VO-led mix either way.

I also draft the Devpost text description (skeleton is in `docs/HACKATHON_COMPLIANCE.md`) so P4 is copy-paste only.

## P2 — Record (last step, you, ~90 min)

Shot list, device state, and scripted waiter line: **VIDEO_SCRIPT.md §8**. Rules: record every CLIP before you edit anything; two takes of APP-07/08 (audio clips); check the badge state in each take (airplane ON for APP-01…08).

## P3 — Edit & review (~3–5h wall clock, mostly me)

1. I conform + cut to the script's timecodes, VO recorded to the same marks.
2. First pass shipped to you as a review link; you mark only *factual* errors (wrong badge, wrong dish) — not taste.
3. One fix round. Second pass is final.
4. `ffprobe` duration check ≤ 3:00 (target 2:55) → done.

## P4 — Publish & submit (~2h)

1. Upload to YouTube as **Public** (title: *"nomad.eat — order any menu, out loud, offline — Firebase Hybrid AI Hackathon"*). Optionally upload `video/remotion/vo/captions.srt` as the caption track.
2. Devpost entry: paste description (I draft), repo `github.com/rosiinante-alt/nomayd`, video link. Entry must state it was built fresh during the contest window (commits Nov 20–30) and name the Apache-2.0 license.
3. Submit by **Mon 11:00 PT**. Keep the Devpost "edit submission" window in mind — submit early, polish after if the portal allows.

## Risk register

| Risk | Likelihood | Mitigation |
|---|---|---|
| App Check debug token died with the 07:42 reinstall → no ☁ badge | Medium | P0 gate 2 + 30-min console fix; emulator cloud footage as last resort |
| Beat B camera decode flaky (lighting/glare) | Medium | Verify the print before record day; gallery-import fallback ready |
| VO pace overruns beats | Medium | Montage is the shock absorber; cut silences, never features |
| YouTube processing delay at deadline | Low | Upload ≥ 60 min before deadline |
| Scope creep (re-record, re-render loops) | Medium | Two-take rule in P2; one review round in P3 |
| Accidentally broke Lovable-managed zone | Low | Everything I create is additive: `docs/`, `video/` only |