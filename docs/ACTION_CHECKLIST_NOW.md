# nomad.eat Hackathon Video — Immediate Action Items

**Deadline:** Mon Nov 30, 2026, 2:00 PM PT  
**Current date:** Mon Nov 30, 2026 (TODAY — URGENT)  
**Time left:** ~16 hours until deadline

---

## ⚠️ CRITICAL PATH (DO THIS NOW)

### 1. Record Onboarding Screens (30 min)
You have three app recordings to capture on your S25 Ultra. These go directly into Frame 3.

```bash
# Connect device via USB, enable USB debugging
adb devices

# Record Spanish onboarding
adb shell screenrecord --size 1080x1920 /sdcard/onboarding_spanish.mp4

# Record Japanese onboarding
adb shell screenrecord --size 1080x1920 /sdcard/onboarding_japanese.mp4

# Record French onboarding
adb shell screenrecord --size 1080x1920 /sdcard/onboarding_french.mp4

# Pull files to your computer
adb pull /sdcard/onboarding_spanish.mp4 ./onboarding_spanish.mp4
adb pull /sdcard/onboarding_japanese.mp4 ./onboarding_japanese.mp4
adb pull /sdcard/onboarding_french.mp4 ./onboarding_french.mp4
```

**What each recording should show:**
- Full onboarding flow as it exists in your app
- Language picker showing Spanish/Japanese/French respectively
- Model status screen
- Permission rationale screens
- "Ready to scan" state
- **Duration:** 10–15s each; will trim to 8–9s in edit

**File locations:** Save to `/Users/rosinante/.t3/projects/nomad.eat/video/` directory

---

### 2. Record VO Narration (20 min)
Use any USB microphone (or built-in if quiet room available). Read the VO script below at 150 wpm.

**Script to record (read naturally, with the pauses marked):**

```
[0:00] You're in Tokyo. You're hungry. You're completely lost. This menu might as well be a secret code.

[Pause 0.5s]

[0:08] Meet nomad.eat. Your app reads any menu, in any language—and orders for you, out loud, in the local language. All offline. All on your phone.

[Hold 1.5s]

Three languages. Same magic.

[Pause 0.5s]

[0:30] In Spanish, your phone becomes your waiter's translator. Tap the camera. Done.

[Pause 0.5s]

In Japanese, the same magic. Any language. Your phone gets it.

[Pause 0.5s]

French. Urdu. Mandarin. All offline. All local. All instant.

[Pause 0.5s]

[0:55] I point my phone at the menu. The camera sees kanji, hiragana, prices. ML Kit OCR on the phone reads every script—even mixed—instantly.

[Pause 1s]

Gemini Nano, also on the phone, turns those raw lines into structured dishes—names, prices, allergens, spice levels. All in one second. No internet.

[Pause 0.5s]

See the badge? It ran on-device.

[Hold 1s]

Powered by Firebase AI.

[Pause 1s]

[1:35] I press Speak. The phone says the order out loud. In Japanese. Restaurant-polite. Every word on screen for the waiter—or for a deaf traveler. All offline.

[Pause 0.5s, then TTS audio will play internally while VO ducks]

[Pause 1s]

He answers. I listen. Speech-to-text on device translates it, and suggests what to say back.

[Pause 1s]

That entire conversation just happened offline.

[Pause 0.5s]

[2:00] The secret sauce? One line. PREFER_ON_DEVICE. It tells Firebase: try Gemini Nano first. If the phone can't, fall back to Firebase's cloud model. The badge always tells you which ran.

[Pause 0.5s]

Offline, it's instant and private. Cloud, it's fallback insurance. Same gateway. Same structured output. App Check keeps it secure. This is hybrid inference done right.

[Pause 1s]

[2:30] One-point-four billion travelers. Fifty-nine languages. Works on a two-hundred-dollar phone, on a plane, in a subway with zero bars.

[Pause 1s]

Open source. Built with Firebase AI Logic. The future of travel is local. And it doesn't need the internet.

[Hold 2s, then fade to black]
```

