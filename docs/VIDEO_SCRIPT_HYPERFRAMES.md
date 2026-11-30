# nomad.eat — BuildHybrid Hackathon Video (Hyperframes Edition)
## 3-Minute Upbeat, Revolutionary Demo — Firebase-First

**Target:** 2:55 hard cut | **Framework:** Hyperframes (interactive UI/prototyping) | **Tone:** Upbeat, visionary, revolutionary | **Languages:** Spanish, Japanese, French (onboarding showcase)

---

## 1. Vision Spine (Why This Video Wins)

This video is not a demo. It's a **manifesto in motion**: the future of travel communication is **local, offline, instantaneous, accessible**. Every frame hammers this belief while anchoring it in Firebase hybrid inference.

The story arc:
1. **Problem** (0–8s): Language barriers kill travel experiences.
2. **Revolution** (8–45s): nomad.eat makes you a local—instantly, offline.
3. **How it works** (45–110s): Hybrid AI + on-device voice + visual anchoring = magic.
4. **Proof** (110–145s): Firebase PREFER_ON_DEVICE + seamless cloud fallback = reliability at scale.
5. **Impact** (145–175s): 1.4B travelers. No internet. No accounts. Pure communication.

---

## 2. Hyperframes Structure (Frame-by-Frame Delivery)

Each "frame" in Hyperframes is a swipeable/interactive screen. This script maps to 7 key frames + transitions.

| Frame | Title | Duration | Type | Content |
|-------|-------|----------|------|---------|
| 1 | HOOK: The Problem | 0:00–0:08 | Static + motion | "You can't read this menu." Printed Japanese menu, hands confused. |
| 2 | THE PROMISE | 0:08–0:30 | Interactive buttons | nomad.eat wordmark. Three language chips (Spanish, Japanese, French). User taps to preview. |
| 3 | ONBOARDING FLOW | 0:30–0:55 | Animated slides | 3-language sequence: camera icon → dish reading → voice order. Spanish → Japanese → French in rapid succession. |
| 4 | LIVE SCAN DEMO | 0:55–1:35 | Interactive camera sim | User "taps" to scan; realtime decoded menu appears with pills on photo. Badge: "✈ ON-DEVICE" glows. Firebase logo appears. |
| 5 | VOICE ORDER DANCE | 1:35–2:00 | Audio + animation | Tap → "Speak my order" (Japanese TTS plays, karaoke text highlights). Tap → "Listen" (waiter replies). Offline badge pulses. |
| 6 | HYBRID MAGIC | 2:00–2:30 | Code snippet + toggle | `InferenceMode.PREFER_ON_DEVICE` code animates in. Same photo: tap "Cloud" → badge flips. Split-screen before/after. Firebase + on-device both highlighted. |
| 7 | IMPACT FINALE | 2:30–2:55 | Stat cards + call-to-action | "1.4B travelers. 59 languages. $200 phone. Built with Firebase AI Logic." GitHub repo. Fade. |

---

## 3. Detailed Frame Breakdown

### **FRAME 1: HOOK — The Problem (0:00–0:08)**

**Visual:**
- Full-screen printed Japanese menu (kanji, tight spacing, prices).
- Hands hovering over it, fingers pointing at random dishes.
- Slight zoom + shake → confusion.

**VO (read with urgency, then relief):**
> "You're in Tokyo. You're hungry. You're completely lost. This menu might as well be a secret code."

**GFX:**
- Red "?" icon bounces on-screen (1–2 times).
- Menu text glitches momentarily (1 frame).

**Hyperframes action:** Static frame, 3 motion layers: menu photo, hands, question mark. Auto-plays, no interaction yet.

---

### **FRAME 2: THE PROMISE (0:08–0:30)**

**Visual:**
- Fade menu away. Clean, airy background (soft gradient: deep blue to teal).
- nomad.eat wordmark appears center, gold/bronze glow.
- Tagline emerges below: "Read. Order. Speak. Local."

**VO (warm, confident):**
> "Meet nomad.eat. Your app reads any menu, in any language—and orders for you, out loud, in the local language. All offline. All on your phone."

**Interactive elements (Hyperframes buttons):**
- Three chips appear below tagline:
  - 🇪🇸 **Spanish**
  - 🇯🇵 **Japanese**
  - 🇫🇷 **French**
