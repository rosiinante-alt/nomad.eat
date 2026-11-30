# nomad.eat — BuildHybrid Hackathon Video: Complete Production Guide
## Hyperframes + Screen Recording Implementation

**Deadline:** Mon Nov 30, 2026, 2:00 PM PT  
**Target duration:** 2:55 hard cut  
**Delivery format:** Hyperframes interactive prototype (exportable as MP4)  
**Device:** Samsung Galaxy S25 Ultra (or equivalent with Gemini Nano)

---

## PART A: VO SCRIPT (Final, Verbatim)

Read naturally at ~150 wpm with intentional pauses. Total: ~310 words, ~124 seconds of pure VO.

### Full VO Track (Marked with Timings & Pauses)

**[0:00–0:08] FRAME 1 — HOOK**

> You're in Tokyo. You're hungry. You're completely lost. This menu might as well be a secret code.

*[Pause 0.5s]*

---

**[0:08–0:30] FRAME 2 — PROMISE**

> Meet nomad.eat. Your app reads any menu, in any language—and orders for you, out loud, in the local language. All offline. All on your phone.

*[Hold 1.5s for chips to appear]*

> Three languages. Same magic.

*[Pause 0.5s, auto-advance to Frame 3]*

---

**[0:30–0:55] FRAME 3 — ONBOARDING (3 LANGUAGES)**

> In Spanish, your phone becomes your waiter's translator. Tap the camera. Done.

*[Pause 0.5s, app recording transitions to Japanese]*

> In Japanese, the same magic. Any language. Your phone gets it.

*[Pause 0.5s, app recording transitions to French]*

> French. Urdu. Mandarin. All offline. All local. All instant.

*[Pause 0.5s, auto-advance to Frame 4]*

---

**[0:55–1:35] FRAME 4 — LIVE SCAN DEMO**

> I point my phone at the menu. The camera sees kanji, hiragana, prices. ML Kit OCR on the phone reads every script—even mixed—instantly.

*[Pause 1s, tap to decode animation begins]*

> Gemini Nano, also on the phone, turns those raw lines into structured dishes—names, prices, allergens, spice levels. All in one second. No internet.

*[Pause 0.5s while pills animate onto photo]*

> See the badge? It ran on-device.

*[Hold 1s, Firebase logo fades in]*

> Powered by Firebase AI.

*[Pause 1s, auto-advance to Frame 5]*

---

**[1:35–2:00] FRAME 5 — VOICE ORDER DANCE**

> I press Speak. The phone says the order out loud. In Japanese. Restaurant-polite. Every word on screen for the waiter—or for a deaf traveler. All offline.

*[Pause 0.5s, karaoke text highlights while TTS audio plays (~4s internally, VO ducks under it)]*

*[Pause 1s, Listen button appears]*

> He answers. I listen. Speech-to-text on device translates it, and suggests what to say back.

*[Pause 1s while offline badge pulses]*

> That entire conversation just happened offline.

*[Pause 0.5s, auto-advance to Frame 6]*

---

**[2:00–2:30] FRAME 6 — HYBRID MAGIC**

> The secret sauce? One line. `PREFER_ON_DEVICE`. It tells Firebase: try Gemini Nano first. If the phone can't, fall back to Firebase's cloud model. The badge always tells you which ran.

*[Pause 0.5s, code snippet highlights, toggle appears]*

> Offline, it's instant and private. Cloud, it's fallback insurance. Same gateway. Same structured output. App Check keeps it secure. This is hybrid inference done right.

*[Pause 1s, Firebase logo + "AI Logic" tagline appears]*

*[Pause 0.5s, auto-advance to Frame 7]*

---

**[2:30–2:55] FRAME 7 — IMPACT FINALE**

> One-point-four billion travelers. Fifty-nine languages. Works on a two-hundred-dollar phone, on a plane, in a subway with zero bars.

*[Pause 1s while stat cards animate in]*

> Open source. Built with Firebase AI Logic. The future of travel is local. And it doesn't need the internet.

*[Hold 2s for end card, then fade to black]*

---

## PART B: FRAME-BY-FRAME PRODUCTION SPECS

### FRAME 1: HOOK — The Problem (0:00–0:08)

**Duration:** 8 seconds

**Visual components:**
1. **Background:** Full-screen printed Japanese menu (8.5" × 11", photographed flat on a table)
2. **Overlay:** Hands hovering over the menu, fingers pointing at random characters
3. **Motion:** Slight zoom-in + shake (adds confusion/urgency)
4. **GFX elements:**
   - Red question mark (?) bounces 2–3 times over the menu (1–2 seconds)
   - Single-frame glitch effect on menu text (0.3s, ~frame 50 of 240)

**How to build in Hyperframes:**
- Import printed menu photo (full-screen asset)
- Layer: hands video overlay (10s B-roll, centered)
- Layer: animated red "?" (Hyperframes motion element, 2s loop, 1–2s timing)
- Layer: glitch effect (1-frame flicker, opacity 0.6, timing ~frame 50)
- Audio: VO only (no SFX)

**Delivery timing:** Static hold on menu (0–3s) → zoom-in starts (3–5s) → hands move (throughout) → glitch + ? bounce (5–8s)

---

### FRAME 2: THE PROMISE (0:08–0:30)

**Duration:** 22 seconds