**Recording setup:**
- Quiet room (bedroom, office, closet with blankets for dampening)
- USB mic or phone mic held 6–8 inches from mouth
- Record in Audacity (free), Adobe Audition, or QuickTime
- Format: WAV, 48 kHz, 16-bit mono
- **File location:** `/Users/rosinante/.t3/projects/nomad.eat/video/vo_track.wav`

**Take multiple passes.** Pick the clearest one with minimal mouth clicks.

---

### 3. Generate Japanese TTS Audio (10 min)
You need the spoken order in Japanese. Options:

**Option A: Use Firebase TTS API (if set up)**
```bash
# If you have Firebase credentials and gcloud CLI installed:
gcloud text-to-speech synthesize \
  --text "すみません、注文をお願いします。唐揚げ定食をみっつ。以上でお願いします。" \
  --language-code ja-JP \
  --voice-name ja-JP-Neural2-C \
  --output-file tts_japanese_order.wav
```

**Option B: Use Android device TTS (easiest)**
- Open your app on the S25 Ultra
- Navigate to the "Speak my order" screen
- Tap "Speak my order"
- Use an audio recorder app (Audacity remote, or native Android recorder) to capture output
- Save as `tts_japanese_order.wav`

**Option C: Use online TTS (Google Cloud, AWS Polly, etc.)**
- Text: `すみません、注文をお願いします。唐揚げ定食をみっつ。以上でお願いします。`
- Language: Japanese (ja-JP)
- Voice: Female, natural-sounding
- Format: WAV, 48 kHz, 16-bit mono, ~4s duration

**File location:** `/Users/rosinante/.t3/projects/nomad.eat/video/tts_japanese_order.wav`

---

### 4. Collect GFX Assets (20 min)
Gather all the images/graphics you'll need in Hyperframes:

- [ ] **Printed Japanese menu photo** (from Frame 1) — high res, well-lit, flat on table
- [ ] **nomad.eat wordmark** (SVG or PNG, transparent background)
- [ ] **Language chips** (Spanish, Japanese, French flags + text)
- [ ] **Firebase logo** (official, PNG/SVG)
- [ ] **Stat card graphics** (design for 1.4B, 59, $200 cards)
- [ ] **Badge designs** (✈ ON-DEVICE, ☁️ CLOUD, ✈ 100% OFFLINE)
- [ ] **Code snippet** (screenshot of `HybridAi.kt` lines 86–90, high contrast, legible)
- [ ] **Camera viewfinder mockup** (or use actual camera preview video if available)

**File location:** `/Users/rosinante/.t3/projects/nomad.eat/video/assets/` directory

---

### 5. Build Hyperframes Prototype (3–4 hours)
Open Hyperframes and assemble all 7 frames per the specs in `docs/PRODUCTION_GUIDE_COMPLETE.md`:

| Frame | Key tasks | Est. time |
|-------|-----------|-----------|
| 1 | Menu photo + hands + glitch SFX | 20 min |
| 2 | Animate wordmark, add language chips (tappable) | 30 min |
| 3 | Import 3 onboarding videos, set cross-fades | 15 min |
| 4 | Camera mockup + tap interaction, pills animate, badges + Firebase logo | 45 min |
| 5 | Dish cards, Speak button, karaoke TTS sync, Listen mode (waveform + replies) | 60 min |
| 6 | Code snippet + highlight, toggle + badge flip, Firebase logo + caption | 40 min |
| 7 | Stat cards (animate in), end card + text + links | 30 min |
| **Total** | | **~4 hours** |

---

### 6. Audio Mix & Export (1 hour)
Once Hyperframes is built:

1. **Export Hyperframes to MP4** (or manually render frames if needed)
2. **Mix audio:**
   - VO track (main, 0 dB)
   - TTS (Japanese order, 1:45–1:52, volume -3dB)
   - SFX (pops, clicks, 1:30–2:30, volume -18dB) — optional but recommended
