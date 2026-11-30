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

- `:app:testDebugUnitTest` — 86 tests green (order templates, totals, sentence
  splitting, badge routing, demo-menu integrity, AI error messages, prompts,
  the offline decoder's generality over 8 menus, the cloud-model policy and the
  naming of a scanned menu).
- `:app:assembleDebug` — builds an installable debug APK.
- **Back-tested on an Android 17 emulator (API 37), full flow, no crashes:**
  - Home → sample menu → tick dishes → quantity stepper → order composition
    → total (`¥498 + ¥188 = ¥686`, correct) → speak → show to waiter → listen.
  - The order was **spoken out loud in Japanese**: logcat shows
    `Synthesis request for locale jpn-JPN` once per segment (4 segments, 4
    requests), with the current line highlighted and a running timer.
  - Returning from "Show to waiter" does **not** restart the order (verified:
    the synthesis request count stays at 4).
  - The badge flips ☁ Cloud → ◉ On-device as soon as the offline path answers.
  - **A real menu photo, scanned and decoded by the cloud.** The photo of
    "La Bodega de Pepe" (Spanish) goes through the app's own scan flow
    (gallery → shutter → the frontend's `__nomadDecode` → native OCR → Gemini):
    - OCR in one pass (49 lines, 5 % of the page's ink left unread, ~3 s),
    - `Cloud menu: … || 15 dishes, 3 sections, es, 254s` — the same 15 dishes,
      the same 3 headings and the same prices as the on-device decoder,
    - the badge shows **☁ Cloud**, and the "After" view shows the translated
      headings ("Starters", "Main course", "Dessert") over the photo,
    - the menu goes by the name of the place: the cloud repairs what the
      camera got wrong ("La-Bedaga de TPepe" → **La Bodega de Pepe"), and the
      journal card reads "La Bodega de Pepe · Sevilla · Spanish".
  - The same photo with the cloud out of reach is decoded **on the device** by
    the offline decoder — 15 dishes, the same prices, the same 3 headings,
    badge ✈ On-device. The two paths agree on the menu.
  - Speech recognition path exercised: mic permission primer → recognizer
    start → clean error (the emulator has no ja-JP language pack).
  - Camera path exercised through permission, capture, and ML Kit's Japanese
    OCR pipeline. The emulator's own test scene contains no menu text, so the
    app correctly returned “OCR text is empty — nothing to decode”; a real
    menu photo is what the scan above uses.
  - Quantity/copy check: 2 × Oyako Chicken Bowl + 1 × Salad Set produced
    `¥1184` and readable English punctuation; the one-each sample total is
    `¥686`.

## Known gaps (not bugs in the flow)

- The cloud leg is proven on the emulator (☁ Cloud badge on a real menu
  photo). It still needs the App Check debug token registered again whenever
  the demo app is reinstalled with its data cleared — the token changes with
  the install (docs/FIREBASE_SETUP.md).
- The emulator has no Gemini Nano, so the on-device AI leg can only be proven
  on a Nano device (Pixel 9+, Galaxy S25+) — that is where the ✈️ badge comes
  from. The deterministic Japanese templates cover the demo everywhere else.
- On the emulator a cloud decode of a 15-dish menu takes ~4 minutes (the
  emulator renders in software and shares the CPU with the app). A phone
  answers in seconds; the app waits up to five minutes for the cloud and
  falls back to the on-device decoder when it does not come.

## Still open (next)

- Phrasebook screen (backend ready: `Graph.phraseTranslator`).
- Settings screen (spec in `docs/SETTINGS_PAGE.md`).
- CameraX preview instead of the system camera intent.
- Menu photo overlay boxes (data already ported in the prototype).
- Allergen segment injected into the spoken order.