- Each is tappable (hover state = glow).
- Tapping any one advances to FRAME 3, **but** Hyperframes can show a brief preview tooltip: "Tap a language to see onboarding flow."

**GFX:**
- Wordmark + tagline slide in from left/bottom, land with a soft bounce.
- Chips fade up with staggered timing.

**Hyperframes action:** User is invited to interact, but video continues on its own timeline if no tap. Auto-advance to Frame 3 at 22-second mark.

---

### **FRAME 3: ONBOARDING FLOW (0:30–0:55)**

This frame shows the three-language onboarding sequence **rapidly**, using **actual app screenshots** you record as demo footage. No mockups—just the real app.

**Visual structure:**
- 3 quick app screenshots, each 8–9 seconds:

**Sub-scene 3A: Spanish (0:30–0:38)**
- **APP RECORDING:** Onboarding screen with 🇪🇸 Spanish language selected.
- Shows the full onboarding flow as it exists in the app (model status, language picker, permission primers, etc.).

**VO:**
> "In Spanish, your phone becomes your waiter's translator. Tap the camera. Done."

---

**Sub-scene 3B: Japanese (0:38–0:46)**
- **APP RECORDING:** Same onboarding flow, 🇯🇵 Japanese language selected.
- Real app screens, real UI text in Japanese.

**VO:**
> "In Japanese, the same magic. Any language. Your phone gets it."

---

**Sub-scene 3C: French (0:46–0:55)**
- **APP RECORDING:** Same onboarding flow, 🇫🇷 French language selected.
- Real app screens, real UI text in French.

**VO:**
> "French. Urdu. Mandarin. All offline. All local. All instant."

---

**How to capture:**
- Record each language variant on the device using `adb shell screenrecord`.
- Ensure the onboarding flow is **complete and visible** (language picker → model status → permission rationale → ready state).
- Trim each clip to ~8–9 seconds in editing.
- Fade between clips smoothly (1–2 frame cross-fade).

**Hyperframes delivery:** These are **actual app recordings**, not Hyperframes-native mockups. Import them as video assets into the Hyperframes frame, set auto-advance at 55s mark.

---

### **FRAME 4: LIVE SCAN DEMO (0:55–1:35)**

**Visual:**
- Large camera viewfinder mockup (Hyperframes component).
- Printed Japanese menu fills the frame (same menu from Frame 1).
- Overlay: guide frame (dashed rectangle) + corner annotations: "ML Kit OCR · Gemini Nano" (small, top-right).

**Interactive:**
- **Tap zone:** center of viewfinder = "Scan button" (Hyperframes hotspot).
- When tapped, smooth transition: viewfinder fades, loading spinner (500ms), then **decoded menu appears**.

**VO (synced to scan):**
> "I point my phone at the menu. The camera sees kanji, hiragana, prices. ML Kit OCR on the phone reads every script—even mixed—instantly."

**Decoded menu (post-scan):**
- Photo of the same printed menu (now slightly dimmed as background).
- Dish pills appear *on top*, anchored to exact OCR positions.
- Each pill: 
  - **Dish name (local language):** 唐揚げ定食 (large, bold)
  - **Romanized:** Karaage Teishoku (smaller)
  - **English:** Fried Chicken Set (smaller, faded)
  - **Price:** ¥608
  - **Chips:** 🌶 Spicy · ⚠️ Soy
- **Badge (bottom-left):** ✈ ON-DEVICE (glowing, animated pulse)
- **Firebase logo:** Small, top-right, fades in after 1s. Caption: "Powered by Firebase AI."

**VO (continues over reveal):**
> "Gemini Nano, also on the phone, turns those raw lines into structured dishes—names, prices, allergens, spice levels. All in one second. No internet. See the badge? It ran on-device."

**GFX:**
- Pills slide in from the sides, landing on-photo. Staggered timing (3–5 pills visible).
- Badge glows with a subtle 1.5-second pulse loop.
- Firebase logo has a small "shimmer" animation (1 pass, then static).

**Hyperframes action:**
- Tap again (or swipe) to scroll down through more dishes—carousel motion (if designer wants interaction).
- Or auto-advance at 1:35 to Frame 5.

