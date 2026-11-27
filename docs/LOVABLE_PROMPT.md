# Lovable One-Shot Prompt — nomad.eat Android UI Prototype

> **How to use:** Paste everything below the divider into Lovable as a single message,
> and attach your UI screenshot references to the same message. The screenshots are
> the primary visual target — the design system below is the fallback/floor.
>
> **⚠ SUPERSEDED (2026-11-27):** §4 design system (saffron/jade dark theme) and
> §6.1 onboarding are retired. The live identity is the editorial carnet — see
> `docs/BRAND_IDENTITY.md` (locked palette) and `docs/LOVABLE_ONBOARDING.md`
> (tokens + wordmark + 6-page flow). The rest of this spec still applies, with
> the new palette swapped in.

---

Build **nomad.eat** — the complete, pixel-perfect UI prototype of a native Android app. nomad.eat is an offline-first travel companion and menu translator: you point your camera at a menu in a language you can't read, tick the dishes you want, press one button, and your phone politely orders them out loud in the local language while showing on-screen exactly what it's saying. It works in airplane mode, powered by hybrid on-device AI (Gemini Nano on-device, cloud Gemini as fallback).

This is currently a hackathon project (#BuildHybridAI 2026). The entire Kotlin backend already exists. What you are building is the **full UI layer as a mobile-first, installable PWA (React + TypeScript + Vite + Tailwind + shadcn/ui + framer-motion + lucide-react)** that behaves exactly like the production Android app: it must feel like native Material You / Material 3 Android — not like a website. A demo judge will run it on a real phone browser. Everything below must actually work with real browser APIs and a typed mock service layer that mirrors the native backend 1:1 (interface names included), so this prototype can later be ported to Jetpack Compose with zero redesign.

---

## 1. Attached screenshots — how to use them

I am attaching UI screenshots I love. Use them **only as visual inspiration**: steal their mood, color temperature, corner radii, card styling, typography pairing, spacing rhythm, image treatment, and level of polish. Do NOT copy their layouts, information architecture, or brand. The screens, flows, and behavior are defined by this spec. Where this spec doesn't pin a visual detail, resolve it in the direction of the attached screenshots. The result must look like the best-looking travel app on the Play Store — confident, warm, editorial, alive — with every screen demo-worthy.

## 2. Product & persona

- **User:** a traveler abroad who cannot read the local script. One hand holds the phone; the other holds food. Thumb-reachable everything.
- **Languages:** "My language" (UI + English back-translations; default `en`, configurable) and "Local language" (destination language of the current trip; default `ja` Japanese, configurable from a curated list of ~30 languages with flags: ja, ko, zh-CN, zh-TW, th, vi, id, ms, fr, de, es, pt, it, nl, sv, no, da, fi, pl, cs, hu, ro, el, tr, ar, he, hi, ru, uk).
- **Core promise, always visible in the product's soul:** *it works offline.* Every AI response carries a source badge — ✈️ "On-device" or ☁️ "Cloud" — and there is a persistent network indicator. The offline story is the hero of the demo; never let the UI hide it.

## 3. Platform frame (Android, not web)

- Design for a **Pixel-class viewport (412×915 dp)** and every phone size down to 360×640; it must fill real phone screens edge-to-edge with no browser-style chrome feel.
- Use a **Material 3 Android shell**: bottom navigation bar (not tabs at the top), FAB-style emphasis where specified, predictive-back-style transitions (framer-motion shared layouts + slide/fade), snackbar-style toasts, bottom sheets for secondary actions, Android-style dialogs.
- Respect safe areas (status bar, gesture bar). Use `dvh` units, `overscroll-behavior: none`, no horizontal scroll ever, `-webkit-tap-highlight-color: transparent`, `touch-action: manipulation`.
- Add PWA manifest + service worker (offline loadable shell), theme-color meta, icons. `navigator.vibrate` haptic taps on: dish tick, order confirmation, TTS start, STT partial→final, errors.
- No `alert()`/`confirm()`. All confirmations are Android-styled dialogs/sheets.
- Orientation: portrait-locked UI (show a tasteful "please rotate" state only if needed — never break).

## 4. Design system (fallback floor — screenshots take priority)

**Theme:** dark-first (travel-at-night, restaurant-lighting vibe) with a polished light theme toggle; default follows `prefers-color-scheme`. Both themes must be flawless.

- **Palette (dark):** background `#0F1115` with elevated surfaces `#171A20` / `#1E222A`; primary **saffron/amber `#F5A623`** (appetite, warmth, lantern light); secondary **jade/teal `#2EC4A6`** (offline/on-device signal); tertiary **coral `#FF6B6B`** (allergens/hot spice); cloud-blue `#5B9DFF` only for cloud-badge states; text high-emphasis `#F2F3F5`, medium `rgba(242,243,245,0.64)`, disabled `0.38`.
- **Palette (light):** warm off-white `#FAF7F2`, cards `#FFFFFF`, same accent family, deeper amber `#B26E00` for AA contrast.
- **Type:** pair a distinctive editorial display face (e.g., "Fraunces" or "Instrument Serif") for screen titles and the giant spoken-order text with a clean geometric UI face (e.g., "Space Grotesk" or "Manrope") for everything else. Local scripts (Japanese/Korean/Chinese) must render in a proper system CJK stack — never tofu. Big, confident sizes: display 34/40, title 22, body 16, caption 13.
- **Shapes:** generous organic radii — cards 24px, chips full-pill, sheets 28px top, buttons 16px (the ORDER button is a 64px-tall pill).
- **Depth & texture:** soft colored glows on primary actions (amber halo), subtle film-grain or mesh-gradient ambient backgrounds (very low opacity), glassmorphism *only* on the floating selection bar and bottom sheets.
- **Motion is a feature (framer-motion):** 
  - Scanning: animated laser-sweep + corner reticle pulse over the viewfinder.
  - Decode: skeleton cards stagger-fade in as dishes "materialize"; ✈️ badge pops with a spring.
  - Order flow: ticking a dish lifts the card slightly + checkmark spring; bottom bar morphs up (shared layout) into the order sheet.
  - Speaking: words illuminate **karaoke-style** as TTS pronounces them (see §6.5).
  - Listening: live waveform/orb reacts to mic amplitude.
- **Micro-states everywhere:** every async surface has designed loading, empty, and error states (detailed per screen below). Nothing is ever a blank area or a spinner-only screen.

## 5. App architecture for the prototype

**Stack:** Vite + React 19 + TypeScript (strict), Tailwind + shadcn/ui, framer-motion, lucide-react, Zustand for app state, `localforage`/IndexedDB for persistence. No Supabase, no auth, no real backend, no external API calls — this is a self-contained, fully-mockable device prototype.

**Service layer = a mirror of the native Kotlin backend.** Create `src/nomad.eat/` with these exact typed contracts (so the Compose port is mechanical):

```ts
enum AiSource { ON_DEVICE, IN_CLOUD }
interface AiAnswer<T> { value: T; source: AiSource; model: string; latencyMs: number; }

interface DecodedDish {
  localName: string; englishName: string; romanized: string;
  description: string; ingredients: string[]; allergens: string[];
  spiceLevel: 0|1|2|3; dietaryTags: string[];       // vegetarian, vegan, gluten-free…
  priceText: string; priceValue: number|null; confidence: number;
}
interface DecodedMenu { menuLanguage: string; restaurantContext: string; dishes: DecodedDish[]; }

interface PoliteOrder {
  spokenLocal: string; spokenRomanized: string; spokenEnglish: string;
  shortLocal: string; shortRomanized: string; shortEnglish: string;
  likelyReplies: { local: string; romanized: string; english: string }[];
}
interface HeardReply {
  heardLocal: string; romanized: string; englishTranslation: string;
  needsFromUser: boolean; suggestedResponseLocal?: string;
  suggestedResponseRomanized?: string; suggestedResponseEnglish?: string;
}

// Mirrors eat.nomad.app.Graph
const Graph = {
  ocr:            { recognize(img, langHint): Promise<string> },      // simulated OCR pass
  menuDecoder:    { decode(ocrText, langHint): Promise<AiAnswer<DecodedMenu>> },
  orderComposer:  { compose(dishes, localLanguage): Promise<AiAnswer<PoliteOrder>> },
  replyInterpreter:{ interpret(heardText, localLanguage, orderedDishes): Promise<AiAnswer<HeardReply>> },
  orderSpeaker:   OrderSpeaker,       // REAL: SpeechSynthesis wrapper
  waiterListener: WaiterListener,     // REAL: SpeechRecognition wrapper → {Partial|Final|Failed}
  phraseTranslator:{ translate(text, from, to): Promise<string> }, // REAL: myMemory free API, offline-cached
  menuDao:        { insert, observeAll, byId, delete },            // IndexedDB-backed Room mirror
  onDeviceModel:  { status(): 'Available'|'Downloadable'|'Downloading'|'Unavailable', download(): AsyncIterable<progress> },
};
```

**Mock intelligence (deterministic, believable):**
- `menuDecoder`/`orderComposer`/`replyInterpreter` resolve from a rich baked dataset keyed by the chosen local language, with a 1.5–4s simulated latency that runs *while the UI shows the materialize animation*.
- Ship three complete demo menus that the mock "reads" depending on a seeded pseudo-random pick: **Japanese izakaya** (串カツ kushi-katsu ¥180, 出汁巻き卵 tamagoyaki ¥480, 唐揚げ karaage ¥550, 枝豆 edamame ¥320, トロ鮪 maguro sushi ¥780, 豚汁 tonjiru ¥420, ウーロン茶 oolong tea ¥300…), **Korean BBQ**, and **Thai street food** — each with full fields (ingredients, allergens, spice, price, descriptions) written like a food editor, not lorem ipsum.
- The source badge is driven by a real-feeling rule: `ON_DEVICE` by default; if the user enables "Demo: force cloud fallback" in settings or the "device model unavailable" toggle is set, return `IN_CLOUD`. Show a tiny "why" sheet: "Gemini Nano handled this locally — no internet used."
- OCR step: 800ms "reading text" phase over the captured image with detected-text-line ghost overlays animating onto the photo, then structured decode.

**Real browser superpowers (this must actually work):**
- **Camera:** `getUserMedia` live viewfinder with a "menu detection" reticle; capture freezes a frame. Also accept gallery upload (`<input capture>`), and provide "Use a demo menu" (no camera permission needed — critical for the judge demo).
- **TTS (`OrderSpeaker`):** `speechSynthesis` with the best available voice for the local language (prefer natural/Neural voices; list fallback). Exposes `isReady`, rate/pitch from settings, and **word-boundary events** for karaoke highlighting; falls back to timed highlighting when a voice doesn't fire boundaries.
- **STT (`WaiterListener`):** `SpeechRecognition` (continuous=false, interim results → `Heard.Partial`), language set to the local language; graceful `Heard.Failed` with retry; if the browser lacks support, offer a "type what the waiter said" fallback sheet + a demo-simulation replay button so the flow is always demoable.

## 6. Screens — exhaustive spec

Navigation: **4-tab Material bottom nav — Scan · Menus · Order · Phrasebook — with Settings as a top-right avatar/gear on Home.** Every screen gets a scroll-aware collapsing top bar (large title → inline). Deep-link state via router (each screen also reachable/resizable in the URL for QA).

### 6.1 Splash + First-run onboarding (4 steps, skippable after first run)
1. Splash: nomad.eat logotype (travel-stamp motif), lantern-glow animation, 900ms.
2. "Where are you?" — pick destination **Local language** (searchable grid with flags + country art) and **My language**.
3. **On-device AI card:** live-style `OnDeviceModel.status()` UI — Available (✓ jade), Downloadable (tap → animated 0-100% progress with size chip "≈1.9 GB", cancellable), Downloading (pause/resume), Unavailable (explain cloud fallback politely). Copy emphasizes: *"Your menu, your phone. No internet required."*
4. Permission primers: gorgeous custom pre-permission sheets for Camera ("to read menus") and Microphone ("to speak & hear your order"), requested lazily at first use, never at launch. Include a "Skip for demo" that routes to demo menus.

### 6.2 Home / Scan
- Hero card: huge "Scan a menu" action opening the camera; secondary "Upload photo"; tertiary "Try a demo menu".
- Live viewfinder screen: full-bleed camera preview; overlay = rounded corner reticle, laser sweep animation, torch toggle (if supported), aspect-ratio/grid toggle, "Align the menu" hint chip; shutter → freeze frame with detected-line overlays (see §5) → auto-advance.
- Upload flow: image preview → crop/rotate sheet → same OCR pipeline.
- Top bar: network pill (✈️ Offline-ready / ☁️ Online) that opens a one-line explainer sheet; settings gear.
- Empty state = the design showcase: ambient background, staggered "how it works" trio (📷 read → ✅ pick → 🗣️ order).

### 6.3 Decoded Menu (the workhorse)
- Header strip: photo thumbnail (tap → full image + extracted raw OCR text sheet), `restaurantContext` ("Izakaya Yanma · Kyoto"), detected language chip, **✈️ On-device badge** vs ☁️ Cloud badge, confidence meter (subtle).
- Dish list: rich cards with localName (script) as the star, englishName, romanized caption, description, price aligned right, spice flames 🌶️×(level), dietary chip row (vegetarian/vegan/…), allergen chips (coral outline; tap → "Why flagged" sheet), confidence-hint icon for low-confidence dishes (<0.6 shows "Not sure — view original").
- **Select interaction:** card tap toggles a tick (spring + haptic); quantity stepper appears inline (×1, ×2…); sticky **floating selection bar** (glass) rises: "3 dishes · ¥1,480 → Review order". Zero selected = bar hidden.
- Tools row: search (filters local/english/romanized), filter sheet (allergens to avoid — persisted per profile; dietary; price sort; "hide low-confidence"), "translate everything" toggle (card names flip between local ↔ my-language with crossfade).
- Long-menu handling: virtualized list, "menu continues…" section headers from OCR blocks; if text was huge, show "Decoded in 3 chunks · merged" info chip.
- Actions in overflow sheet: Save to Menus (auto-saves anyway — chip confirms "Saved ✓"), share summary (Web Share API), delete menu.

### 6.4 Review Order / Order Composer
- Selected dishes sheet, reorderable (drag handles), quantity steppers, running total.
- **Mode toggle, prominent:** "Full polite order" vs "Quick — just the names" (maps to `spokenLocal` vs `shortLocal`). Explain each in a 1-line caption.
- Live preview panel updates via `orderComposer.compose` (show composing shimmer while resolving, badge the source): 
  - `spokenLocal` typeset **huge** (this is the text the phone will say),
  - `spokenRomanized` as subtitle,
  - `spokenEnglish` back-translation inside a "Here's what you're about to say:" collapsible — the user must *verify meaning before speaking*. 
- **"Waiter might reply" chips** from `likelyReplies`: local text + tap to peek English; each chip has a ▶ mini-play button (TTS).
- Giant amber pill button: **🗣️ "Order it"** → launches Speak mode. Secondary: "Copy text", "Ask a different way" (re-composes with a different politeness seed).

### 6.5 Speak mode (the money screen — full-attention, distraction-free)
- Black-warmed immersive background; the order's `spokenLocal` rendered as oversized display type; TTS speaks while each word **illuminates amber karaoke-style** (word-boundary events), line by line, with a pulsing orb/waveform synced to speech.
- Romanized line under each local line (toggleable). English stays collapsed at the bottom.
- Controls: big pause/resume, replay, speed chips (0.75×/1×/1.25× → TTS rate, persisted), volume via nothing — instead a "phone to waiter" caption: *"Hold it up and let it talk."*
- On finish: confetti-free but satisfying settle animation + **"Now hear the reply →"** CTA (and auto-arm option).

### 6.6 Listen / Conversation loop
- Mic orb screen: live amplitude-reactive ring, local-language indicator, `Heard.Partial` text fades in grey italic, finalizes with a spring.
- On `Heard.Final` → `replyInterpreter.interpret` result card: 
  - `heardLocal` (what he said), `englishTranslation` (what it means) — the pair front and center, source badge;
  - if `needsFromUser`: amber banner "He's asking you something" + `suggestedResponseLocal/Romanized/English` in a **"Say this"** card with a big TTS button → returns to Speak mode;
  - else: green "All good ✓ — he says it's coming".
- Conversation history: alternating bubbles (You-spoke / Waiter-said, local + english) in a scrollback sheet ("Show conversation"), "Done" → snackbar order-complete + saved to history.
- Failure path (`Heard.Failed`): friendly retry sheet + "type it instead" fallback + "simulate a reply" (demo mode picks a plausible `likelyReplies` line, runs the real interpreter path over it).

### 6.7 Menus (history — mirrors Room `menuDao`)
- `observeAll`-driven list: cards with thumbnail, restaurantContext, language chip, dish count, ✈️/☁️ badge, saved timestamp; swipe actions (Android-style): re-open (full decoded menu, all selection state resets) and delete (undo snackbar).
- Empty state: illustration + "Scan your first menu".
- Search + "most recent" sort default. Each open menu stores its photo (IndexedDB blob) and raw OCR for the "view original" sheets.

### 6.8 Phrasebook
- Curated offline phrase categories (Ordering, Thanks, Payments, Allergies & diet, Help & emergencies, Directions): rows with local (big), romanized, english, ▶ speak chip that TTSes it, and a ★ favorite.
- Favorites surface at top; "Add custom phrase" sheet (english input → translator fills local/romanized using the mock translator + cached MyMemory call when online).
- Allergen profile link: "I'm allergic to peanuts" auto-appears as ready-to-say red phrase cards; editing profile here updates Decoded Menu filtering.

### 6.9 Settings
- Profile block (traveler name/avatar seed, "home" language).
- Languages (change destination local language), voice: TTS voice picker (available voices for language), speech rate slider, romanization always-on toggle.
- Hybrid AI section: **OnDeviceModel status card** (status, re-check, download/cancel, size, "AICore keeps it fresh"), toggles: "Allow cloud fallback", "Demo: force cloud", "Ask before cloud" (shows confirm sheet when a response would go cloud).
- Data: clear history, export menus JSON (download), storage usage line.
- About: hybrid-AI explainer card (the pitch), version, "airplane-mode self-test" launcher (see §8).

## 7. Global UX rules

- **Offline indicator** is always visible in the home top bar; airplane-mode never breaks the app (all mock + platform APIs; translator degrades to cached).
- **Source badges** (`✈️ On-device` jade / `☁️ Cloud blue`) appear on every AI surface with a tap-to-explain sheet. Judges will look for this — make them unable to miss it.
- Permissions requested only at point of use, with the custom primer sheets (§6.1). Denied states must still demo (camera → upload only → demo menus; mic → type/simulate).
- Every destructive action = undo snackbar, not a dialog. Every async = optimistic where sensible + skeleton states.
- Accessibility: 4.5:1 contrast both themes, 44px minimum targets, visible focus rings, full screen-reader labels for local-script text (`lang` attributes), `prefers-reduced-motion` disables karaoke sweep (still highlights words), dynamic font up to 2× with reflow-safe layouts.
- i18n: all UI strings through a tiny dictionary; app UI stays English but every user-facing string must be trivially translatable.

## 8. Demo harness (hidden but essential)

Add a **developer demo drawer** (long-press the logo anywhere, or `?demo=1`): buttons for — run the full scripted happy path (auto: demo menu → decode → select 3 → compose → speak → simulate waiter → interpret → respond), toggle network (fires the global offline chip; when "offline", force `source = ON_DEVICE`), force cloud, corrupt OCR (shows decode-error + retry path), oversized menu (shows chunked-decode chip), and unsupported mic browser (shows type/simulate fallback). QA must pass all of these; they *are* the hackathon demo script.

## 9. Acceptance criteria — verify before finishing

1. `npm run build` passes; Lighthouse PWA installable; cold load offline (service-worker-cached shell) shows full UI.
2. Full happy path works end-to-end on a real Android phone Chrome: camera (or demo menu) → decode with materialization → tick dishes w/ quantities → review order (both modes) → karaoke TTS in `ja-JP` (real audio + word sync) → STT listening (or simulate) → reply card with "Say this" → conversation scrollback → history persistence after kill/relaunch.
3. All 9 screens, all empty/loading/error states designed, all sheets/dialogs custom (zero native alert/confirm), bottom nav + back gesture semantics correct.
4. Both themes, no console errors, no layout shift, 60fps animations on mid-range devices (respect reduced-motion).
5. Typed service layer exported from `src/nomad.eat/` exactly as §5 so a Kotlin dev can diff it against `docs/BACKEND_API.md`.

## 10. Do NOT

- Do not add login, Supabase, analytics, real cloud AI calls, or any network dependency for core flows.
- Do not make it look like a website: no top tab bars, no hero-with-two-buttons marketing layout, no desktop-only interactions, no hover-required affordances.
- Do not invent screens beyond this spec (no chatbot, no map tab). Depth, polish, and the scan→order loop beat breadth.
- Do not use emoji as the primary icon system (lucide only; emoji appear only inside content chips like 🌶️).
- Do not ship placeholder copy — every string in this spec is final-tier; write anything missing as a senior product writer would.

Build the whole thing now, screen by screen, and wire every flow end-to-end in one pass.