**Visual components:**
1. **Background:** Clean, airy gradient (deep blue `#0D1E44` to teal `#1F7A7E`, diagonal)
2. **Logo animation:** nomad.eat wordmark (gold `#D4AF37`, centered, slides in from left with bounce ease-out)
3. **Tagline:** "Read. Order. Speak. Local." (appears below logo, fade-in, 0.5s delay)
4. **Language chips (interactive):**
   - 🇪🇸 **Spanish** (tappable hotspot)
   - 🇯🇵 **Japanese** (tappable hotspot)
   - 🇫🇷 **French** (tappable hotspot)
   - Layout: horizontal, centered, staggered fade-in (0.2s between each)
   - Hover state: glow effect (box-shadow: `0 0 20px rgba(212, 175, 55, 0.6)`)

**How to build in Hyperframes:**
- Create gradient background layer
- Import/render nomad.eat wordmark SVG
- Animate wordmark: transform `translateX(-100px)` to `0`, scale `0.8` to `1`, easing: cubic-bezier(0.68, -0.55, 0.265, 1.55) [bounce] (0.6s)
- Animate tagline: opacity `0` to `1`, delay 0.5s (0.4s duration)
- Create three language chips (Hyperframes buttons with interaction zones)
- Stagger fade-in: each chip appears 0.2s apart (0.3s each, opacity `0` to `1`)
- Add glow hover state (CSS: `box-shadow` or Hyperframes native hover effect)

**Interaction logic:**
- Each chip is tappable but does not advance frame; reveals a brief tooltip ("Tap a language to see onboarding flow")
- Video auto-advances to Frame 3 at 22-second mark regardless of user action

**Audio:** VO only

---

### FRAME 3: ONBOARDING (3 LANGUAGES) (0:30–0:55)

**Duration:** 25 seconds

**Visual components:**
1. **Sub-scene 3A: Spanish (0:30–0:38, ~8s)**
   - **Asset:** Screen recording of nomad.eat onboarding in Spanish
   - **What to record:** Full onboarding flow (language selection → model status → permission primers → ready state)
   - **Recording specs:** `adb shell screenrecord --size 1080x1920 onboarding_spanish.mp4` (at least 10s, trim to 8s in edit)
   - **Transition in:** Fade-in (0.3s)
   - **Transition out:** Fade-out (0.3s, overlaps with next scene fade-in)

2. **Sub-scene 3B: Japanese (0:38–0:46, ~8s)**
   - **Asset:** Screen recording of nomad.eat onboarding in Japanese
   - **Recording specs:** `adb shell screenrecord --size 1080x1920 onboarding_japanese.mp4`
   - **Same flow, different language**
   - **Transition:** Cross-fade with Spanish (0.3s overlap)

3. **Sub-scene 3C: French (0:46–0:55, ~9s)**
   - **Asset:** Screen recording of nomad.eat onboarding in French
   - **Recording specs:** `adb shell screenrecord --size 1080x1920 onboarding_french.mp4`
   - **Same flow, different language**
   - **Transition:** Cross-fade with Japanese (0.3s overlap)

**How to build in Hyperframes:**
- Import three video assets (each trimmed to 8–9s)
- Stack them in a single frame with cross-fade transitions
- Timing: 
  - Spanish: 0:00–0:08 (of frame time)
  - Fade: 0:07.7–0:08.3 (0.6s cross-fade)
  - Japanese: 0:08–0:16
  - Fade: 0:15.7–0:16.3
  - French: 0:16–0:25
- Auto-advance at 25-second mark

**Audio:** VO only (no app audio from recordings; mute or duck the recorded audio if needed)

**Recording checklist:**
- [ ] Device in portrait mode (1080×1920)
- [ ] Do Not Disturb ON, notifications cleared
- [ ] Brightness fixed at 60%
- [ ] Language setting (Spanish → Japanese → French in system settings or in-app language picker)
- [ ] Airplane mode OFF (for onboarding to load model status correctly)
- [ ] Record until entire onboarding flow completes (10–15s per language)
- [ ] Trim to 8–9s per clip, keeping the most representative part of the flow

---

### FRAME 4: LIVE SCAN DEMO (0:55–1:35)

**Duration:** 40 seconds

**Visual components:**

**Part A: Camera viewfinder (0:55–1:10, ~15s)**
1. **Background:** Camera viewfinder mockup (full-screen, 1080×1920 portrait)
   - Guides: dashed rectangle (guide frame), centered
   - Printed Japanese menu fills most of the frame (same menu from Frame 1)
   - Top-left corner: "ML Kit OCR · Gemini Nano" (small, 12pt, light gray, with icons)
2. **Scan button:** Tap hotspot in center of viewfinder (highlighted on user hover)
3. **Motion:** Slight camera panning effect (slow push-in, 0.3 pixels per frame, very subtle)
4. **SFX:** Camera shutter sound (0.2s, plays on tap)

**How to build in Hyperframes:**
- Full-screen video asset OR photo + motion layer (if video, record on actual device with `adb shell screenrecord`, showing camera preview; if photo, use static image with slow zoom animation)
- Overlay: guide frame (SVG or Hyperframes shape element, dashed stroke `#CCCCCC`, width 2px)
- Overlay: "ML Kit OCR · Gemini Nano" text label (top-left, 10px margin, `#999999`)
- Create tap hotspot (Hyperframes interaction zone) in center
- Add gentle zoom animation (transform scale `1` to `1.03`, easing: ease-in-out, 15s)

**Interaction:** User taps → next part (decode animation). Or auto-advance at 15-second mark.

---

