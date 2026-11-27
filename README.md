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
| Menu decoding | ML Kit OCR → Gemini Nano structured output | Gemini cloud model |
| Voice ordering | Platform TTS/STT → Gemini Nano composes the order | Gemini cloud model |
| Phrase translation | ML Kit Translate (59 languages) | — |

Every AI call runs with `InferenceMode.PREFER_ON_DEVICE`: Gemini Nano handles
it when the device can, and the SDK falls back to the cloud Gemini model
otherwise. Responses report which backend answered, so the UI can badge the
offline path.

## Layout

```
app/src/main/java/eat/nomad/app/
├── ai/        Hybrid AI: model factory, prompts, MenuDecoder, OrderComposer, ReplyInterpreter
├── ocr/       Offline ML Kit menu OCR
├── speech/    TTS (OrderSpeaker) + on-device STT (WaiterListener)
├── translate/ Offline phrase translation fallback
├── data/      Room persistence for decoded menus
└── Graph.kt   Service locator — the backend entry points
```

- **Hackathon compliance checklist:** docs/HACKATHON_COMPLIANCE.md
- **Backend API for your UI work:** docs/BACKEND_API.md
- **Frontend screen-by-screen spec:** docs/FRONTEND_SPEC.md
- **Settings page spec:** docs/SETTINGS_PAGE.md
- **Account and backup decision:** docs/ACCOUNT_AND_BACKUP_DECISION.md
- **Play/App Store readiness:** docs/STORE_GUIDELINES.md
- **Firebase console steps (yours to do):** docs/FIREBASE_SETUP.md
- **Build & run:** docs/BUILDING.md
- **Day-by-day plan:** docs/ROADMAP.md