---

### **FRAME 5: VOICE ORDER DANCE (1:35–2:00)**

**Visual:**
- Same decoded menu from Frame 4, but now focused on the **order flow**.
- UI shows:
  - Dish cards with **checkbox + quantity spinners** (3–4 cards visible).
  - Live total price (animated counter).
  - **CTA button: "Speak My Order"** (large, gold, pulsing).

**Interaction (Hyperframes buttons):**
- Pre-ticked: 3 dishes already selected (karaage ×1, oyako ×1, salad ×1).
- Tap **"Speak My Order"** button → next scene.

**Voice order scene:**
- Full-screen Japanese text in **karaoke style** (highlight animation as words play):
> すみません、注文をお願いします。唐揚げ定食をみっつ。以上でお願いします。

- TTS audio plays (1–2 word-level highlights per second, following the speech).
- Below text: romanized + English translation (smaller, faded).
- **Offline badge** at bottom: ✈ 100% OFFLINE (animated pulse + chime sound).

**VO (speaks over TTS audio, ducks under it):**
> "I press Speak. The phone says the order out loud. In Japanese. Restaurant-polite. Every word on screen for the waiter—or for a deaf traveler. All offline."

**Listen interaction (Hyperframes button):**
- After TTS finishes (auto, ~4s), a "Listen" button appears.
- Tapping it shows:
  - Animated waveform (mic active).
  - Partial transcript fades in: "はい、かしこまりました。おすすめは..."
  - Translation appears: "Yes, certainly. The recommendation is..."
  - Chips (suggested replies) fade in below.
  - **Offline badge** still glowing.

**GFX:**
- Karaoke highlighting is smooth, word-level (not letter-level).
- Waveform is a **live animation** (3–4 bars pulsing in rhythm).
- Chips (reply buttons) have hover states (Hyperframes-native).

**Hyperframes action:**
- Tap a reply chip (e.g., "かしこまりました。ありがとうございます。") → brief confirmation ("Order placed!").
- Auto-advance to Frame 6 at 2:00.

---

### **FRAME 6: HYBRID MAGIC (2:00–2:30)**

**Visual:**
- Split-screen (or animated transition):
  - **Left side:** Code snippet from `HybridAi.kt`.
  - **Right side:** Same menu photo from before, **with toggle: "Offline" ↔ "Cloud"**.

**Code (left):**
```kotlin
private val INFERENCE_MODE = 
  InferenceMode.PREFER_ON_DEVICE

Firebase.ai(backend = GenerativeBackend.googleAI())
  .generativeModel(
      modelName = CLOUD_MODEL,
      onDeviceConfig = OnDeviceConfig(
          mode = INFERENCE_MODE,  // ← THE WHOLE POLICY
          modelOption = OnDeviceModelOption.STABLE
      ))
```

- Key line glows (orange highlight box around `PREFER_ON_DEVICE`).

**Menu (right):**
- Toggle switch (Hyperframes interactive): default = "Offline".
- Badge shows: ✈ ON-DEVICE.
- Tap toggle → badge flips to ☁️ CLOUD.
- Same menu photo, but badge changes.

**VO:**
> "The secret sauce? One line. `PREFER_ON_DEVICE`. It tells Firebase: try Gemini Nano first. If the phone can't, fall back to Firebase's cloud model. The badge always tells you which ran."

**VO (continues):**
> "Offline, it's instant and private. Cloud, it's fallback insurance. Same gateway. Same structured output. App Check keeps it secure. This is hybrid inference done right."

**GFX:**
- Code highlight animates in from top, lands with a subtle glow.
- Toggle switch has a satisfying "click" animation (Hyperframes component).
- Badge change is smooth (fade-out, fade-in with color shift).
- Firebase logo + "AI Logic" tagline appear in bottom-right, 2:20 mark.

**Hyperframes action:**
- User can tap toggle back-and-forth to see badge flip (interactive demo).
- Or auto-advance at 2:30 to Frame 7.

---

### **FRAME 7: IMPACT FINALE (2:30–2:55)**

**Visual:**
- Clean fade to dark background (charcoal).
- Stat cards appear sequentially (staggered, left-to-right):