**Part B: Decoded menu with pills (1:10–1:35, ~25s)**
1. **Background:** Same printed menu photo (now slightly dimmed, opacity 0.6)
2. **Foreground:** Decoded dish pills animate in
   - Layout: pills anchored to exact positions on the menu where dishes appear
   - Each pill contains:
     - **Japanese name:** 唐揚げ定食 (22pt, bold, gold `#D4AF37`)
     - **Romanized:** Karaage Teishoku (14pt, gray `#666666`)
     - **English:** Fried Chicken Set (12pt, light gray `#999999`)
     - **Price:** ¥608 (16pt, bold, gold)
     - **Allergen/dietary chips:** 🌶 Spicy · ⚠️ Soy (10pt, icons inline)
   - Styling: rounded rectangle (8px border-radius), background `rgba(255, 255, 255, 0.95)`, subtle shadow
3. **Badge (bottom-left, 1:15–1:35):**
   - **Badge text:** ✈ ON-DEVICE (or "Offline · on-device")
   - **Style:** pill-shaped, background `#1F7A7E` (teal), text white, 12pt
   - **Animation:** 1.5-second pulse loop (opacity: `1` → `0.7` → `1`, easing: ease-in-out)
4. **Firebase logo (top-right, appears ~1:20)**
   - Firebase wordmark or logo (white/light on dark)
   - Size: ~100×40px
   - Animation: fade-in over 1s, then static
   - Caption below: "Powered by Firebase AI" (10pt, light gray)

**How to build in Hyperframes:**
- Import decoded menu photo as base layer
- Apply darkening filter (opacity 0.6 or brightness -20%)
- Create pill elements (Hyperframes shape elements or imported SVG icons)
- Animate each pill: 
  - Entry: `scaleY(0)` → `1`, originY 50%, duration 0.4s, staggered (each pill 0.1–0.15s apart)
  - Hold: static
  - Set z-index to appear on top of dimmed photo
- Create badge element (Hyperframes shape element)
- Animate badge: custom pulse animation (keyframes: 0% opacity 1, 50% opacity 0.7, 100% opacity 1), duration 1.5s, infinite loop
- Create Firebase logo layer, fade-in at 1:20 (1s duration)
- Text caption below logo, fade-in simultaneously

**SFX:** 
- Camera shutter sound (0.2s, on tap)
- Soft "swish" or "pop" sound as each pill animates in (10ms per pill, very subtle)
- Optional: subtle "ding" when badge appears (0.1s)

**Audio:** VO ducks under pill animations; VO resumes normal volume at "See the badge?"

---

### FRAME 5: VOICE ORDER DANCE (1:35–2:00)

**Duration:** 25 seconds

**Part A: Order review (1:35–1:45, ~10s)**
1. **Background:** Same decoded menu (full brightness, pills still visible)
2. **UI overlays:**
   - Dish cards (3–4 visible) with:
     - Dish name + price
     - **Checkbox:** pre-ticked for 3 dishes
     - **Quantity spinner:** ×1 for each
   - **Live total:** "Total: ¥1,614" (16pt, bold, animated counter that ticks up as user "adds" dishes)
   - **CTA button:** "Speak My Order" (large, gold background `#D4AF37`, rounded, centered at bottom, text: 16pt white, bold)

**How to build in Hyperframes:**
- Layer dish cards on top of menu photo (semi-transparent white background, 85% opacity)
- Create checkbox elements (Hyperframes interaction zones, state: checked)
- Create quantity spinners (Hyperframes interaction zones or static display, showing ×1)
- Create total counter: animated number (opacity transition, then settle at ¥1,614)
- Create "Speak My Order" button (Hyperframes interaction zone, hover glow effect)
- Timing: static hold (0–8s), then total counter animates (8–10s)

---

**Part B: Karaoke TTS (1:45–1:52, ~7s)**
1. **Layout:** Full-screen, centered text
2. **Text (karaoke style, word-by-word highlighting):**
   - Display text: `すみません、注文をお願いします。唐揚げ定食をみっつ。以上でお願いします。`
   - Font: 28pt, bold, center-aligned, gold `#D4AF37`
   - Highlight animation: each word gets a bright highlight (white/light gold background, 0.2s, moves word-by-word as audio plays)
3. **Subtitle lines (smaller):**
   - Romanized: `Sumimasen, chuumon o onegaishimasu. Karaage teishoku o mittsu. Ijou de onegaishimasu.` (14pt, gray `#666666`)
   - English: `Excuse me, I'd like to order. Three karaage sets. That's all, please.` (12pt, light gray `#999999`)
4. **Background:** Soft gradient (same as Frame 2, or dark overlay)
5. **Badge (top-left):** ✈ 100% OFFLINE (teal, pulsing, same as before)

**Audio:**
- **Japanese TTS audio plays (internal, embedded):** `すみません、注文をお願いします。唐揚げ定食をみっつ。以上でお願いします。` (~4s duration)
- **VO (ducks under TTS, sits at -6dB):** "I press Speak. The phone says the order out loud. In Japanese. Restaurant-polite..." (speaks over first ~2s of TTS, then VO pauses)
- **SFX:** None during TTS; all audio is natural speech

**How to build in Hyperframes:**
- Create full-screen text layer (Japanese, 28pt, gold)
- Embed TTS audio track (or link to Firebase TTS API call, or pre-recorded audio)
- Create karaoke highlighting animation:
  - Keyframes: highlight moves word-by-word at ~1-second intervals
  - Use `mark` tags or CSS pseudo-elements to target each word
  - Animate with JavaScript or CSS animation (if Hyperframes supports it)
  - Fallback: fade in/out of full text with highlight color shifting (less precise, but acceptable)
