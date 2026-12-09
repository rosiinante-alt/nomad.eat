<img src="assets/icon.svg" width="64" height="64" alt="">

# nomad.eat

Offline Travel Companion & Menu Translator — built for #BuildHybridAI 2026 with
[Firebase AI Logic](https://firebase.google.com/docs/ai-logic) hybrid inference.

**The pitch:** point your camera at a menu in a language you can't read, tick
the dishes you want, press one button — your phone politely orders them out
loud in the local language and shows you on screen exactly what it's saying.
Works in airplane mode.

## How it works

| | On-device (offline) | Cloud fallback |
|---|---|---|
| Menu decoding | ML Kit OCR → Gemini Nano structured output, or the app's own layout decoder when the phone has no Nano | Gemini cloud model |
| Voice ordering | Platform TTS/STT → Gemini Nano composes the order | Gemini cloud model |
| Phrase translation | ML Kit Translate (59 languages) | — |

Every AI call runs with `InferenceMode.PREFER_ON_DEVICE` and the stable Gemini
Nano model profile: Gemini Nano is always attempted first, and Firebase cloud
AI is used only when the on-device model cannot answer. The app also exposes an
offline-only model for airplane-mode testing. Responses report which backend
answered, so the UI can badge the offline path.

## Quick start

```bash
cp app/google-services.example.json app/google-services.json   # then paste your console config
./gradlew :app:assembleDebug                                   # -> app/build/outputs/apk/debug/app-debug.apk
./gradlew :app:testDebugUnitTest                               # 42 tests
```

The app runs end to end without any account: scan (or open the sample menu),
tick dishes, press **Speak my order** — the phone reads the order out in the
restaurant's language while the text stays on screen.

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
```

- **MVP status (what works today):** docs/MVP.md
- **Hackathon compliance checklist:** docs/HACKATHON_COMPLIANCE.md
- **Backend API for your UI work:** docs/BACKEND_API.md
- **Frontend screen-by-screen spec:** docs/FRONTEND_SPEC.md
- **Settings page spec:** docs/SETTINGS_PAGE.md
- **Account and backup decision:** docs/ACCOUNT_AND_BACKUP_DECISION.md
- **Play/App Store readiness:** docs/STORE_GUIDELINES.md
- **Firebase console steps (yours to do):** docs/FIREBASE_SETUP.md
- **Build & run:** docs/BUILDING.md
- **Day-by-day plan:** docs/ROADMAP.md
