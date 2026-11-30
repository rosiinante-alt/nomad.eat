# Devpost submission — copy-paste text

**Status:** ready to paste. Replace `<VIDEO-URL>` after the YouTube upload.

---

**Project name:** nomad.eat — order any menu, in any language, out loud, even offline

**Tagline:** Point your camera at a menu you can't read, tick the dishes you want, and your phone politely orders them out loud in the local language — in airplane mode.

**Inspiration:**
Every traveler knows the moment: a menu in a language you can't read, and the slow dread of pointing at something random. 1.4 billion people travel every year, and menus stay stubbornly local. We asked: what if your phone could just talk to the waiter for you — politely, accurately, and with zero internet?

**What it does:**
1. Photograph any menu (Japanese, Chinese, Korean, Arabic, Urdu, Spanish…). On-device OCR reads the printed lines.
2. Hybrid AI decodes them into a structured menu — dish names, romanization, English translation, prices, sizes/variants, allergens, spice level — anchored to the photo where each dish actually is, in the menu's own sampled colors.
3. Tick dishes; the total builds itself, and your allergy preferences are baked into the order.
4. Press **Speak my order**: the phone voices a polite order in the restaurant's language (TTS), with every spoken word rendered on screen — so the waiter can read it, and deaf or non-speaking travelers can use it too.
5. Press **Listen**: on-device speech-to-text transcribes the waiter's reply, translates it, and suggests what to say back.
6. Everything works in airplane mode. Menu scans persist in a local journal; the app re-opens where you left off.

**How we use Firebase AI Logic (the hybrid part):**
Every AI call in the app goes through a single gateway, `HybridAi.kt`, built per the hackathon's hybrid pattern:

```kotlin
/** Competition policy: always try Gemini Nano before using Firebase cloud AI. */
private val INFERENCE_MODE = InferenceMode.PREFER_ON_DEVICE
```

- `Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(..., onDeviceConfig = OnDeviceConfig(mode = PREFER_ON_DEVICE, modelOption = OnDeviceModelOption.STABLE))` — the stable Gemini Nano profile is attempted first; the Firebase cloud Gemini model answers when the phone has no Nano. One `CLOUD_MODELS` list with retries keeps a retired cloud model from ever losing a menu.
- The response's `inferenceSource` is surfaced in the UI: the connection badge reads **On-device / Offline · on-device / Cloud**, so the routing is visible in every flow — the demo video shows the same scan answering from both backends.
- Structured output via KSP (`DecodedMenu.firebaseAISchema()`, `OrderSchema`): typed dish/order/reply objects, no JSON parsing in UI code.
- `OnDeviceModel.status()/download()/warmUp()` (FirebaseAIOnDevice) drives the Settings model-status card and a one-time model download at startup.
- App Check (debug provider + Play Integrity) protects the cloud path; a blocked cloud fails over to on-device decoding with a 5-minute backoff, so scans never hard-fail.
- A dedicated `offlineModel()` (`InferenceMode.ONLY_ON_DEVICE`) powers the airplane-mode experience and verifies the offline path.

**Architecture & why we split the workloads:**
Camera JPEG → ML Kit OCR (4 scripts, best-of-4 selection, fully offline) → hybrid decode (Nano first, cloud fallback) → visual anchoring to OCR line boxes (the AI never invents coordinates; colors are sampled from photo pixels instead of tokens) → Room journal. Voice ordering composes the order on-device (deterministic Japanese counters/politeness), speaks it with platform TTS, and interprets replies with on-device STT + ML Kit Translate (59 languages) as the offline phrase fallback. Privacy: menu photos never leave the device on the on-device path.

**How we built it:**
Native Android app (Kotlin, Jetpack Compose shell + WebView UI, Room, ML Kit) with Firebase AI Logic. Built fresh during the contest window (commits Nov 20–30, 2026). Android: hybrid inference via AICore/Gemini Nano on a Galaxy S25.

**Challenges we ran into:**
On-device models have a small output window — a 15-dish menu exceeds 3k tokens. We split token budgets per backend (3072 on-device / 8192 cloud / one retry at 16384), widened the timeout to 300s, and added a retired-model catalogue list. Samsung TTS needed audio-focus and STREAM_MUSIC handling plus a wakelock to speak reliably. AICore availability varies by device, so the UI reads `OnDeviceModel` status and offers download/warm-up instead of assuming.

**Accomplishments we're proud of:**
The end-to-end offline conversation: scan → tick → the phone speaks a polite order in Japanese with the exact text on screen → the waiter replies → the app translates and suggests an answer — all with the radio off. No other menu translator closes that loop, and it's the feature that makes the app usable by travelers who are deaf or can't speak.

**What we learned:**
Hybrid inference is a product decision, not just an API flag: which backend answered changes latency, cost, and privacy, and users deserve to see it. The badge turned a technical property into a feature.

**What's next:**
More locales and scripts, a saved offline phrasebook, allergen alerts, a conversation mode, and an iOS build (Apple Foundation Models on-device path).

**Built with:** Firebase AI Logic (hybrid inference, on-device + cloud) · ML Kit OCR & Translate · Kotlin · Jetpack Compose · Room

**Links:**
- Repo: https://github.com/rosiinante-alt/nomayd (Apache-2.0)
- Demo video: `<VIDEO-URL>`
- Tested on: Samsung Galaxy S25 Ultra (Android 16, Gemini Nano via AICore)