3. **Mux into final MP4:**
   ```bash
   ffmpeg -i video_frames.mp4 -i audio_mixed.wav \
     -c:v libx264 -preset medium -crf 23 \
     -c:a aac -b:a 128k \
     nomad_eat_buildhybrid_final.mp4
   ```
4. **Verify duration = 2:55 exactly:**
   ```bash
   ffprobe nomad_eat_buildhybrid_final.mp4
   # Look for Duration: 00:02:55.xx
   ```

---

### 7. Upload to YouTube (10 min)
1. Go to youtube.com
2. Click "Create" → "Upload video"
3. Select `nomad_eat_buildhybrid_final.mp4`
4. Set **visibility to PUBLIC** (critical!)
5. Title: `nomad.eat — BuildHybrid Hackathon Demo (Firebase AI Logic)`
6. Description: (see sample in `docs/PRODUCTION_GUIDE_COMPLETE.md`, Part F)
7. Add tags: `#BuildHybridAI`, `Firebase`, `OfflineFirst`, `Accessibility`
8. Wait for processing (1–5 min)
9. Copy final YouTube link

---

### 8. Submit on Devpost (5 min)
1. Go to your Devpost project page
2. Paste YouTube link in video field
3. Paste GitHub link (https://github.com/rosiinante-alt/nomad.eat)
4. Add submission description (Part F sample)
5. Click "Submit"

**Submit by 1:00 PM PT latest** (90 min buffer before 2:00 PM deadline)

---

## 📋 PARALLEL WORK (While Hyperframes builds)

While you're assembling frames 4–7 in Hyperframes, have someone else:
- Record the VO narration (item 2 above)
- Generate TTS audio (item 3 above)
- Collect/organize GFX assets (item 4 above)

If solo, do them in this order: **Onboarding screens → VO → TTS → Assets → Hyperframes build → Audio mix → Export → YouTube → Devpost**

---

## 🚨 TROUBLESHOOTING QUICK FIXES

| Issue | Fix | Time |
|-------|-----|------|
| Hyperframes won't export | Use FFmpeg to stitch frames + audio (see Part G, PRODUCTION_GUIDE_COMPLETE.md) | 15 min |
| VO too quiet | Re-record or boost in Audacity (Effect → Normalize to -1dB) | 5 min |
| TTS audio out of sync with karaoke | Manually time each word highlight in Hyperframes keyframes (use waveform as guide) | 20 min |
| Badge animation stutters | Ensure 60fps frame rate; use CSS keyframes not JS intervals | 10 min |
| Final video > 2:55 | Trim silence between frames (1–2s each), or trim stat card montage to 4 cards | 10 min |
| YouTube still processing | Submit anyway; link works as-is; processing finishes while judges review | 0 min |

---

## ✅ FINAL VERIFICATION BEFORE DEVPOST

- [ ] Video plays smoothly (no stutters, no glitches)
- [ ] VO is clear and audible
- [ ] Japanese TTS plays at ~1:45–1:52 (sits under VO)
- [ ] All text readable at 1080×1920 (test on mobile display)
- [ ] Badges visible and animated (✈ ON-DEVICE, etc.)
- [ ] Code snippet legible (at least 11pt font)
- [ ] Firebase logo appears in Frames 4, 6, 7
- [ ] "Built with Firebase AI Logic" text visible on end card
- [ ] Duration is exactly 2:55 or less (ffprobe check)
- [ ] YouTube link is Public (not Unlisted)
- [ ] GitHub link in Devpost points to correct repo
- [ ] Devpost description mentions Firebase, offline, accessibility, 1.4B travelers

---

## 🏁 SUBMISSION

**Devpost submission deadline:** Mon Nov 30, 2026, 2:00 PM PT  
**Submit by:** 1:00 PM PT (at the latest)

**Files to have ready:**
1. `nomad_eat_buildhybrid_final.mp4` (2:55, 1080×1920)
2. YouTube link (Public)
3. GitHub link (repo)
4. Devpost submission text (see sample)

**Good luck. The video is a manifesto, not a demo. Firebase is relentless. Accessibility is built-in. 🚀**
