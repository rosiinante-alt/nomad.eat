# nomad.eat — USER-ONLY TO-DO LIST
## Tasks Only You Can Perform (11.5 hours left)

**Deadline:** Mon Nov 30, 2026, 2:00 PM PT  
**Current time:** ~2:30 AM PT  
**Submit by:** 1:00 PM PT latest (90-min buffer)

---

## YOUR TASKS (In priority order)

### ⚡ TASK 1: Record VO Narration (20 minutes)
**What:** Read the script from `/docs/SCRIPT_FRESH_2026.md` aloud into a microphone.

**Setup:**
- Find a quiet room (bedroom, closet, office)
- Use a USB microphone or your phone's mic (held 6–8 inches away)
- Use Audacity (free, audacityteam.org) or QuickTime Voice Memos

**How to record:**
1. Open `/docs/SCRIPT_FRESH_2026.md` in one window
2. Read the VO script at **natural conversational pace** (~150 words/min)
3. **Follow the pause markers** — they are built into the script
4. Each frame has a marked tone (see "Tone Notes" section in SCRIPT_FRESH_2026.md)
5. Record 2–3 passes; pick the clearest one with minimal mouth clicks

**Save to:** `/Users/rosinante/.t3/projects/nomad.eat/video/vo_track.wav` (48 kHz, 16-bit mono, WAV format)

**When done:** Slack me the file path so I can proceed to audio mixing.

---

### ⚡ TASK 2: Record Three 15-Second Onboarding Videos (30 minutes)
**What:** Capture your app's onboarding flow in three languages on your S25 Ultra.

**Setup:**
1. Connect S25 Ultra to your Mac via USB cable
2. Enable USB debugging on the phone (Settings → Developer Options → USB Debugging)
3. Open Terminal and verify: `adb devices` (phone should appear)

**Record Spanish onboarding:**
```bash
adb shell screenrecord --size 1080x1920 /sdcard/onboarding_spanish.mp4
# (let it record for 15s, then press Ctrl+C to stop)
adb pull /sdcard/onboarding_spanish.mp4 ./onboarding_spanish.mp4
```

**Record Japanese onboarding:**
```bash
adb shell screenrecord --size 1080x1920 /sdcard/onboarding_japanese.mp4
# (record 15s)
adb pull /sdcard/onboarding_japanese.mp4 ./onboarding_japanese.mp4
```

**Record French onboarding:**
```bash
adb shell screenrecord --size 1080x1920 /sdcard/onboarding_french.mp4
# (record 15s)
adb pull /sdcard/onboarding_french.mp4 ./onboarding_french.mp4
```

