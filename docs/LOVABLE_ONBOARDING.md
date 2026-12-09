# Lovable One-Shot Prompt — nomad.eat Carnet Onboarding (supersedes LOVABLE_PROMPT.md §4 + §6.1)

> **How to use:** paste everything below the divider into Lovable as one message,
> attach `assets/brand/nomad-eat-icon.svg` (the master icon vector — the
> n/fork monogram on pine) or `assets/brand/nomad-eat-monogram-final.png` (the
> textured artwork the vector was drawn from)
> + `docs/brand/wordmark-serif.svg`
> as visual references. This replaces the onboarding and design-system sections of
> the old v1 prompt; the app screens (scan → order → journal) stay as built.

---

Restyle the **first-run onboarding** of the app (now branded **nomad.eat**) into "Le Carnet de Voyage": a leather billbook / fine-dining menu folder. The user is being seated at a table, not walking through a product tour. Editorial print design — Playfair Display + Inter, gold foil hairlines on cream paper, deep pine green, espresso leather. It must look like a real restaurant menu typeset by an art director, not a gradient SaaS tour.

## 1. Design tokens (apply as Tailwind theme — these supersede v1 §4)

```
--espresso:#2A1B17  full-bleed stage: the table, leather
--cream:#FBF5E9     the paper card, page surfaces
--gold:#C9A15E      foil: hairlines, kickers, plate-dot, stamps, active states
--pine:#1E3B2A      wordmark ink, headlines, CTA pill grounds
--wash:#9A948A      muted metadata
```
Fonts via Google Fonts: `Playfair Display` (400–700 incl. **italic**) for wordmark/headlines/quotes; `Inter` (400–600) for pills, kickers, captions, chips. Headline numerals get `font-feature-settings:"onum" 1` when the loaded font supports it (else render numerals in Playfair and move on — never a third font).

Hard rules: **gold on cream is decoration only** — never body/button copy (2.3:1). All text pairs are pine-on-cream, espresso-on-cream, or cream-on-pine/espresso. No emoji in UI — inline SVG line icons at 1.5px gold/cream strokes.

## 2. The brand wordmark — exact component

Always the string `nomad.eat`, lowercase, Playfair Display italic 600, color pine, `letter-spacing:-0.015em`, `white-space:nowrap` (never breaks across lines), `<span aria-label="nomad dot eat">`. Two dot treatments:

- **Standard (everywhere)**: a real `.` period rendered in **gold** — copyable text, selectable, searchable.
- **Cover lockup (page 1 + journal header only)**: the period is replaced by an inline SVG "plate dot": circle r4.5 stroke gold 1.5 + center dot r1.4 fill gold, `width:.34em`, baseline-aligned.

Forbidden spellings/variants anywhere in code or copy: Nomayd, nomad.eat in uppercase, "Nom'ad", bold roman wordmark, any split like `nomad.` / `eat`. Replace the current "Nomayd" cover text, journal header, and any `N` splash with this wordmark.

## 3. The carnet stage

- Full viewport: espresso `#2A1B17`, subtle noise (SVG feTurbulence data-URI at 4% opacity).
- The cream page: `border-radius:24px`, inset `14px` on sides and bottom, extending under where the gesture bar goes, top inset `72px` (below the skip pill).
- **Paper**: cream base + a 3% warm gradient; `box-shadow:0 24px 48px -12px rgba(0,0,0,.55)`.
- **Dog-ear**: bottom-right corner, a 40px diagonal fold (pseudo-element with a lighter cream and a small inner shadow), the book affordance.
- Top-right in the espresso band: **"Skip to Menus"** — 1px gold-outline pill, gold text ≥13px, espresso ground.
- Bottom: progress = one wide gold pill (active page) + one 6px gold dot per remaining page; pill is the page counter.

## 4. Page-turn interaction

framer-motion: pages are a horizontal swipe/drag pager. Turning = the top-right dog-ear curls toward the finger (rotate + clip-path + shadow; ~500ms ease-out), light `navigator.vibrate(8)`. Tapping anywhere also advances. Reduced-motion: plain crossfade, no curl, no haptics. Page 1 has no "back".

