# Frontend Spec — every screen and state to build

Goal: you build the **complete** frontend against this list + docs/BACKEND_API.md, then we wire
mechanics. Nothing here requires new backend behavior except items marked 🔌 (I'll add those hooks).

## Screen map

```
Onboarding → Home ─┬→ Scan (camera) → Decoded Menu → Order Sheet → Speak Order ⇄ Listen (waiter)
                   ├→ Phrasebook (offline quick phrases)
                   ├→ History → Menu detail
                   └→ Settings (docs/SETTINGS_PAGE.md)
```

### 1. Onboarding (first run only) — *common miss*
- 3-panel pitch (scan → tick → it speaks), language quick-pick,
- **model status card**: “Downloading offline AI model… (works without it too)” — from `OnDeviceModel.status()/download()`,
- one-line honesty note: “On-device AI needs a Gemini Nano phone (Pixel 9+, S25+…). Yours: ✅/☁️”. 🔌 trivial status call exists already.

### 2. Permission priming — *store requirement, common miss*
Before the system dialog: a rationale sheet (“Camera = we read your menu photo on-device, nothing is uploaded.” / “Microphone = your phone listens for the waiter's reply on-device.”). Decline state must degrade gracefully (Settings deep-link).

### 3. Home
- One giant **Scan menu** button (thumb zone), destination-language chip,
- Recent menus (`Graph.menuDao.observeAll()` → Flow),
- **Connectivity/offline banner** + ✈️ ON_DEVICE vs ☁️ CLOUD mode pill (top of app, always visible) — judges watch for this.

### 4. Scan (camera)
- CameraX preview + menu guide frame + tap-to-focus + flash toggle,
- OCR progress state, blur/retake hint,
- manual language override chip (default auto).

### 5. Decoded Menu
- Restaurant context field (editable, saved to record),
- Dish cards: localName (big), romanized, englishName, description, price; chips: allergens ⚠️ / dietary / spice 🌶; confidence → subtle “low confidence” wobble icon (from `DecodedDish.confidence`),
- **checkbox + quantity stepper** on each card (the core loop),
- filter bar: dietary / allergen flags / search,
- source badge (ON_DEVICE/CLOUD) on the decode result,
- chunking edge case: long menus load section-by-section with a “decoding more…” footer 🔌.

### 6. Order Sheet (review)
- Selected dishes with qty, order style toggle (polite / just names), language verification cards
  (`spokenLocal` / `spokenRomanized` / `spokenEnglish` side by side), “likelyReplies” preview chips.

### 7. Speak Order — *the hero screen*
- Huge `spokenLocal` text **while TTS plays** (word-level highlight is 🔌 later; sentence-level now),
- romanized + English subtitle lines below,
- buttons: Speak again · Slow down 🔌(rate) · Show to waiter (fullscreen giant text) · Listen for reply,
- speaking state machine: idle → synthesizing → speaking (mic muted) → done.

### 8. Listen (waiter reply)
- Live partial transcript greyed (`Heard.Partial`), pulsing mic, auto-stop timer,
- Interpretation card: `heardLocal`, romanized, English, `needsFromUser`,
- Suggested response bubble → one tap speaks it (`suggestedResponseLocal`),
- `Heard.Failed` → retry + “type what they said” fallback 🔌 (ReplyInterpreter takes text — frontend can feed typed input today).

### 9. Phrasebook — *quick win, backend already done*
- Category tabs (greetings, ordering, allergies, payment, help), rows = `Graph.phraseTranslator.translate(phrase, from, to)` fully offline; each row speakable via OrderSpeaker.

### 10. History
- List of saved menus, detail view re-opens dish cards read-only, swipe-delete, empty state.

### 11. Settings — full spec in docs/SETTINGS_PAGE.md.

## Cross-cutting states (the difference between demo and store-quality)

- **Airplane mode everywhere**: every screen works; cloud-only features visibly dim with reason text.
- **Low-confidence / failed decode**: never a blank — show raw OCR text (“we read this, AI unsure”) + retry in cloud toggle.
- **Loading skeletons** for decode (Nano is fast, cloud isn't).
- **Empty states** with the “why” icon.
- **Accessibility**: contentDescription everywhere, TalkBack order = visual order, dynamic font up to 200% without clipping, ≥48dp targets, color isn't the only signal for allergens (icon + text), captions on all speech (we already show spoken text — that's our accessibility win, mention it in the submission!).
- **Localization**: all strings in `strings.xml` from day 1 (no hardcoded text — store reviewers + `values-*`).
- **RTL**: layouts mirror with `supportsRtl` (already on).

## Things you may still be missing (checklist answer)

1. Onboarding + model-download first-run flow
2. Permission rationale dialogs (store rule)
3. Persistent offline/cloud banner + per-result badges
4. Quantity steppers + “just dish names” toggle on order review
5. Show-to-waiter fullscreen mode (accessibility + quiet-restaurant use)
6. Phrasebook screen
7. Typed-reply fallback when STT fails
8. History delete + export
9. Settings (all of docs/SETTINGS_PAGE.md §1–8)
10. Low-confidence decode states
11. Privacy policy link + licenses screen (store rule)
12. First-run language pack hints (Settings §3)
