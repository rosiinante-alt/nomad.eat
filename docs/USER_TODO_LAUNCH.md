# nomad.eat — what only you can do (launch film)

**Deadline:** Mon Nov 30, 2026, 2:00 PM PT = **Tue Dec 1, 3:30 AM IST**
**Submit by 2:00 AM IST** — that leaves 90 minutes for the Devpost form to misbehave.

Final film: `video/nomad-eat-launch-2026.mp4` — 1080×1920, 30 fps, **2:16.4**, H.264 + AAC,
faststart, −16.8 LUFS.
Posters: `video/nomad-eat-launch-poster.jpg` (1080×1920) and
`video/nomad-eat-launch-poster-wide.jpg` (1280×720, use this for YouTube/Devpost thumbs).
Gallery frames: `video/film-stills/still-40.jpg` (Spanish karaoke), `still-68.jpg` (listen),
`still-82.jpg` (travel pack), `still-90.jpg` (Firebase gateway), `still-131.jpg` (end card).
Script (if judges ask): `docs/SCRIPT_LAUNCH_2026.md`.

---

## 1. Put the film on YouTube (10 min) — you only

Devpost does not host video; it wants a link. Only you can upload to your channel.

1. youtube.com → Create → Upload video → `video/nomad-eat-launch-2026.mp4`
2. Title: `nomad.eat — order any menu, in any language, out loud, even offline`
3. Visibility: **Unlisted** is fine (Devpost judges can open the link), or Public if you want it on the channel. Not Private.
4. Description (paste):
   ```
   Point your camera at a menu you can't read. Tick the dishes. Your phone
   orders them out loud, politely, in the local language — in airplane mode.

   ML Kit OCR → Gemini Nano on-device → Firebase AI Logic hybrid gateway,
   with App Check, one schema, one policy, and an honest on-device / cloud /
   offline badge on every answer. 59 languages, a $200 phone, zero bars.

   Built for #BuildHybridAI 2026. Open source, Apache 2.0:
   github.com/rosiinante-alt/nomad.eat
   ```
5. Wait for processing, then **copy the watch URL** into the Devpost form.

> If YouTube's copyright check flags anything: the only audio is a licensed
> ElevenLabs voice plus the phone's own TTS. There is no music bed.

---

## 2. Devpost submission (20 min) — you only

The copy is already written in `docs/DEVPOST_SUBMISSION.md` (Inspiration → What it does
→ How we built it → Challenges → Accomplishments → What we learned → What's next).

- **Project name:** `nomad.eat — order any menu, in any language, out loud, even offline`
- **Tagline:** the one-liner at the top of the doc.
- **Video:** the YouTube URL from step 1.
- **Built with:** `Kotlin`, `Jetpack Compose`, `Android WebView`, `Firebase AI Logic`,
  `Gemini Nano`, `Gemini`, `ML Kit (OCR / Translate / Speech)`, `Room`, `KSP`, `GitHub`.
- **"Try it out" links:** repo URL + (optional) Play Store internal-testing link.
- **Thumbnail:** `video/nomad-eat-launch-poster-wide.jpg` (1280×720). The portrait
  `nomad-eat-launch-poster.jpg` is fine too, but the wide one will not get cropped.
- **Gallery images:** the five frames in `video/film-stills/` if the form asks — Spanish
  order screen, listen card, travel pack, Firebase gateway, end card.

**Copy accuracy — already patched, nothing for you to edit:**

- `docs/DEVPOST_SUBMISSION.md`, `README.md` and `docs/HACKATHON_COMPLIANCE.md` no longer
  claim `InferenceMode.PREFER_ON_DEVICE` (a symbol that does not exist in this repo).
  They now show the real policy: `cloudModel()` on the Firebase AI Logic path, and
  `offlineModel()` pinned to `InferenceMode.ONLY_ON_DEVICE` (`HybridAi.kt:119`) for
  airplane mode. If the Devpost form asks for a code sample, paste the `offlineModel()`
  block from `docs/DEVPOST_SUBMISSION.md`.
- One nuance worth knowing for Q&A: the offline *scan* path deliberately uses the app's
  deterministic layout decoder (instant, no AICore download); Gemini Nano answers through
  `offlineModel()` when an offline AI call is made (e.g. order composition). Say
  "on-device path" rather than "Nano read this menu offline" if a judge asks to see the
  code path live. The badges in the footage are real: they come from
  `response.inferenceSource`.

---

## 3. Repo access (2 min) — already done, just confirm

`github.com/rosiinante-alt/nomad.eat` is **public** with the Apache-2.0 license and 26 commits.
Nothing to do unless you want judges to see the film repo too — `video/` is currently
untracked in the working tree. If you want it published, commit and push before the deadline
(or say the word and I'll stage just the film sources).

---

## 4. Device rehearsal (20 min) — you only

The film makes claims your phone has to back up if a judge asks for a live demo.

- [ ] Open the app → Settings → Gemini Nano: confirm **downloaded + warmed up**
- [ ] One cloud scan with Wi-Fi on → badge reads **Cloud**
- [ ] Airplane mode on → one scan → badge reads **On-device** or **Offline**
- [ ] Spanish order → "Hear it" speaks → karaoke highlight tracks the voice
- [ ] Japanese order → native counters, correct total
- [ ] Waiter view opens and returns without restarting the order
- [ ] Battery > 60%, screen brightness up, do-not-disturb on
- [ ] **Record a 60-second screen capture as a fallback** in case the venue Wi-Fi or
  AICore misbehaves during judging

---

## 5. Watch the cut once, at full volume (5 min) — you only

You are the last line of defence on claims. Three numbers appear on screen:
**1.4 billion travelers**, **59 languages**, **$200 phones**. All three are sourced, but
if you are not comfortable defending any of them in a Q&A, tell me now and I'll re-cut
that line — it is one text change and a 7-minute render.

Also check: the film shows your real app, recorded today, in one take. No old footage.

---

## 6. Voice licensing decision (2 min) — you only

The narration is ElevenLabs (premade voice "Eric", `eleven_multilingual_v2`). On the
**free tier** that audio is for non-commercial use; a hackathon submission is a grey area.
Options, in order of effort:

1. Leave it and note "narration: ElevenLabs" in the video description (most hackathons don't care).
2. Upgrade for one month before you upload, then re-download the same lines (no re-render needed —
   the mp3s are already in `video/remotion/public/vo/`).
3. Worst case, record the script in your own voice — `docs/SCRIPT_LAUNCH_2026.md` is
   written to be read aloud in ~9 minutes of takes.

---

## 7. Tell people (10 min) — you only

Post the YouTube link (or a 30-second excerpt — the ES order screen at 0:33 is the hook),
tag the hackathon, and mention "works in airplane mode". Judges often look at the social
post before the Devpost page.

---

## What I would not touch now

- Adding a music bed. There is no licensed track in the repo and a generated one would
  fight the voice. The film is intentionally VO-led and holds on its own.
- Re-recording footage. The one-take tour is the strongest thing in the cut; more takes
  would only add risk.