- Layer: romanized + English subtitles (static, fade-in at start)
- Layer: offline badge (top-left, pulsing animation)
- Timing: 0–1s fade-in, 1–5s karaoke + TTS, 5–7s fade-out

---

**Part C: Listen mode (1:52–2:00, ~8s)**
1. **Layout:** Full-screen, upper half: animated waveform, lower half: translation + reply chips
2. **Waveform animation:**
   - 4–6 vertical bars (each ~20px wide), pulsing in rhythm (simulating live audio)
   - Animation: each bar scales up/down with staggered timing, ~0.5s cycle
   - Color: gold `#D4AF37`
   - Speed increases then stabilizes (shows real-time processing)
3. **Partial transcript (fades in after 1s):**
   - Display: `はい、かしこまりました。おすすめは...` (18pt, gray `#666666`, center)
   - Below: English translation: `Yes, certainly. The recommendation is...` (14pt, light gray)
4. **Reply chips (appear after 2s):**
   - 3–4 suggested reply options (each a small pill-shaped button):
     - 🇯🇵 "かしこまりました。ありがとうございます。" (12pt, white text)
     - 🇯🇵 "そうですね。いただきます。" (12pt, white text)
     - 🇯🇵 "ありがとうございます。" (12pt, white text)
   - Background: teal `#1F7A7E`, rounded (6px), padding 10px 16px
   - Hover: brighter teal, slight scale (1.05)
5. **Mic icon (center-top):** animated pulse (opacity: `1` → `0.5` → `1`, 1s cycle)
6. **Badge:** ✈ 100% OFFLINE (bottom-left, still pulsing)

**How to build in Hyperframes:**
- Create waveform bars (SVG or canvas animation, 4–6 bars)
- Animate each bar: keyframes `scaleY(0.3) → 1 → 0.3`, duration 0.5s, staggered start times
- Partial transcript layer: fade-in at 1s, opacity `0` → `1` (0.5s)
- Reply chips: Hyperframes buttons, staggered fade-in starting at 2s (3 buttons, 0.1s stagger)
- Mic icon (top-center, animated pulse, same as badge)
- Offline badge (bottom-left, pulsing)

**Interaction:**
- Tappable reply chips (optional, can trigger confirmation state; not required for video)
- Auto-advance at 8-second mark

**SFX:**
- Mic "on" beep (0.1s, plays at start of Listen mode)
- Waveform "shimmer" or subtle ambient sound (optional, very low volume, -12dB)
- Reply chip hover sound (optional, only if user interacts)

**Audio:**
- VO (ducked to -6dB, plays over waveform): "He answers. I listen. Speech-to-text on device translates it, and suggests what to say back." (~3s)
- VO pause (1–2s)
- VO resumes (normal volume): "That entire conversation just happened offline." (~2s)

---

### FRAME 6: HYBRID MAGIC (2:00–2:30)

**Duration:** 30 seconds

**Part A: Code snippet (2:00–2:15, ~15s)**
1. **Layout:** Left half of screen, code editor mockup
2. **Code (from `HybridAi.kt`, lines 86–90):**
   ```kotlin
   /** Competition policy: always try Gemini Nano before Firebase cloud. */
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
3. **Styling:**
   - Font: Monaco or Courier New, 11pt (legible at 1080px width)
   - Theme: dark (background `#1E1E1E`, text `#D4D4D4`)
   - Line numbers: `#858585` (optional, can omit for video)
   - Keywords: `#569CD6` (blue)
   - Strings: `#CE9178` (orange)
   - Comments: `#6A9955` (green)
4. **Highlight box:**
   - Orange/gold box around `InferenceMode.PREFER_ON_DEVICE` line
   - Animation: appear at 2–3s, glow effect (box-shadow: `0 0 10px rgba(212, 175, 55, 0.8)`)
   - Pulse: 1s cycle (opacity glow)

**How to build in Hyperframes:**
- Left pane: code background (`#1E1E1E`), import code as SVG text or render from HTML `<pre>` element
- Syntax highlighting: apply CSS classes or inline styles per token
- Highlight box: SVG rectangle element, positioned over target line, animate opacity/glow
- Timing: code appears at 0s (fade-in 0.3s), highlight box appears at 2s (glow animation)

---

**Part B: Toggle + badge flip (2:15–2:30, ~15s)**
1. **Layout:** Right half of screen (or full-screen after code fades)
2. **Menu photo:** Same decoded menu from Frame 4, full brightness
3. **Toggle control (top-center):**
   - Two-state toggle: "Offline" ↔ "Cloud"
   - Default state: "Offline" (selected)
   - Style: rounded pill with two buttons, white text, background teal `#1F7A7E`
   - Animation on toggle: smooth slide (0.3s), background color change
4. **Badge (bottom-left):**
   - Default (Offline): ✈ ON-DEVICE (teal, pulsing)
   - After toggle: ☁️ CLOUD (gray `#999999`, pulsing differently)
   - Transition: fade-out (0.3s), fade-in (0.3s)
5. **Firebase logo:** Appears at 2:28 (bottom-right), fade-in (0.5s)
6. **Caption:** "Built with Firebase AI Logic" (appears with logo, 12pt, gold)

**How to build in Hyperframes:**
- Right pane OR full-screen after code fades
- Import decoded menu photo
- Create toggle control (Hyperframes buttons or custom HTML)
- Create toggle state machine: on click, toggle switches, badge updates
- Badge layer: ON-DEVICE (teal, pulsing) initially; on toggle click, fade out, change to CLOUD (gray), fade in
- Firebase logo + caption: fade-in at 2:28
- Timing:
  - Code + photo visible (0–8s)
  - User can toggle, or auto-advance (default: auto-advance at 15s)
  - Firebase logo appears (13–15s)