**Card 1 (2:30–2:38):**
- Large number: **1.4B**
- Text below: "people travel every year"
- Icon: ✈️ plane
- Color: gold

**Card 2 (2:38–2:46):**
- Large number: **59**
- Text: "languages, offline"
- Icon: 🌐 globe
- Color: teal

**Card 3 (2:46–2:55):**
- Large text: **$200**
- Text: "phones. Planes. Subways."
- Icon: 📱 phone
- Color: bronze

**VO:**
> "One-point-four billion travelers. Fifty-nine languages. Works on a two-hundred-dollar phone, on a plane, in a subway with zero bars."

**Call to action (bottom, 2:50–2:55):**
- nomad.eat wordmark
- "Open source. Apache 2.0."
- GitHub link (small, legible): `github.com/rosiinante-alt/nomad.eat`
- "**Built with Firebase AI Logic**" (prominent)
- "#BuildHybridAI" hashtag

**VO (final 5 seconds):**
> "Open source. Built with Firebase AI Logic. The future of travel is local. And it doesn't need the internet."

**GFX:**
- Cards scale + rotate slightly as they appear (Hyperframes parallax).
- Numbers count up (or animate in with slight stagger).
- Final tagline appears with a soft glow, then holds.

**Hyperframes action:**
- End card is static; video finishes.
- Designer can add a "Learn more" button linking to GitHub (optional).

---

## 4. Runtime Budget (Locked)

| Frame | In–Out | Duration | Content |
|-------|--------|----------|---------|
| 1. Hook | 0:00–0:08 | 8s | Problem setup |
| 2. Promise | 0:08–0:30 | 22s | Wordmark + language chips |
| 3. Onboarding | 0:30–0:55 | 25s | Spanish → Japanese → French |
| 4. Live scan | 0:55–1:35 | 40s | Camera + decoded menu + badge + Firebase |
| 5. Voice order | 1:35–2:00 | 25s | Speak + Listen + offline badge |
| 6. Hybrid magic | 2:00–2:30 | 30s | Code + toggle + badge flip + cloud fallback |
| 7. Impact | 2:30–2:55 | 25s | Stat cards + CTA + Firebase tagline |
| | | **175s = 2:55** | VO ≈ 310 words @ 150 wpm (≈124s) + SFX (10s) + pauses (41s) |

**Pacing:** VO is upbeat, conversational, with intentional pauses before Firebase callouts. Narration ducks under audio (TTS, waveform SFX) where needed.

---

## 5. Firebase Emphasis Throughout (Hackathon Win Points)

| Moment | Firebase callout |
|--------|-----------------|
| Frame 4 | "Firebase AI" badge + logo appear after scan decode. |
| Frame 4 | "Powered by Firebase AI" caption. |
| Frame 6 | `Firebase.ai(backend = GenerativeBackend.googleAI())` code is **central**. |
| Frame 6 | "Firebase's cloud model" VO callout. |
| Frame 6 | "App Check keeps it secure" VO callout (Firebase security feature). |
| Frame 7 | "Built with Firebase AI Logic" (prominent end card). |

**Total Firebase mentions: 6–7 visible + verbal callouts = judges cannot miss it.**

---

## 6. Accessibility & Inclusivity

- **Karaoke text highlighting** (Frame 5) is the entire accessibility feature for deaf/non-speaking travelers.
- **VO is English**, but app UI shows all three languages (Spanish, Japanese, French) in Frame 3.
- **Color + icons** for allergens (not just chips).
- **Audio description:** Each badge, button, and stat card is described in VO.

---

## 7. Hyperframes Implementation Checklist

For the designer building this in Hyperframes:

- [ ] **Frame 1:** Static photo + motion (hands, zoom, glitch SFX).
- [ ] **Frame 2:** Animated wordmark + fade-in chips (tappable).
- [ ] **Frame 3:** Three sub-scenes, 3 cards each, language badges, auto-advance.
- [ ] **Frame 4:** Camera mockup (interactive tap = decode), pills animate on-photo, badges glow.
- [ ] **Frame 5:** Dish cards + quantity spinners, "Speak" button, karaoke animation (TTS audio plays), "Listen" scene with waveform.
- [ ] **Frame 6:** Code snippet (highlight animates), toggle switch (badge flips), Firebase logos.
- [ ] **Frame 7:** Stat cards count up, end card with links + Firebase tagline.

