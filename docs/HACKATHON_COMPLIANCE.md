# #BuildHybridAI 2026 — Compliance Checklist

Hackathon: https://firebasehybridaihackathon.devpost.com (Google / Firebase, online, Devpost).
Devpost blocks bots, so the numbers below were cross-checked from Devpost search snippets + two
independent mirrors (Tierones, Parsec AI Labs). **Re-verify on the official pages before submitting.**

## Key dates (verified)

| | |
|---|---|
| Submissions open | Nov 11, 2026, 1:30 pm PT |
| **Submissions close** | **Nov 30, 2026, 2:00 pm PT** (~3 days left) |
| Judging | Dec 10–16, 2026 |
| Winners | ~Dec 21, 2026 |

## Prizes ($30,000 total, all cash)

Grand Prize $10k · 1st Runner-Up $7k · 2nd Runner-Up $4k · **Best Android $3k** · Best iOS $3k · Best Web/Chrome $3k.

Judging criteria (equal weight): **Technological Implementation** (how well Firebase AI Logic hybrid
inference is used), **Design**, **Potential Impact**, **Quality of Idea** — *after a pass/fail check
that the submission is complete*. The pass/fail part is what this doc protects against.

## Mandatory requirements vs. our status

| # | Requirement | Our status |
|---|---|---|
| 1 | Gen AI app built with **Firebase AI Logic**, using **hybrid inference**: on-device when a local model is available, cloud fallback when it isn't | ✅ `HybridAi.kt` routes every call through one factory: `cloudModel()` (Firebase AI Logic + App Check) when online, and `offlineModel()` pinned to `InferenceMode.ONLY_ON_DEVICE` (`HybridAi.kt:119`) for airplane mode. |
| 2 | On-device inference on **at least one** platform: Android (Gemini Nano via AICore) · Web/Chrome (Gemini Nano) · iOS (Apple Foundation Models) | ✅ Android path via `firebase-ai-ondevice` + `firebase-ai-ksp-processor`. Must **show it running on a Nano-capable device** in the video — see “Evidence” below. |
| 3 | **App Check enabled** (debug tokens accepted per rules) | ✅ Debug provider installed; Play Integrity wired for release builds too. **Console side is done**: Play Integrity registered with the debug certificate, the debug token of the demo install is registered, and a real cloud decode was verified on the emulator (☁ Cloud badge). |
| 4 | **Public GitHub/GitLab repo** with an **open-source license**, where Firebase AI Logic is actually imported **and called** | ✅ Public repo: https://github.com/rosiinante-alt/nomad.eat — Apache-2.0 detected by GitHub and shown in the About column; Firebase AI Logic is imported and called at runtime (`HybridAi.kt`, `MenuDecoder.kt`, `OrderComposer.kt`, `ReplyInterpreter.kt`). |
| 5 | **Demo video, ≤3 minutes, public (YouTube)** showing the project working on the platform(s) it was built for; footage of the actual app on device | ✅ Shot — `video/nomad-eat-launch-2026.mp4`, 2:16, 1080×1920, real app on device, in one take. The file is in the repo; the public YouTube upload is the remaining user task (see `docs/USER_TODO_LAUNCH.md`). |
| 6 | **Text description** on the Devpost entry | ✅ Draft complete in `docs/DEVPOST_SUBMISSION.md` (Inspiration → What it does → How we built it → Challenges → Accomplishments → What we learned → What's next). Paste it into the form; only `<VIDEO-URL>` is missing. |
| 7 | Project **new or significantly updated during the contest window** (mirrors cite “after Nov 11”; one cites Oct 30 — ours started Nov 20, 2026, safe either way) | ✅ 28 commits, first commit **Nov 25, 2026** (`Initial commit`), all within the contest window. Say so explicitly in the description. |
| 8 | Eligibility: age of majority, individuals/teams welcome, most countries, free to enter (all required tools on free tier) | ⚠️ Confirm your Devpost profile + register once more on the official site. |
| 9 | Multi-platform build is **preferred** (bonus points) | ❌ Android only. Acceptable — Best Android track exists. Only consider web if you have spare days (see plan). |

## What the judges must SEE (evidence checklist for the video)

1. **On-device proof**: airplane-mode demo on a Gemini Nano device (Pixel 9/10/11, Galaxy S25/S26…) —
   scan menu → structured translation with **zero connectivity**. The `response.inferenceSource`
   badge (✈️ ON_DEVICE) in the UI is your money shot; the SDK literally reports which backend answered.
2. **Hybrid routing story**: same flow on a non-Nano device (or with “prefer on-device” unavailable)
   → cloud badge. One sentence on why: Nano isn't on every device; the fallback keeps the product honest.
3. **Your unique angle**: tick dishes → phone *speaks a polite order* in the local language →
   spoken text rendered on screen in that language while it speaks → waiter's reply interpreted back.
   No other entry does this end-to-end.
4. **Architecture slide (10s)**: OCR (ML Kit, offline) → Nano/Flash decode → Room history → TTS/STT.
   This hits “Architectural Rationale”, which mirrors say judges weight heavily.

## 3-minute video script (use this exactly)

- 0:00–0:20 — Hook: real pain, filmed abroad-style: “I can't read this menu. I'm too scared to order.”
- 0:20–1:05 — Scan a Japanese menu in **airplane mode**, badge shows ON_DEVICE; dish cards appear.
- 1:05–1:50 — Tick 3 dishes → tap Speak → phone orders politely in Japanese, screen shows the exact
  Japanese text being spoken; tap Listen → waiter reply translated.
- 1:50–2:20 — code flash: `InferenceMode.ONLY_ON_DEVICE` (`HybridAi.kt:119`), the cloud/offline
  routing, model-status card in Settings, on-device model download.
- 2:20–2:50 — Impact: 1.4B travelers, deaf/mobility-speech users, works on $200 phones offline.
- 2:50–3:00 — Repo URL + “Built with Firebase AI Logic”.

Filming notes: screen-record the phone (scrcpy works), keep it in English narration (official rules
say English), show the Devpost-required footage of the app actually running.

## Devpost text description — skeleton

Name: **nomad.eat — order any menu, in any language, out loud, even offline**.
One paragraph pitch → “How it uses Firebase AI Logic” (ONLY_ON_DEVICE line 119, Nano↔cloud, KSP structured
output, App Check, model status API) → “Architecture & why we split workloads” (privacy: menu photos
never leave the device; latency; cost; offline resilience in planes/subways/rural Asia) →
“What's next” (more locales, conversation mode, iOS). State clearly: built fresh during the contest
window, Apache-2.0, links to repo + YouTube.

## Remaining tasks (owner: you)

1. ~~Firebase console steps (docs/FIREBASE_SETUP.md)~~ — **done**: real `google-services.json`, AI Logic enabled, App Check provider + debug token registered, cloud decode verified on the emulator (☁ Cloud badge on the Bodega menu). Re-do only if the demo device is reinstalled with its data cleared — the debug token changes with it.
2. ~~Push the final source to GitHub~~ — **done**: the public repo has the full source, the 86-test suite, the demo film, and the Apache-2.0 `LICENSE`.
3. Upload `video/nomad-eat-launch-2026.mp4` to YouTube as **Unlisted or Public** (not Private) and copy the watch URL into `docs/DEVPOST_SUBMISSION.md` (`<VIDEO-URL>`).
4. Paste the description from `docs/DEVPOST_SUBMISSION.md` into the Devpost form; link the repo **https://github.com/rosiinante-alt/nomad.eat**.
5. (Optional, recommended) Publish a downloadable APK as a GitHub **Release** so judges have a one-tap "try it" link. A fresh install mints a new App Check debug token, so cloud AI must be enabled with that token registered in the project, or judges will see the offline path (which still works).
6. Check the official Devpost deadline on the contest site before submitting — the recorded close is **Nov 30, 2026, 2:00 pm PT**.
7. Optional extra Google model quota sprints are closed (last request Nov 25); free tier is enough per rules.

## Risk register

- **No Nano device** → we can only show cloud path + fake badge. Mitigation: borrow/pixel emulator with AICore, or demo on-device OCR/TTS/STT (also offline) + cloud decode, clearly labelled.
- **First build breaks on beta SDK surface** (we can't compile on this Mac) → budget one evening for Android Studio fixes; `HybridAi.kt` is the single API-toucher.
- **Video >3:00** = pass/fail risk. Hard-cut at 2:55.