**Interaction:**
- Toggle is tappable (simulates clicking between Offline/Cloud)
- Tapping shows badge flip in real-time
- Or video auto-advances without user interaction

**SFX:**
- Toggle "click" sound (0.15s, plays on toggle state change)
- Badge change "whoosh" (0.2s, plays during fade-out/fade-in)
- Optional: subtle "shimmer" when Firebase logo appears

**Audio:**
- VO (normal volume): "The secret sauce? One line. `PREFER_ON_DEVICE`. It tells Firebase: try Gemini Nano first. If the phone can't, fall back to Firebase's cloud model. The badge always tells you which ran." (~6s)
- VO pause (0.5s)
- VO resumes: "Offline, it's instant and private. Cloud, it's fallback insurance. Same gateway. Same structured output. App Check keeps it secure. This is hybrid inference done right." (~7s)
- VO pause (0.5s)
- Auto-advance to Frame 7 at 30s

---

### FRAME 7: IMPACT FINALE (2:30–2:55)

**Duration:** 25 seconds

**Visual components:**

**Part A: Stat cards (2:30–2:50, ~20s)**
1. **Layout:** Center-aligned, staggered appearance (bottom-to-top entrance)
2. **Card 1: "1.4B" (appears at 2:30)**
   - Large number: **1.4B** (48pt, bold, gold `#D4AF37`)
   - Text: "people travel every year" (18pt, gray `#666666`)
   - Icon: ✈️ plane (32pt, top-left corner, opacity 0.6)
   - Card background: dark overlay or transparent
   - Animation: scale up from center (0.5s), easing: cubic-bezier(0.34, 1.56, 0.64, 1) [overshoot]
   - Duration on-screen: 7s
3. **Card 2: "59" (appears at 2:38)**
   - Large number: **59** (48pt, bold, teal `#1F7A7E`)
   - Text: "languages, offline" (18pt, gray `#666666`)
   - Icon: 🌐 globe (32pt, top-left)
   - Animation: same as Card 1 (scale, 0.5s)
   - Duration on-screen: 7s
4. **Card 3: "$200" (appears at 2:46)**
   - Large text: **$200** (48pt, bold, bronze `#8B7355`)
   - Text: "phones. Planes. Subways." (18pt, gray `#666666`)
   - Icon: 📱 phone (32pt, top-left)
   - Animation: same as Card 1 (scale, 0.5s)
   - Duration on-screen: 5s

**How to build in Hyperframes:**
- Create three card elements (divs or Hyperframes shape elements)
- Each card: title (large), subtitle, icon
- Animate entrance: keyframes `scale(0) → 1`, duration 0.5s, easing overshoot
- Stagger appearance: Card 1 at 0s, Card 2 at 0.8s, Card 3 at 1.6s
- Each card holds for 5–7s, then fades out (0.5s fade-out)

---

**Part B: End card (2:50–2:55, ~5s)**
1. **Background:** Same gradient as Frame 2 (deep blue to teal)
2. **nomad.eat wordmark:** Center, gold `#D4AF37`, large (100×100px)
3. **Text (stacked below wordmark):**
   - "Open source. Apache 2.0." (16pt, gold, bold)
   - "nomad.eat" (20pt, gold, bold, with emoji icon 🍽️)
   - GitHub link: `github.com/rosiinante-alt/nomad.eat` (14pt, light gray, underlined)
   - **"Built with Firebase AI Logic"** (18pt, gold, bold) — prominent
   - "#BuildHybridAI" (14pt, light gray, hashtag style)
4. **Animation:** Cards fade out, end card fades in (0.5s cross-fade)

**How to build in Hyperframes:**
- Create end card background (gradient layer)
- Import nomad.eat wordmark SVG
- Stack text layers below (all center-aligned)
- Fade-in animation: opacity `0` → `1`, duration 0.5s
- Hold for 5s
- Optional: add subtle parallax or slight scale (1.02) for visual interest

**SFX:**
- Stat card entrance "pop" sound (0.1s, plays when each card appears)
- End card "settle" sound (0.2s, low tone, plays on fade-in)

**Audio:**
- VO (normal volume): "One-point-four billion travelers. Fifty-nine languages. Works on a two-hundred-dollar phone, on a plane, in a subway with zero bars." (~5s, plays as cards appear)
- VO pause (0.5s)
- VO resumes: "Open source. Built with Firebase AI Logic. The future of travel is local. And it doesn't need the internet." (~5s)
- VO pause (1s, silence)
- Fade to black (1s)

**Timing:** VO and cards sync up; each stat is called out as its card appears.

---

## PART C: AUDIO SPECIFICATION

### VO Track
- **Recording specs:** 48 kHz, 16-bit mono, WAV format
- **Narration pace:** 150 wpm (natural, conversational)
- **Tone:** Upbeat, confident, with intentional pauses for emphasis
- **Pronunciation notes:** 
  - "nomad.eat" → "nomad dot eat" (clear, two syllables)
  - Japanese words (Karaage, Oyako, etc.) → natural pronunciation or as written (let VO narrator decide)
- **Delivery:** Read as single continuous track, then edit in pauses per timing spec (see VO Script section above)

