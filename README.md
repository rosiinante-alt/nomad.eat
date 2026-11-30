<img src="assets/icon.svg" width="64" height="64" alt="">

# nomad.eat

**Before you demo — if the phone stays silent, Google TTS may be disabled.** Enable it:

1. **Settings → Apps → ⋮ Show system apps**
2. Find **Speech services by Google**
3. Tap **Enable**

Without it the order screen shows the text but the phone speaks nothing.

[![License: Apache 2.0](https://img.shields.io/badge/license-Apache--2.0-blue.svg)](LICENSE)
![Platform: Android](https://img.shields.io/badge/platform-Android-3ddc84.svg)
![AI: Firebase AI Logic](https://img.shields.io/badge/AI-Firebase%20AI%20Logic-ffca28.svg)

Offline Travel Companion & Menu Translator — built for **#BuildHybridAI 2026** with
[Firebase AI Logic](https://firebase.google.com/docs/ai-logic) hybrid inference.

**The pitch:** point your camera at a menu in a language you can't read, tick
the dishes you want, press one button — your phone politely orders them out
loud in the local language and shows you on screen exactly what it's saying.
Works in airplane mode.

- **Repo:** https://github.com/rosiinante-alt/nomad.eat (this is the canonical URL; the old `nomayd` name redirects)
- **Demo video (2:16, English):** `video/nomad-eat-launch-2026.mp4` in this repo — YouTube link is on the Devpost entry
- **License:** [Apache-2.0](LICENSE)

## How it works

| | On-device (offline) | Cloud (online) |
|---|---|---|
| Menu decoding | ML Kit OCR → the app's own layout decoder, no network; Gemini Nano structured output on the offline AI path | Gemini via Firebase AI Logic |
| Voice ordering | Platform TTS/STT → deterministic Japanese templates (no model call) | Gemini composes the order through the same gateway |
| Phrase translation | ML Kit Translate (59 languages) | — |

Every AI call goes through one factory in
[`HybridAi.kt`](app/src/main/java/eat/nomad/app/ai/HybridAi.kt): `cloudModel()` for the
Firebase AI Logic path (App Check on every call, KSP-generated schemas), and
`offlineModel()` pinned to `InferenceMode.ONLY_ON_DEVICE` for airplane mode.
A scan takes the cloud path when there is internet and falls through to the
on-device decoder on any failure, so the menu always appears. Responses report
which backend answered, so the UI can badge the offline path.

The Firebase AI Logic dependency is not just named in this README — it is
imported and called at runtime: `com.google.firebase.ai.GenerativeModel` /
`Firebase.ai(...)` in `HybridAi.kt`, and `generateObject(...)` in
`MenuDecoder.kt`, `OrderComposer.kt` and `ReplyInterpreter.kt`. App Check is
installed in [`NomadEatApp.kt`](app/src/main/java/eat/nomad/app/NomadEatApp.kt)
(Debug provider for debug builds, Play Integrity for release builds).

## Quick start

Requirements: Android Studio (or JDK 17 + Android SDK 35), and a device/emulator
running Android 8.0 (API 26) or newer.

```bash
cp app/google-services.example.json app/google-services.json   # then paste your console config
./gradlew :app:assembleDebug                                   # -> app/build/outputs/apk/debug/app-debug.apk
./gradlew :app:testDebugUnitTest                               # run the unit test suite
```

The app runs end to end without any account: scan (or open the sample menu),
tick dishes, press **Speak my order** — the phone reads the order out in the
restaurant's language while the text stays on screen.

Firebase AI Logic configuration (project, App Check provider and debug token)
is documented step by step in [`docs/FIREBASE_SETUP.md`](docs/FIREBASE_SETUP.md).
The real `google-services.json` is intentionally git-ignored; the repo ships a
clearly-marked example so a fresh clone compiles. Cloud AI needs your own
Firebase project (or the submitter's APK); the offline path needs nothing.

If you build your own release, put the keystore path and passwords in
`local.properties` (git-ignored) or environment variables — see
[`docs/BUILDING.md`](docs/BUILDING.md). Debug builds need no keystore.

## Layout

```
app/src/main/java/eat/nomad/app/
├── ai/        Hybrid AI: model factory, prompts, MenuDecoder, OrderComposer, ReplyInterpreter
├── ocr/       Offline ML Kit menu OCR
├── speech/    TTS (OrderSpeaker) + on-device STT (WaiterListener)
├── translate/ Offline phrase translation fallback
├── order/     Deterministic offline order templates (native counters, price totals)
├── ui/        Compose screens + connection badge (on-device / cloud / offline / syncing)
├── data/      Room persistence for decoded menus, sample menu data
└── Graph.kt   Service locator — the backend entry points

ui/            React + TanStack web UI rendered inside the WebView
               (static build installed into app/src/main/assets/web)
```

- **MVP status (what works today):** docs/MVP.md
- **Hackathon compliance checklist:** docs/HACKATHON_COMPLIANCE.md
- **Backend API for your UI work:** docs/BACKEND_API.md
- **Frontend screen-by-screen spec:** docs/FRONTEND_SPEC.md
- **Settings page spec:** docs/SETTINGS_PAGE.md
- **Account and backup decision:** docs/ACCOUNT_AND_BACKUP_DECISION.md
- **Play/App Store readiness:** docs/STORE_GUIDELINES.md
- **Firebase console steps:** docs/FIREBASE_SETUP.md
- **Build & run:** docs/BUILDING.md
- **Day-by-day plan:** docs/ROADMAP.md

## License

Apache License 2.0 — see [LICENSE](LICENSE). Copyright 2026 nomad.eat contributors.

This project was built during the #BuildHybridAI 2026 submission window (first
commit November 2026). Firebase AI Logic, ML Kit, Kotlin, Jetpack Compose, Room
and Gradle are used under their respective licenses.
