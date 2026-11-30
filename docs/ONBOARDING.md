# Onboarding Spec — Le Carnet de Voyage

The app is not a scanner with a splash screen. It's a **billbook** (the
leather folder a waiter hands you) and onboarding is **being seated at the
table**. Everything below rides that metaphor without ever hiding the
function — a first-time user should know what the app does by page 2.

Current state (screens): cover "LE CARNET / nomad.eat", page-turn gesture, 6 dots,
"Skip to Menus" pill, then LE JOURNAL home. Keep all of that; the spec refines
it. **Replace every "Nomayd" with the `nomad.eat` serif lockup**
(`docs/brand/wordmark-serif.svg`).

## 1. The lockup grammar (logo usage on every page)

- Lockup: `nomad` + **gold plate-dot** (two concentric gold rings) + `eat`,
  all Playfair Italic, pine `#1E3B2A` on cream, cream on pine/espresso.
- Cover page = full lockup + hairline gold rule under it (you already have
  this rule — keep it, it reads as the fold of a menu).
- Inner pages = small lockup top-left (it replaces the current `Nomayd` on
  Journal).
- App icon = the final **gold n/fork monogram on pine**. The master vector is
  `assets/brand/nomad-eat-icon.svg` (pine `#1E3B2A` ground, gold `#C9A15E`
  mark); the textured artwork it was drawn from is
  `assets/brand/nomad-eat-monogram-final.png`. Every launcher, favicon and
  store surface is generated from that one vector — the Android adaptive-icon
  layers live in `app/src/main/res/drawable/ic_launcher_foreground.xml` (plus
  `_round` and `_monochrome` variants) and the web/PWA icons in
  `lovable-ui/public/icon*.png`. The detailed plate-fork seal is now a
  secondary editorial illustration only.
- **Foil animation**: on first cover appearance, the gold plate-dot gets a
  one-time specular sweep (a 2s shine across the foil) — the "gold stamping"
  moment. Never again after first install.

## 2. Screen flow (6 pages — matches current dot count)

Voice rule: the French is the *waiter's voice*, never the *manual's voice*.
Every page = kicker (tracked caps) + one serif sentence that states the
function plainly + one visual doing the thing for real.

### Cover — "LE CARNET"
- Seal icon top, full lockup, hairline rule, then the current line — keep it,
  it's perfect: **"Read any menu. Choose your dishes. Order out loud."**
- CTA: `TURN THE CORNER TO BEGIN →` — make the dog-ear *pulse once* (curl
  3px) on load; it's the only affordance that sells the book metaphor.
- "Skip to Menus" stays top-right (gold hairline pill, Espresso bg).

### Page 2 — "LE SCAN"
- Head: *A menu in a language you can't read is just a menu you haven't
  opened yet.*
- Sub (sans, small): "Point your camera. Every dish becomes a card you can read and tick."
- Visual: live-ish mock — a Japanese menu photo with a gold scan line
  travelling down, three dish cards lifting off the page (translated names +
  price). This is the single most important frame — it shows the whole product.
- Footnote chip: `ON-DEVICE ✓` in Pine.

### Page 3 — "LA COMMANDE" (Order out loud)
- Head: *Tick what you want. Press once. Your phone orders out loud — in their language.*
- Sub: "The screen shows exactly what it's saying, so you can follow along. And bow."
- Visual: reuse the real order screen art — big 日本語 text + waveform
  (the `....` bars) + the Pine "replay" circle. Animate waveform for 2s.
- This page pairs with the demo's money moment (airplane mode → voice order).

### Page 4 — "PARTOUT" (Anywhere — the offline flex)
- Head: *Basement ramen in Tokyo. 30,000 feet. No signal required.*
- Sub: "Translation and ordering run on your phone. The cloud is optional — the meal isn't."
- Visual: dashed gold flight/route line across a cream paper map; an
  tilted Passport stamp spot-illustration: **OFFLINE — INSIDE** (Gemini L5).
- Social-proof slot later: "59 languages, on device."

### Page 5 — "LE JOURNAL"
- Head: *Every menu you decode becomes an entry.*
- Sub: "Where you ate, what you ordered, what it cost. Your dining history, kept like a travel journal."
- Visual: three menu cards (the Tokyo/Seville/Madrid ones from the real
  Journal) fanned like a hand of cards.
- Numbers on this page use the old-style figures (9 · 179 · 5) — that's a
  signature detail, protect it.

### Page 6 — "VOTRE TABLE" (the ask + the promise)
- Head: *Your table is ready.*
- Body: one primary pill (Pine, cream text): **"Scan your first menu"** →
  requests CAMERA permission, then lands straight in capture.
- Secondary text link: "Tour again ↺"
- Do **not** ask for microphone here. Ask for it the first time the user
  presses the big Order button ("Now we need your voice — the waiter's
  reply comes back through it"). One ask per moment, both inside the story.

Completion: after the first successful order, fire one **gold stamp
animation** — "PREMIER COUVERT ✓" stamped onto the cover of the carnet in the
Journal header. First-run goal: get a real menu decoded, not just page-flips.

## 3. Empty state (first Journal visit, no menus)

- Card with dog-ear: *"The journal opens at a blank page."*
- Sub: "Your first decoded menu will start the story."
- Big Pine CTA: "Scan a menu" + small link "Take the tour again".
- Stats row shows `0 · 0 · 0` faded at 40% — never hide the structure; it
  teaches what the app counts.

## 4. Interaction & polish details

- Page turn: drag-the-corner curl (you have it) **plus** tap-anywhere advance;
  haptics: light tick on turn, heavy thud on the final stamp.
- Dots: current pill + 5 dots — add a hairline progress feel by filling the
  pill gold proportionally to page index.
- Motion reduced (a11y setting): disable curl/shine/stamp animation, show
  cross-fades only.
- Serif body at ≥17sp with generous leading; kickers letter-space, never word
  break; Japanese/CJK text always falls back cleanly (the mock already does).
- Contrast (see BRAND_IDENTITY audit): gold-on-cream = decoration only. The
  "Skip to Menus" pill text must be Cream or ≥24px gold, not small gold.
- Language: keep the French kickers but the first screen of every real
  feature explains itself in English; the ornament is seasoning, not the meal.

## 5. Store listing must mirror the carnet, beat for beat

Play Store screenshots in the exact same order as pages 2→5, cream cards on
espresso background, kickers above each: `THE SCAN / THE ORDER / ANYWHERE /
THE JOURNAL`. Listing title: **`nomad.eat — Menu Translator`**, subtitle:
"Order food abroad, offline AI". The pitch line in short-description:
"Read any menu. Choose your dishes. Order out loud." — the same sentence the
cover teaches, for free ASO consistency.

## 6. What to generate in Gemini vs. draw by hand

| Asset | Method |
|---|---|
| Seal / plate-fork icon | Draw vector (taster: `docs/brand/icon-plate-fork.svg`); optionally feed it + prompt L1 to Gemini for texture variants |
| Wordmark lockup | **Vector type only** — Playfair Italic + rings (taster: `docs/brand/wordmark-serif.svg`). Never AI-generate the lettering |
| Passport stamp, dog-ear curl, foil shine | Gemini (L5) / hand-drawn SVG masks |
| Menu-photo mock for page 2 | Real photo (unsplash) + your own UI cards on top |
| Journal doodles | Gemini L6 as a set, then clean to 1.5px gold strokes |