### Embedded Audio (TTS + Waiter line)
- **Japanese TTS audio:** `すみません、注文をお願いします。唐揚げ定食をみっつ。以上でお願いします。`
  - Duration: ~4 seconds
  - Source: Firebase TTS API (google.cloud.texttospeech) or device TTS (Android TextToSpeech)
  - Format: 48 kHz, mono (match VO track)
  - Volume: -3dB (slightly lower than VO)
  - Placement: Frame 5, Part B (1:45–1:52)
- **Waiter reply line (optional, for Listen demo):** `はい、かしこまりました。おすすめは唐揚げ定食です。`
  - Duration: ~2.5 seconds
  - Format: same as TTS
  - Volume: -6dB (quieter, simulates distant speaker)
  - Placement: Frame 5, Part C (1:52–2:00)

### SFX (Sound Effects)
- **Camera shutter:** 0.2s, ~200Hz tone (brief click)
- **Pill pop/whoosh:** 0.15s each, pulsing pitch (100Hz down to 80Hz)
- **Offline badge pulse tone:** 0.1s beep (500Hz), plays every 1.5s
- **Mic on beep:** 0.1s (600Hz)
- **Toggle click:** 0.15s (soft "tick", ~300Hz)
- **Badge flip whoosh:** 0.2s (downward sweep, 400Hz → 200Hz)
- **Stat card pop:** 0.1s (ascending pitch, 400Hz → 600Hz)
- **End card settle:** 0.2s (low tone, 100Hz)

**All SFX:** Volume -18dB (very subtle, sits under VO and music if added)

### Audio Mix (Rough levels)
| Track | Level | Notes |
|-------|-------|-------|
| VO | 0 dB | Main track, steady throughout |
| TTS (Japanese) | -3 dB | Plays during karaoke, sits under VO |
| SFX (all) | -18 dB | Subtle; never dominates |
| Silence/pauses | n/a | Intentional breathing room between beats |

---

## PART D: HYPERFRAMES FRAME STRUCTURE & EXPORT

### Frame-by-frame breakdown for Hyperframes assembly:

| Frame # | Title | Duration | Key layers | Interaction | Auto-advance |
|---------|-------|----------|-----------|-------------|--------------|
| 1 | HOOK | 8s | Menu photo + hands + ?, glitch SFX | None (static) | Yes, 8s |
| 2 | PROMISE | 22s | Gradient BG, wordmark (animate), tagline, 3 language chips (tappable) | Chips tap-able (preview tooltips) | Yes, 22s |
| 3 | ONBOARDING | 25s | 3 video assets (Spanish, Japanese, French), cross-fade transitions | None (auto-play videos) | Yes, 25s |
| 4 | LIVE SCAN | 40s | Camera viewfinder (tappable) → decoded menu (pills animate in), badge + Firebase logo, GFX | Tap to scan → decode animation (or auto-advance) | Yes, 40s |
| 5 | VOICE ORDER | 25s | Dish cards + order review, Speak button (tap) → karaoke TTS (auto-play) → Listen mode (waveform + reply chips) | Tap "Speak" or "Listen" (optional; auto-advances) | Yes, 25s |
| 6 | HYBRID MAGIC | 30s | Code snippet (highlight animates) + menu photo (toggle Offline ↔ Cloud, badge flips), Firebase logo (fade-in) | Toggle tappable (badge flips) or auto-advance | Yes, 30s |
| 7 | IMPACT | 25s | Stat cards (scale in, stagger), end card (fade-in) with nomad.eat, GitHub link, Firebase tagline | None (static) | Yes, 25s |

### Export procedure (Hyperframes to MP4):

1. **Render each frame individually** (if Hyperframes does not support frame-to-frame export):
   - Frame 1: 0:00–0:08 (480 frames @ 60fps)
   - Frame 2: 0:08–0:30 (1,320 frames @ 60fps)
   - Frame 3: 0:30–0:55 (1,500 frames @ 60fps)
   - Frame 4: 0:55–1:35 (2,400 frames @ 60fps)
   - Frame 5: 1:35–2:00 (1,500 frames @ 60fps)
   - Frame 6: 2:00–2:30 (1,800 frames @ 60fps)
   - Frame 7: 2:30–2:55 (1,500 frames @ 60fps)
   - Total: 10,500 frames @ 60fps = 175 seconds (2:55)

2. **If Hyperframes has built-in video export:**
   - Use File → Export → MP4
   - Settings: 1080×1920 resolution, 60 fps, H.264 codec, AAC audio
   - Output filename: `nomad_eat_buildhybrid_draft.mp4`

3. **If manual assembly required (using FFmpeg):**
   ```bash
   # Concatenate individual frame videos and audio
   ffmpeg -f concat -safe 0 -i frames_list.txt -i vo_audio.wav -c:v libx264 -preset medium -crf 23 -c:a aac -b:a 128k nomad_eat_buildhybrid_final.mp4
   ```
   - `frames_list.txt` lists each frame video in sequence
   - `vo_audio.wav` is the final mixed audio (VO + TTS + SFX)

4. **Verification:**
   ```bash
   ffprobe nomad_eat_buildhybrid_final.mp4
   # Check: Duration should be 00:02:55.xx (not exceeding 00:02:55.00)
   # Check: Resolution 1080×1920
   # Check: Video codec H.264, audio codec AAC
   ```

