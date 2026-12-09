# Lovable Integration Advice — Decision Record

Lovable (chat mode) proposed: (1) Layers/List pill toggle, (2) a `VisualProfile` CSS schema the
backend returns, client-side eye-dropper fallback, (3) `DishVariant` multi-price handling.
Verdict: **adopt the product ideas, replace the data plumbing** — the advice is written for
React/CSS web, our product is Kotlin/Compose, and some of it asks the wrong component for the job.

## What we adopted (already in the Android backend)

| Advice | How it landed |
|---|---|
| Layers ↔ List toggle, synced selection, haptics | UI pattern documented in docs/BACKEND_API.md §8 — one shared `SelectionState`; Material3 segmented pill; `LocalHapticFeedback` on tick/speak. Pure frontend. |
| `DishVariant` for multi-price menus | **In the AI contract now**: `DecodedDish.variants: List<DishVariant>` (`localLabel, englishLabel, priceText, priceValue`) + prompt rule. The model must extract variants semantically — this one genuinely belongs in the backend. Flows into speech via `OrderComposer.SelectedDish.variant`. |
| Client-side eye-dropper ("offscreen canvas") | Made **primary, not fallback**: `ColorSampler` samples the actual pixels behind each dish (5-5-5 quantized histogram → background + ink, ARGB). Deterministic and exact; a model guessing colors would hallucinate. |
| Overlay pills must position over dishes | Bounding boxes come from **ML Kit line geometry** (`recognizeDetailed`), matched to dishes by `MenuAnchorer` (exact → substring → bigram similarity). The decoder LLM only ever sees OCR *text* — it cannot produce coordinates, and forcing it would burn Nano tokens for garbage x/y. This is the biggest correction to Lovable's plan. |

## What we rejected, and why

- **`VisualProfile` as backend data (CSS strings, oklch, font rules)** — on Android everything is
  ARGB ints; `fontFamily/textTransform/borderRadius/shadow` are design tokens, not per-dish data.
  Typeface matching a printed menu requires bundling that typeface — never happening. Contract stays
  `StyleProfile(background, ink)`; radius/shape live in the Compose theme (and match the locked
  letterpress palette in docs/BRAND_IDENTITY.md).
- **Backend "vision model returns exact coordinates"** — our OCR already *has* exact coordinates for
  free; no extra AI pass needed.

## ⚠️ Demo compliance warning (read before falling in love with the PWA)

`docs/LOVABLE_PROMPT.md` builds the UI as a **fully-mocked PWA** ("no real backend, no external API
calls"). That's a great design prototype, but the hackathon is pass/fail on:
1. a public repo that **actually imports and calls Firebase AI Logic**, and
2. video footage of **the project working on the platform it was built for**.

A mocked PWA satisfies neither. Decision rules:
- **Official entry = the Android app.** The Kotlin backend already calls Firebase AI Logic with
  `PREFER_ON_DEVICE`; the Lovable screens are the design source we port to Compose.
- If you *want* the PWA to be demo-able, it must swap its mock `Graph` for the real
  **Firebase AI Logic Web SDK** (hybrid inference + Gemini Nano via Chrome's Prompt API = the
  Best Web/Chrome track). That's a second product — only consider it if the Android build lands early.
- Never put mock-only footage in the video. The airplane-mode ON_DEVICE badge (§ HACKATHON_COMPLIANCE)
  must be the real SDK answering.

## Port cheat-sheet (Lovable/React → Compose)

| Web | Android |
|---|---|
| CSS variables / inline styles | `Modifier.background(Color(style.background))` + `contentColor` |
| `speechSynthesis`, word-boundary karaoke | `TextToSpeech` + `UtteranceProgressListener` (word sync needs TTS `onRangeStart` API 35+; sentence-level now, 🔌 later) |
| `SpeechRecognition` | `SpeechRecognizer` (already `WaiterListener`) |
| `getUserMedia` viewfinder | CameraX (already declared) |
| IndexedDB / localforage | Room (already `NomadEatDatabase`) |
| framer-motion | Compose animation / `AnimatedVisibility` |
| Tailwind + shadcn | Material 3 + the locked brand palette (`docs/BRAND_IDENTITY.md` §2) |
