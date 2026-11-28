# MVP status — native Android build

The product design came from the React prototype (the ZIP); this is the native
Compose implementation of the same flow, wired to the real backend pipelines.

## Screens (all working)

| Screen | What it does | Backend |
|---|---|---|
| Home | Scan / demo entry, menu-language picker, on-device model status card, saved menus | `OnDeviceModel.status()`, `MenuDao.observeAll()` |
| Menu | Decoded dishes with translation, allergens, tick + quantity steppers | `MenuDecoder.decode()` / `Graph.ocr.recognize()` |
| Order | The composed order in the local language + romanization + English back-translation, total, order style | `OrderTemplates.composeOffline()` or `OrderComposer.compose()` |
| Speak | Speaks the order line by line, highlights the current line, timer, stop/replay | `OrderSpeaker.speak()` per segment |
| Show to waiter | Full-screen giant text of the order | — |
| Listen | On-device STT of the waiter's reply → translation → suggested response you can speak | `WaiterListener`, `ReplyInterpreter` |

## Two paths for composing the order (on-device-first)

1. **Offline templates (default for Japanese)** — `order/OrderTemplates.kt` builds
   the sentence locally with native counters (`ひとつ`, `ふたつ`…). No model call at
   all: instant, free, private, and it works on any phone, with or without a
   Gemini Nano device.
2. **Hybrid AI** — for every other language, `OrderComposer` runs Gemini Nano
   on-device and falls back to the cloud model. The badge shows which one answered.

## Badge contract

`ui/Connection.kt` mirrors the prototype's `connection.ts`: `cloud`, `on-device`,
`offline`, `syncing`. The UI observes `ConnectionStatus.state`, so the backend can
push a state (`ConnectionStatus.set(...)`) without any UI change.

## Verified

- `:app:testDebugUnitTest` — 16 tests green (order templates, totals, sentence
  splitting, badge routing, demo-menu integrity, prompts).
- `:app:assembleDebug` — builds an installable debug APK.

## Still open (next)

- Phrasebook screen (backend ready: `Graph.phraseTranslator`).
- Settings screen (spec in `docs/SETTINGS_PAGE.md`).
- CameraX preview instead of the system camera intent.
- Menu photo overlay boxes (data already ported in the prototype).
- Allergen segment injected into the spoken order.