5. **Upload to YouTube:**
   - Visibility: **Public** (not Unlisted or Private)
   - Title: `nomad.eat — BuildHybrid Hackathon Demo (Firebase AI Logic)`
   - Description:
     ```
     nomad.eat: Read any menu, order in any language, all offline.
     
     Built with Firebase AI Logic for the #BuildHybridAI hackathon.
     
     GitHub: https://github.com/rosiinante-alt/nomad.eat
     Open source, Apache 2.0.
     
     Features:
     - On-device OCR (ML Kit) + Gemini Nano inference
     - Firebase cloud fallback with PREFER_ON_DEVICE policy
     - 59 languages, $200 phones, works offline
     - Text-to-speech + speech-to-text, all on-device
     - Accessible: karaoke text + no internet required
     ```
   - Wait for processing to complete (usually 1–5 minutes)

---

## PART E: PRODUCTION TIMELINE & CHECKLIST

### Phase 1: Preparation (Do ASAP)

- [ ] **Record onboarding screens** (Spanish, Japanese, French)
  - Device: S25 Ultra in portrait mode
  - Command: `adb shell screenrecord --size 1080x1920 onboarding_spanish.mp4` (repeat for each language)
  - Duration: 10–15s each, trim to 8–9s in Frame 3 edit
  - Files: `onboarding_spanish.mp4`, `onboarding_japanese.mp4`, `onboarding_french.mp4`

- [ ] **Prepare GFX assets** (images, SVGs, design files)
  - Printed Japanese menu photo (high res, well-lit, flat on table)
  - nomad.eat wordmark (SVG or PNG, transparent background)
  - Language chip graphics (Spanish, Japanese, French)
  - Firebase logo (official, PNG or SVG)
  - Stat card graphics (1.4B, 59, $200 designs)
  - Badge designs (✈ ON-DEVICE, ☁️ CLOUD, ✈ 100% OFFLINE)
  - Code snippet screenshot (high contrast, legible font size)

- [ ] **Record VO narration**
  - Use high-quality USB condenser mic (Audio-Technica AT2020, Rode NT1, etc.)
  - Quiet room, foam dampening
  - Format: WAV, 48 kHz, 16-bit mono
  - Multiple takes (aim for 2–3 good reads per segment)
  - File: `vo_track.wav` (full 2:55)

- [ ] **Generate/record TTS audio**
  - Japanese order: `すみません、注文をお願いします。唐揚げ定食をみっつ。以上でお願いします。`
  - Use Firebase TTS API or Android device TTS
  - Format: WAV, 48 kHz, 16-bit mono, ~4s duration
  - File: `tts_japanese_order.wav`

- [ ] **Set up Hyperframes project**
  - Create new Hyperframes document/project
  - Import/organize all asset files
  - Create 7 frame structure

### Phase 2: Frame Building in Hyperframes (Mid-week)

- [ ] **Frame 1: HOOK** — Build menu + hands + glitch, finalize timing
- [ ] **Frame 2: PROMISE** — Animate wordmark, add language chips, test interactions
- [ ] **Frame 3: ONBOARDING** — Import video assets, set up cross-fades, verify audio is muted
- [ ] **Frame 4: LIVE SCAN** — Camera mockup + tap interaction, decode animation, pill layout, badges, Firebase logo
- [ ] **Frame 5: VOICE ORDER** — Dish cards, Speak button, karaoke animation, Listen mode (waveform + replies)
- [ ] **Frame 6: HYBRID MAGIC** — Code snippet + highlight, toggle + badge flip, Firebase logo + caption
- [ ] **Frame 7: IMPACT** — Stat cards (scale animations), end card, verify text/links readable

### Phase 3: Audio Mixing & Assembly (Thu–Fri)

- [ ] **Assemble audio mix:**
  - Import VO track
  - Layer TTS (Japanese order) at 1:45–1:52, volume -3dB
  - Add SFX (pops, clicks, whoosh) at designated timestamps, volume -18dB
  - Export final mix: `audio_mixed.wav` (48 kHz, mono, 2:55 duration)

- [ ] **Hyperframes export:**
  - Render all frames to MP4 (or use built-in export)
  - Verify duration = 2:55 exactly (use ffprobe)
  - Check resolution 1080×1920, 60fps

- [ ] **FFmpeg assembly (if needed):**
  - Mux video + audio into final MP4
  - Command: `ffmpeg -i video_frames.mp4 -i audio_mixed.wav -c:v copy -c:a aac -shortest output.mp4`
  - Verify final file: duration, codecs, resolution

### Phase 4: QA & Submission (Fri–Sat)

- [ ] **Final check:**
  - Play through entire video (all 2:55)
  - Verify VO is clear, timing matches visuals
  - Check TTS audio (Japanese order) is audible
  - Confirm badges/logos visible
  - Ensure end card text (GitHub, Firebase tagline) is readable

- [ ] **Upload to YouTube:**
  - Set visibility to **Public**
  - Wait for processing (1–5 min)
  - Copy final YouTube link

- [ ] **Devpost submission:**
  - Add YouTube link to submission
  - Add GitHub repo link
  - Write submission description (see Part E sample, below)
  - **Submit ≥60 minutes before Mon Nov 30, 2:00 PM PT deadline**

---

## PART F: SAMPLE DEVPOST SUBMISSION TEXT