**Hyperframes-specific:**
- Use **interaction zones** (hotspots) for tappable areas.
- Use **motion layers** for parallax + parallax scrolling.
- Use **auto-play timings** for frame transitions (no manual click required).
- Export as **interactive prototype** (not video); users can click through or watch auto-play.
- **Audio:** Embed VO track + TTS audio + SFX (chimes, clicks, waveform pulse).

---

## 8. VO Script (Verbatim, ~310 words, reads naturally at 150 wpm)

**[Frame 1 — 8s]**
> "You're in Tokyo. You're hungry. You're completely lost. This menu might as well be a secret code."

**[Frame 2 — 22s, reads slower to let visuals land]**
> "Meet nomad.eat. Your app reads any menu, in any language—and orders for you, out loud, in the local language. All offline. All on your phone."
> *[Pause 1s while chips appear.]*
> "Three languages. Same magic."

**[Frame 3 — 25s, upbeat, rhythm-driven]**
> "In Spanish, your phone becomes your waiter's translator. Tap the camera. Done.
> In Japanese, the same magic. Any language. Your phone gets it.
> French. Urdu. Mandarin. All offline. All local. All instant."

**[Frame 4 — 40s, technical but accessible]**
> "I point my phone at the menu. The camera sees kanji, hiragana, prices. ML Kit OCR on the phone reads every script—even mixed—instantly.
> Gemini Nano, also on the phone, turns those raw lines into structured dishes—names, prices, allergens, spice levels. All in one second. No internet. See the badge? It ran on-device."
> *[Pause while pills animate.]*
> "Powered by Firebase AI."

**[Frame 5 — 25s, emotional + accessibility focus]**
> "I press Speak. The phone says the order out loud. In Japanese. Restaurant-polite. Every word on screen for the waiter—or for a deaf traveler. All offline.
> He answers. I listen. Speech-to-text on device translates it, and suggests what to say back."
> *[Pause while offline badge pulses.]*
> "That entire conversation just happened offline."

**[Frame 6 — 30s, hybrid inference deep-dive]**
> "The secret sauce? One line. `PREFER_ON_DEVICE`. It tells Firebase: try Gemini Nano first. If the phone can't, fall back to Firebase's cloud model. The badge always tells you which ran.
> Offline, it's instant and private. Cloud, it's fallback insurance. Same gateway. Same structured output. App Check keeps it secure. This is hybrid inference done right."

**[Frame 7 — 25s, impact + CTA]**
> "One-point-four billion travelers. Fifty-nine languages. Works on a two-hundred-dollar phone, on a plane, in a subway with zero bars.
> Open source. Built with Firebase AI Logic. The future of travel is local. And it doesn't need the internet."

---

## 9. Full Production Guide

All frame-level specs, shot lists, audio mix levels, FFmpeg assembly commands, Devpost sample text, and submission checklists live in `docs/PRODUCTION_GUIDE_COMPLETE.md`. This script is the narrative blueprint; that file is the production manual.

---

## 10. Why This Wins

| Criterion | How this script delivers |
|-----------|--------------------------|
| **Technological Implementation** | Hybrid AI gateway (Firebase PREFER_ON_DEVICE), on-device OCR + Nano, cloud fallback, badge proof, App Check security. Code is visible. Firebase is named. |
| **Quality of Idea** | Revolutionary angle: offline ordering in local language, accessible (karaoke text for deaf travelers), 1.4B market. Not just translation—full end-to-end experience. |
| **Design** | Upbeat, modern aesthetic. Interactive Hyperframes prototype shows fluidity. Visual anchoring (pills on photo), language chips, animated badges. Professional SaaS-demo vibe. |
| **Potential Impact** | 59 languages, works on $200 phones, no internet required, open source. Accessibility built in. Clear Firebase integration path for scaling. |

**Firebase emphasis:** 6+ explicit mentions + logos + code snippet + end card + "AI Logic" tagline. Impossible to miss.

**Revolutionary tone:** Every frame radiates confidence and possibility. Not "we built an app." "We just changed how travelers communicate forever."