**What each video should show:**
- Language picker (Spanish/Japanese/French highlighted)
- Model status screen
- Permission screens
- "Ready to scan" state
- Trim to 8–9s each (I'll handle exact cutting)

**Save to:** `/Users/rosinante/.t3/projects/nomad.eat/video/`

**When done:** Slack me confirmation that files are on your Mac.

---

### ⚡ TASK 3: Choose Japanese TTS Audio Source (5 minutes decision)
**What:** Decide how to generate the spoken Japanese order.

**Three options:**

**Option A: Use your app's TTS directly (easiest)**
- Open nomad.eat on your S25 Ultra
- Navigate to a completed order (e.g., "Karaage set, x3")
- Tap "Speak my order"
- Use an audio recorder (Voice Memos on Mac, or Audacity remote) to capture the phone's speaker output
- Save as `tts_japanese_order.wav`

**Option B: Use Firebase TTS API (if you have gcloud CLI)**
```bash
gcloud text-to-speech synthesize \
  --text "すみません、注文をお願いします。唐揚げ定食をみっつ。以上でお願いします。" \
  --language-code ja-JP \
  --voice-name ja-JP-Neural2-C \
  --output-file tts_japanese_order.wav
```

**Option C: Use Google Translate or Azure TTS online**
- Go to Google Translate (translate.google.com)
- Paste: `すみません、注文をお願いします。唐揚げ定食をみっつ。以上でお願いします。`
- Click the speaker icon to hear it, then record your screen audio

**Which should I use?** → **Reply with A, B, or C** so I know what to expect.

**Save to:** `/Users/rosinante/.t3/projects/nomad.eat/video/tts_japanese_order.wav`

---

### ⚡ TASK 4: Gather & Decide on Visual Assets (20 minutes)
**What:** Provide or confirm existing files for 7 key graphics.

**Assets needed** (store in `/Users/rosinante/.t3/projects/nomad.eat/video/assets/`):

| Asset | What it is | File format | Notes |
|-------|-----------|-------------|-------|
| **Menu photo** | Printed Japanese restaurant menu, flat, well-lit | JPG/PNG | For Frame 1 (hook visual) |
| **nomad.eat wordmark** | Your brand logo | SVG or PNG (transparent BG) | For Frame 2 |
| **Language chips** | Spanish/Japanese/French with flags | PNG or SVG | For Frame 2 (tappable) |
| **Firebase logo** | Official Firebase mark | PNG/SVG (transparent) | For Frames 4, 6, 7 |
| **Stat cards** | Graphics for 1.4B, 59, $200 | PNG or design file | For Frame 7 |
| **Badge designs** | ✈ ON-DEVICE, ☁️ CLOUD, ✈ OFFLINE | PNG/SVG (small, ~100px) | For Frames 4, 5, 6 |
| **Code snippet** | Screenshot of `HybridAi.kt` lines 86–90 | PNG | For Frame 6 (high contrast) |
| **Camera mockup** | Phone frame with camera preview | PNG/MP4 | For Frame 4 |

**Action:** 
- [ ] Confirm which assets already exist in your repo
- [ ] List any that need to be created (I can design them if needed)
- [ ] Provide paths or descriptions

---

### ⚡ TASK 5: Review & Approve Script Tone (5 minutes)
**What:** Read the new VO script and confirm it matches your vision.

**Location:** `/docs/SCRIPT_FRESH_2026.md`

**Check for:**
- ✅ Firebase mentions (Frame 4: "Powered by Firebase", Frame 6: policy code, Frame 7: "Firebase AI Logic")
- ✅ 1.4B travelers / 59 languages / $200 phones messaging
- ✅ Offline-first + accessibility emphasis
- ✅ Tone: visionary, not corporate-speak

**If you want changes:** Tell me now. I'll rewrite immediately.

---

## WHAT I'M DOING IN PARALLEL

While you're recording, I will:

1. **Build Hyperframes prototype** (3–4 hours)
   - 7 interactive frames with animations
   - Set up cross-fades, tap interactions, badge animations
   - Integrate your video assets

2. **Mix audio** (1 hour)
   - Combine VO + TTS + SFX
   - Sync TTS to karaoke text in Frame 5
   - Normalize levels, add silence/fades

3. **Export & verify** (30 min)
   - Render final MP4 (2:55 exactly)
   - Test on mobile display (1080×1920)
   - Check all badges, text legibility, Firebase logos

4. **Upload to YouTube & Devpost** (15 min)
   - Upload MP4 as PUBLIC
   - Paste link into Devpost
   - Submit with final description

---

## TIMELINE (Assuming parallel work)

| Time | Your task | My task |
|------|-----------|---------|
| Now–30 min | Record VO | Wait for input |
| 30–60 min | Record 3 onboarding videos | Build Frames 1–3 |
| 60–80 min | Decide TTS source | Build Frames 4–5 |
| 80–100 min | Gather assets | Build Frames 6–7 |
| 100–120 min | Review script | Audio mix + export |
| 120–135 min | (break/review) | Upload YouTube + Devpost |
| 135–240 min | Idle (or give feedback) | Hyperframes final polish |
| **By 1:00 PM PT** | ✅ SUBMIT | ✅ SUBMIT |

---

## HOW TO HAND OFF TO ME

As you complete each task, **reply here with:**

1. **VO recorded:** "VO done — file at `/video/vo_track.wav`"
2. **Onboarding videos:** "3 videos pulled to Mac — `/video/onboarding_*.mp4`"
3. **TTS choice:** "Using Option A / B / C for Japanese TTS"
4. **Assets:** "Assets ready at `/video/assets/` — list: [files]"
5. **Script approval:** "Script approved ✅" or "Script needs change: [feedback]"

Each reply unblocks the next piece of my work.

---

## CRITICAL REMINDERS

- **VO is the foundation** — all timings depend on your read. Record it first.
- **Firebase logo in Frames 4, 6, 7** — judges will be watching for it.
- **"Built with Firebase AI Logic"** — must appear on end card (Frame 7).
- **Submit by 1:00 PM PT** — Devpost closes at 2:00 PM PT.
- **All files in WAV format** (48 kHz, 16-bit mono) for audio — I'll handle conversion.

---

## QUESTIONS?

Anything unclear? Ask now. No surprises at deadline.

🚀 Let's ship this.