```
# nomad.eat — Firebase Hybrid AI for Travel

## The Problem
1.4 billion travelers cross borders every year. Language barriers kill experiences. 
Menus stay stubbornly local. Translation apps need internet. Phone storage is precious.

## The Solution
nomad.eat reads any restaurant menu with your phone's camera, decodes dishes with 
Gemini Nano (on-device), and speaks your order aloud—in the local language—without 
leaving airplane mode.

## The Tech
- **On-device OCR:** ML Kit reads 4+ scripts (Latin, Japanese, Chinese, Korean) simultaneously
- **Hybrid Inference:** `InferenceMode.PREFER_ON_DEVICE` prefers Gemini Nano; Firebase cloud 
  fallback when unavailable; badge shows which backend answered
- **Voice I/O:** TTS + STT (Android native, fully on-device)
- **Offline:** 59 languages via ML Kit Translate; 9 real menus pre-decoded
- **Accessible:** Karaoke text highlighting for deaf/non-speaking travelers

## Firebase Integration
Every AI call routes through one gateway:
```kotlin
Firebase.ai(backend = GenerativeBackend.googleAI())
  .generativeModel(
    modelName = CLOUD_MODEL,
    onDeviceConfig = OnDeviceConfig(
      mode = InferenceMode.PREFER_ON_DEVICE,  // ← The policy
      modelOption = OnDeviceModelOption.STABLE
    )
  )
```
App Check secures all calls. Nano is instant, private. Cloud is fallback insurance.

## Impact
- **1.4B travelers** who need offline translation
- **$200 phones** (Pixel 9+, S25+) that have Nano capability
- **59 languages** without internet
- **Accessibility:** Deaf travelers read; non-speaking travelers are heard

## Open Source
Apache 2.0. Fork it, improve it, deploy it.
https://github.com/rosiinante-alt/nomad.eat

## Watch It
[YouTube link here]

#BuildHybridAI #Firebase #OfflineFirst #Accessibility
```

---

## PART G: TROUBLESHOOTING & CONTINGENCIES

| Problem | Solution |
|---------|----------|
| **Hyperframes export won't render frames** | Use FFmpeg to assemble individually-rendered frames manually (see Phase 3, FFmpeg assembly) |
| **VO audio pops or distorts** | Re-record in quieter environment; use noise gate filter (Audacity: Effect → Noise Gate) |
| **TTS audio (Japanese) sounds robotic or wrong** | Use native Android TTS on device (better quality than Firebase TTS API); record via `adb` audio capture |
| **Karaoke text highlighting doesn't sync with TTS** | Manually time each word highlight to audio (use Audacity timeline); export keyframe timing |
| **Badge animations don't pulse smoothly** | Use CSS keyframes animation (not JavaScript intervals); ensure 60fps frame rate |
| **Firebase logo too small on-screen** | Increase size to ~120×60px; test readability on 1080p display |
| **Code snippet text illegible at 11pt** | Increase to 13–14pt; reduce number of lines shown (truncate with ellipsis) |
| **Total duration exceeds 2:55** | Cut silence first (1–2s pauses between beats); if still over, trim stat card montage to 4 cards instead of all visible |
| **YouTube still processing at deadline** | Submit 90 minutes before deadline; link can finish processing while Devpost judges review text |

---

## PART H: FINAL DELIVERABLES CHECKLIST

### Before uploading to YouTube:

- [ ] **Video file:** `nomad_eat_buildhybrid_final.mp4` (1080×1920, 60fps, duration 00:02:55.00 or less)
- [ ] **Audio:**
  - VO narration clear and audible (-12dB to -6dB)
  - Japanese TTS plays at 1:45–1:52 (volume -3dB, sits under VO)
  - SFX present but subtle (-18dB)
- [ ] **Visuals:**
  - Frame 1: Menu + hands + glitch visible
  - Frame 2: Wordmark animates, chips appear
  - Frame 3: 3 language screens play (Spanish → Japanese → French)
  - Frame 4: Camera viewfinder → decode animation → pills on photo → badge glows → Firebase logo appears
  - Frame 5: Dish cards visible, Speak button tappable (or auto-plays), TTS plays with karaoke, Listen mode shows waveform + replies
  - Frame 6: Code snippet visible (highlight animated), toggle works (badge flips), Firebase logo + "AI Logic" caption visible
  - Frame 7: Stat cards appear (1.4B, 59, $200), end card shows nomad.eat + GitHub link + "Built with Firebase AI Logic"
- [ ] **Text readability:** All text (captions, code, buttons, links) readable at 1080×1920 on mobile display
- [ ] **Audio sync:** VO matches visuals (no lag, no early cutoffs)
- [ ] **Firebase emphasis:** 6+ visible mentions (logos, code, caption) throughout video

### On YouTube:

- [ ] **Visibility:** Public (not Unlisted or Private)
- [ ] **Title:** Descriptive and searchable
- [ ] **Description:** Includes GitHub link, hackathon hashtag, feature list
- [ ] **Thumbnail:** Auto-generated or custom (Firebase logo + nomad.eat visible)

### On Devpost:

- [ ] **Video link:** YouTube URL in submission
- [ ] **GitHub link:** Repository visible/linked
- [ ] **Submission text:** Complete, mentions Firebase, impact, open source
- [ ] **Submitted:** ≥60 minutes before Mon Nov 30, 2:00 PM PT deadline

---

## Final Notes

This production guide gives you a complete roadmap from recorded assets to YouTube submission. 
The key to winning:

1. **Firebase is relentless.** Every frame emphasizes hybrid inference, `PREFER_ON_DEVICE`, fallback, and security.
2. **Revolutionary tone.** Not a demo—a manifesto. The future of travel is local, offline, and accessible.
3. **Accessibility is built-in.** Karaoke text is not just pretty; it's the entire feature for deaf travelers.
4. **Timing is tight.** 2:55 hard cut; every second earns its place.
5. **Submit early.** YouTube processing + Devpost submission buffer = submit by 1:00 PM PT latest.

Go build. 🚀
