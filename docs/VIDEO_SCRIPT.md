# nomad.eat — 3-Minute Hackathon Demo Script

**For:** Firebase Hybrid AI Hackathon (#BuildHybridAI 2026) — Devpost submission video.
**Device:** Samsung Galaxy S25 Ultra (SM-S928B, Android 16, Gemini Nano via AICore) — `adb` id `RZCX21GFMXR`.
**Deadline:** Nov 30, 2026, 2:00 PM PT. **Target export: 2:55 hard cut.**

---

## 1. Rules this script obeys (pass/fail)

| Rule | How this script satisfies it |
|---|---|
| ≤ 3:00 minutes | Runtime budget locks 2:55 (§4); hard-cut rule in §9 |
| Footage of the actual app on device | Every beat is screen-recorded on the S25 Ultra (`adb shell screenrecord`); b-roll is the phone's own camera |
| English narration | All VO is English (§5); the only non-English audio is the app's Japanese TTS — which is the point |
| Public on YouTube | Upload as **Public** (Unlisted risks "public link" nitpicks); link goes on Devpost |
| Shows hybrid inference working | Beats 0:18–1:04 (on-device badge) and 1:44–2:10 (code + cloud badge) are the evidence |

## 2. The story spine (why this video wins)

Judging is four criteria at equal weight, after a pass/fail completeness check. The script is built so each criterion gets a dedicated, visible moment:

1. **Technological Implementation** — *"I didn't just call a model; I built one gateway that prefers Nano and proves which backend answered."* Beats: offline decode + badge flip + the one-line `InferenceMode.PREFER_ON_DEVICE` policy flash + cloud fallback badge.
2. **Quality of Idea** — *"The app doesn't translate a menu. It orders dinner, out loud, in the local language, offline."* The Speak-order + Listen beats are the angle no other entry has.
3. **Design** — *"The translation sits on the photo where the dish is printed, in the menu's own colors — because the app samples them, it doesn't invent them."* Overlay pills, karaoke text, badge system.
4. **Potential Impact** — 1.4B travelers, accessibility (the on-screen text is the feature for deaf/non-speaking users), $200 phones, planes/subways/rural areas.

## 3. Feature highlight map (every feature, one timestamped home)

| # | Feature | Time | Proof on screen | Criterion |
|---|---|---|---|---|
| F1 | **Hybrid AI gateway** — every call `PREFER_ON_DEVICE`, cloud fallback, `inferenceSource` reported | 1:44–2:10 | ✈ Offline·on-device badge, ☁ Cloud badge on the *same photo*, code flash | Tech Implementation |
| F2 | **Offline menu decode** — airplane mode, Japanese menu → structured dishes | 0:18–0:52 | Airplane toggle, live camera scan, dish cards in ~2s | Tech + Idea |
| F3 | **Multi-script OCR** (ML Kit: Latin/Japanese/Chinese/Korean, best-of-4) | 0:24–0:34 + 1:58–2:10 | Viewfinder→decode; architecture strip | Tech |
| F4 | **Visual anchoring** — pills pinned to OCR boxes, colors sampled from the photo | 0:34–0:44 | Slow pan, pills exactly on printed lines, menu's own palette | Design |
| F5 | **Structured dish data** — prices, variants/sizes, allergens, spice level | 0:44–0:52 | Dish detail card | Tech + Design |
| F6 | **Cart math** — quantities, live total, allergy line baked into the order | 1:02–1:10 | 3 ticks, total, allergy chip | Design + Tech |
| F7 | **Speak my order** — TTS in local language + exact text on screen (karaoke) | 1:10–1:28 | Japanese audio plays; すみません、注文をお願いします。… highlights | Idea |
| F8 | **Listen mode** — on-device STT of waiter reply → English + suggested responses | 1:28–1:38 | Hold-to-listen, translation, reply chips | Idea |
| F9 | **Offline phrase translation** (ML Kit Translate, 59 languages) | 1:58–2:10 | Architecture strip token | Tech |
| F10 | **Journal** (Room) — menus survive restart, no re-scan | 2:10–2:20 | Journal list (inside APP-10 gallery) | Tech |
| F11 | **Model status & control** — `OnDeviceModel.status/download/warmUp`, offline-only mode | 1:44–2:10 | Settings model-status card, code flash | Tech |
| F12 | **It generalizes** — 9 real menus shipped in-app (ja/es/zh/ar/ur) | 2:10–2:20 | Menu montage | Idea + Impact |
| F13 | **Impact** — 1.4B travelers, deaf/non-speaking users, $200 phones | 2:20–2:38 | Stat cards | Impact |
| F14 | **Outro** — repo, license, "Built with Firebase AI Logic" | 2:38–2:55 | End card | Completeness |

## 4. Runtime budget (locked)

| Beat | In–Out | Dur | Content |
|---|---|---|---|
| A. Hook | 0:00–0:18 | 18s | "I can't read this menu" → the app |
| B. Offline scan | 0:18–1:04 | 46s | Airplane → camera scan → decoded menu → ✈ badge → dish detail |
| C. Voice order | 1:04–1:44 | 40s | Tick 3 → Speak (JP TTS plays) → Listen → "all offline" |
| D. Hybrid story | 1:44–2:10 | 26s | One-line policy flash → ☁ Cloud badge → architecture strip |
| E. Impact | 2:10–2:38 | 28s | Menu montage → stat cards → accessibility |
| F. Outro | 2:38–2:55 | 17s | End card + VO |
| | | **175s = 2:55** | VO ≈ 355 words (≈143s) + 6s app audio + ~15s pauses |

**Pace control:** VO at ~150 wpm with real pauses. If a beat runs long in the edit, cut *silence*, never a feature — the montage (E) is the designed shock absorber.

---

## 5. Shot-by-shot script

Notation: **VO** = narration (verbatim, record exactly this), **GFX** = generated overlay I build, **APP** = what you do on the phone, **CLIP** = recording-day clip ID (see §8).

### Beat A — Hook (0:00–0:18)

| In–Out | Shot | VO (verbatim) | App/GFX |
|---|---|---|---|
| 0:00–0:03 | CLIP B-ROLL-01: hands hold a printed Japanese menu at a table; tilt down to a line of kanji | "Tokyo. A tiny diner. A menu I can't read a single line of." | GFX: none — keep it real |
| 0:03–0:07 | Same frame, slight push-in | "Tourists point and hope. I built the app that ends that: nomad.eat." | GFX: wordmark snap-in, gold on pine |
| 0:07–0:18 | CLIP B-ROLL-02: phone in hand, app icon | "It reads any menu, in any language — then it orders for you, out loud, in the local language. Even with the phone in airplane mode." | GFX: monogram + "offline · on-device · orders for you" |

**Word count:** 59. Pause 0.5s before the last sentence — "airplane mode" is the setup for Beat B.

### Beat B — Offline scan (0:18–1:04) · *the on-device proof*

| In–Out | Shot | VO (verbatim) | App/GFX |
|---|---|---|---|
| 0:18–0:24 | CLIP APP-01: control center, airplane toggle ON; badge row visible | "Airplane mode. Nothing in, nothing out." | GFX: caption "✈ AIRPLANE MODE" |
| 0:24–0:34 | CLIP APP-02: viewfinder over the printed Tokyo menu → shutter → decode (keep the ~2s spinner) | "I photograph the menu. ML Kit OCR runs on the phone — then Gemini Nano, also on the phone, turns those raw lines into structured data: names, prices, sizes, allergens, spice." | GFX: minimal; let the app breathe |
| 0:34–0:44 | CLIP APP-03: decoded menu, pills on the photo; slow pan down the menu | "Every dish lands on the photo, exactly where it's printed, in the menu's own colors — the app sampled them." | GFX: caption "anchored to OCR boxes · colors sampled" |
| 0:44–0:52 | CLIP APP-04: zoom/hold on badge "Offline · on-device" | "And the badge proves it: this decode ran on this phone. No cloud. No account. No internet." | GFX: badge pops, caption "inferenceSource = ON_DEVICE" |
| 0:52–1:04 | CLIP APP-05: tap a dish → sizes, allergen + spice chips | "Spice levels, allergens, sizes — pulled straight out of the photo." | — |

**Word count:** 96. The badge close-up is the money shot — hold APP-04 long enough to read it.

### Beat C — Voice order (1:04–1:44) · *the unique angle*

| In–Out | Shot | VO (verbatim) | App/GFX |
|---|---|---|---|
| 1:04–1:10 | CLIP APP-06: tick 3 dishes (唐揚げ定食 Karaage Meal, 親子丼 Oyako Bowl, salad set) | "I tick three dishes. The total builds itself." | GFX: caption "quantities · live total" |
| 1:10–1:22 | CLIP APP-07: press **Speak my order** — Japanese TTS plays *and finishes* (screen-record captures internal audio) | "I press Speak my order — and the phone says it out loud. In Japanese. Restaurant-polite." | GFX: caption "polite Japanese · composed on-device" |
| 1:22–1:32 | Same clip continues: karaoke text highlighting while it speaks | "Every word it says is on screen — so the waiter can read it, and a deaf traveler can too." | GFX: none — the screen IS the graphic |
| 1:32–1:38 | CLIP APP-08: **Listen** — you speak the scripted waiter line; STT → English + reply chips | "Then Listen. He answers. Speech-to-text on device — and the app tells me what he said, and what to say back." | GFX: caption "STT on-device" |
| 1:38–1:44 | GFX: offline stamp over a still from APP-07 | "That entire conversation just happened offline." | GFX: big "✈ 100% OFFLINE" stamp |

**Word count:** 92. The TTS speaks `すみません、注文をお願いします。唐揚げ定食をみっつ。以上でお願いします。` — let it play uninterrupted; do not talk over it.

### Beat D — Hybrid story (1:44–2:10) · *the requirement, answered*

| In–Out | Shot | VO (verbatim) | App/GFX |
|---|---|---|---|
| 1:44–1:50 | CLIP CODE-01: editor on `HybridAi.kt`, line 88 + its doc comment | "The hackathon asks for hybrid inference. The whole policy is one line." | GFX: highlight box on `InferenceMode.PREFER_ON_DEVICE` |
| 1:50–1:58 | CLIP APP-09: Wi-Fi back on, **same printed menu**, re-scan → badge flips to "Cloud" | "Turn Wi-Fi on: the exact same scan answers from Firebase's cloud model. Nano when it can — cloud when it must. The badge always tells you which." | GFX: split-frame caption "same photo → both backends" |
| 1:58–2:10 | GFX: architecture strip animates in steps | "One gateway for every AI call: stable Nano profile, structured output, App Check — and a fallback that widens the window instead of losing your menu." | GFX: strip: `ML Kit OCR (4 scripts)` → `Nano / cloud — PREFER_ON_DEVICE` → `Room journal` → `TTS + STT` |

**Word count:** 63. If CODE-01's font is too small on video, I re-render the snippet as a GFX card instead — the words are identical.

### Beat E — Impact (2:10–2:38)

| In–Out | Shot | VO (verbatim) | App/GFX |
|---|---|---|---|
| 2:10–2:20 | CLIP APP-10: journal/menu gallery swipe (sichuan, urdu, manakish, yemeni, bodega, tapas) | "It already reads nine real menus — Tokyo, Sevilla, Chengdu, Lahore, Cairo, Sana'a." | GFX: city captions per card |
| 2:20–2:30 | GFX: three stat cards count up | "One-point-four billion people travel every year. Menus stay stubbornly local. This works on a two-hundred-dollar phone, on a plane, in a subway." | GFX: `1.4B travelers` · `59 languages offline` · `$200 phone` |
| 2:30–2:38 | GFX: reuse karaoke still from APP-07, gold highlight | "And for travelers who are deaf, or can't speak — the text on screen is the whole point." | GFX: caption "built to be watched, not just heard" |

**Word count:** 60. The montage is the timing shock absorber — 6 cards × 1.5s; trim to 4 cards if Beat D overruns.

### Beat F — Outro (2:38–2:55)

| In–Out | Shot | VO (verbatim) | App/GFX |
|---|---|---|---|
| 2:38–2:47 | GFX: end card, monogram + wordmark | "Open source, Apache two. nomad.eat — read it, fork it, order anything." | GFX: `github.com/rosiinante-alt/nomayd` |
| 2:47–2:55 | Same card, line settles | "Built with Firebase AI Logic." | GFX: `Built with Firebase AI Logic · #BuildHybridAI` |

**Word count:** 26. Card holds 8s — readable, then fade.

---

## 6. HybridAi code beats (verbatim — these words appear on screen)

From `app/src/main/java/eat/nomad/app/ai/HybridAi.kt`:

```kotlin
/** Competition policy: always try Gemini Nano before using Firebase cloud AI. */
private val INFERENCE_MODE = InferenceMode.PREFER_ON_DEVICE
```

```kotlin
Firebase.ai(backend = GenerativeBackend.googleAI())
  .generativeModel(
      modelName = CLOUD_MODEL,
      generationConfig = generationConfig { temperature = 0.2f },
      onDeviceConfig = OnDeviceConfig(
          mode = INFERENCE_MODE,                       // ← the whole policy
          modelOption = OnDeviceModelOption.STABLE,
      ))
```

```kotlin
val usedOnDevice = r.response.inferenceSource == InferenceSource.ON_DEVICE
```

Airplane-verification model (`offlineModel()`):

```kotlin
mode = InferenceMode.ONLY_ON_DEVICE   // the airplane-mode experience
```

Observability surfaced to Settings UI (`OnDeviceModel`): `checkStatus()` → Available / Downloading / Downloadable / Unavailable, `download()`, `warmUp()`.

**The one-line version for judges:** every AI call goes through one gateway that asks for Nano first (`PREFER_ON_DEVICE`, `STABLE` profile), reports which backend answered (`inferenceSource`), falls back to Firebase cloud Gemini when the phone has no Nano — and nomad.eat shows that answer as a badge in the UI, in every flow.

---

## 7. Demo menus — which one, where, why

The app ships with 9 real photographed menus (pre-decoded in `lovable-ui/src/nomayd/menus.ts` + `menus-more.ts`). The camera scan in Beat B is the *live pipeline* (OCR → decode); the others prove generalization.

| Menu | Lang | Use in video | Notes |
|---|---|---|---|
| **tokyo** — Karaage Diner | 日本語 → EN | **Hero.** Print it; Beats B, C, D all use it | `DEMO_DISHES`: 親子丼 ¥498, 唐揚げ定食 ¥608, ねぎ塩から揚げ定食 ¥708, から揚げ丼 ¥478… `composeOrder()` speaks すみません、注文をお願いします。唐揚げ定食をみっつ。以上でお願いします。 |
| tapas — 5 Tapas, Madrid | EN → ES overlay | Montage flash | Reverse direction: printed in English, overlay shows *what to say* locally |
| sichuan — Wushan Grill, Chengdu | 中文 → EN | Montage | Second script (Chinese OCR) |
| urdu — Desi Ghee Karahi, Lahore | اردو → EN | Montage | Two-page spiral spread — page-handling proof |
| sohag / manakish / gulf / yemeni | عربي → EN | Montage | Arabic family; gulf = tiny print edge case |
| bodega — La Bodega de Pepe, Sevilla | ES → EN | Backup hero | If the Tokyo print photographs badly (glare), swap — script text unchanged |

**Print prop:** Tokyo menu on A4, matte paper, flat on a table, light from the side (not behind the camera). Photograph from ~30 cm. Verify the decode produces dish pills **before** record day.

## 8. Record-day shot list (LAST step)

Record at 1080×1920 (`--size 1080x1920`). One take per clip, 2 takes of anything with audio. Filenames map to the CLIP ids above.

| CLIP | Content | Airplane | Dur | Watch-outs |
|---|---|---|---|---|
| B-ROLL-01 | Hands + printed menu at table | n/a (phone camera) | 10s | Glare; keep the menu filling the frame |
| B-ROLL-02 | Phone in hand at table | n/a | 6s | Screen already on the app |
| APP-01 | Control-center airplane ON | ON | 5s | Verify Wi-Fi *also* off |
| APP-02 | Viewfinder → shutter → decode | ON | 15s | Don't crop; keep spinner |
| APP-03 | Decoded menu + slow pan | ON | 12s | One smooth pan, no pinch-zoom jitter |
| APP-04 | Badge close-up ("Offline · on-device") | ON | 6s | Steady; zoom with the phone, not a re-record |
| APP-05 | Tap dish: sizes, allergen, spice | ON | 10s | Tap a dish **with variants** |
| APP-06 | Tick 3 dishes, total builds | ON | 8s | Total + allergy line visible |
| APP-07 | **Speak my order** — full audio, karaoke | ON | 20s | Internal audio captured; do not mute; let it finish |
| APP-08 | **Listen** — scripted waiter line → translation + chips | ON | 12s | Pre-agree the waiter line (Japanese, 1 sentence) |
| APP-09 | Same printed menu, Wi-Fi ON → ☁ "Cloud" badge | OFF | 15s | **Same photo as APP-02** — delete it from the journal first so it's a fresh scan |
| APP-10 | Journal / menu gallery swipe | OFF | 10s | 6 cards in view |
| CODE-01 | `HybridAi.kt` at line 88, slow scroll | n/a (Mac) | 8s | Large font; no line numbers panning |

**Device state before every clip:** Do Not Disturb ON, notifications cleared, brightness fixed ~60%, light theme (default), battery > 50%, airplane ON for APP-01…08 and OFF for APP-09…10.

**Scripted waiter line for APP-08** (say it in Japanese, ~2.5s): `はい、かしこまりました。おすすめは唐揚げ定食です。` ("Yes, certainly. The fried chicken set is our recommendation.") — one sentence, natural pause after かしこまりました.

## 9. Contingencies

| If this breaks | Do this instead |
|---|---|
| ☁ Cloud badge fails (App Check token died with the 07:42 reinstall) | Plan Phase 0.4: pull fresh debug token from `adb logcat`, register in Firebase console, re-verify **before** record day. Emulator cloud footage is the last resort (doc says it was verified there). |
| Nano model shows Downloadable, not Available | Settings → download it once (needs Wi-Fi), then flight-mode everything. App already warms it at startup. |
| Speak is silent on Samsung | The `8ddcb9c` fix (audio focus + STREAM_MUSIC + wakelock) must be in the installed build — verify with a 10s test speak *before* record day; if silent, reinstall the APK built after that commit. |
| Printed menu won't decode on camera | Re-photograph (side light, flatter); if still failing, use gallery import of the same print and say "I pick the photo" — same proof, one line of VO changed. |
| Beat D overruns in edit | Cut montage to 4 cards; VO never loses a feature word. |
| Total length > 3:00 | Cut silences only, then the 2:20–2:30 stat count-up. Hard ceiling 2:55, verified with `ffprobe` before upload. |
| YouTube still processing at submit time | Upload ≥ 60 min before the Devpost deadline; submit with the link, the video can finish processing (it won't). |

**Acceptance test before handoff to edit:** every CLIP in §8 exists, plays with audio, shows the right badge state, and Beat B's decode takes ≤ 3s on screen.