## 5. Page 1 — Cover (LE CARNET)

Vertical rhythm inside the paper, generous air (justify-center, gaps ~34px):
1. The final gold n/fork monogram (attached reference; use the flat vector treatment, not the full-resolution textured PNG) as a 56px inline SVG, centered.
2. `LE CARNET` — Inter 11px, letter-spacing .18em, pine, inside a 1px-gold rounded pill.
3. **`nomad.eat`** cover lockup at `clamp(44px, 13vw, 64px)` with the SVG plate-dot, centered.
4. 1px gold rule, 96px wide, centered.
5. *"Read any menu. Choose your dishes. Order out loud."* — Playfair 20px, pine, max 2 lines.
6. `TURN THE CORNER TO BEGIN →` — Inter 11px tracked, `#6b655c`. The dog-ear pulses once on mount (curl 3px).

## 6. Pages 2–6 — one layout template, per-page content

Template: kicker pill (as above) → Playfair headline (28–32px, pine, 2–3 lines, the *sentence* below) → Inter 14px muted sub-line → a CSS/SVG-built visual (no stock photos, no emoji) filling the lower half. Copy, exact:

- **P2 `LE SCAN`** — "A menu in a language you can't read is just a menu you haven't opened yet." Sub: "Point your camera. Every dish becomes a card you can read and tick." Visual: a pine card "menu photo" with 5 blurred CJK text-lines, a gold scan-line sweeping once, 3 cream dish cards lifting off (karaage ¥550 / tamagoyaki ¥480 / edamame ¥320) with spring stagger. Footer chip: `ON-DEVICE ✓` pine-outlined.
- **P3 `LA COMMANDE`** — "Tick what you want. Press once. Your phone orders out loud — in their language." Sub: "The screen shows exactly what it's saying." Visual: pine card, cream 日本語 line (すみません、注文をお願いします。) + 14-bar gold/cream waveform animating 2s loop + circular ↺ button.
- **P4 `PARTOUT`** — "Basement ramen in Tokyo. 30,000 feet. No signal required." Sub: "Translation and ordering run on your phone. The cloud is optional — the meal isn't." Visual: cream map corner, dashed gold route curving into a tiny pin; a tilted stamp box, 2px pine double-border + `OFFLINE — INSIDE` tracked caps, 6% opacity grain, subtle ink-bleed at edges.
- **P5 `LE JOURNAL`** — "Every menu you decode becomes an entry." Sub: "Where you ate, what you ordered, what it cost." Visual: 3 menu cards fanned like a hand of cards (Tokyo · Japanese / Sevilla · Spanish / Madrid · Tapas bar). Stats `9 · 179 · 5` with onum numerals.
- **P6 `VOTRE TABLE`** — "Your table is ready." Sub: "Allow the camera and let's eat. The microphone can wait until you order." Primary CTA: pine pill "Scan your first menu" → requests camera then routes to capture. Ghost text-link: "Take the tour again". **No mic request on this page.**

After the first completed order ever, play a one-time "stamp" animation: a gold `PREMIER COUVERT ✓` stamp lands rotated -8° on the journal header.

## 7. Polish details

All hairlines 1px; page padding 28px; max text width 34ch per line; focus rings visible; every screen-reader label for CJK runs gets `lang="ja"`; empty journal state stays as already built.

## 8. Acceptance

6 pages swipe + tap-turnable, no horizontal scrollbar, dog-ear curl on turn, wordmark never wraps, zero `Nomayd` strings left, no gold-on-cream body text, reduced-motion path works, first-run ends at camera → capture.

## 9. Do NOT

Not saffron/jade/dark-mode (v1 palette is dead), no gradients as fills (foil or flat only), no glassmorphism, no emoji, no stock photos, no "Welcome! ✨" marketing copy, no 4 dots where there should be 6 pages, no permission asks before page 6.
