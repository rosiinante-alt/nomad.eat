# Settings Page — full spec

Design rule: build the **entire settings screen now** with every toggle below; each row notes what
backend hook it needs. ✅ = backend already supports it today (see docs/BACKEND_API.md),
🔌 = needs a small backend hook (I'll add during the “background mechanics” phase — persist in
DataStore first so nothing blocks your frontend).

## Screen structure

Single scrollable list, Material 3, sections with headers. Each row: icon, title, one-line subtitle
(what it does + offline implication), control. Everything labelled for TalkBack.

### 1. Languages
- **Menu / destination language** (picker: Japanese, Korean, Chinese (Simplified/Traditional), Thai, Vietnamese, Hindi, Arabic, Spanish, French, German, Italian, Portuguese, Russian, Indonesian, Turkish, Dutch, Polish, Swedish). Default: auto-detect. ✅ (OCR recognizer picks script automatically; hint improves quality)
- **App language** — System default / manual (ship `values-ja`, `values-ko`, `values-zh`, `values-th`, `values-vi`, `values-hi`, `values-ar` at minimum; store reviewers test localized listings). 🔌 string extraction
- **Show romanization** (romaji/pinyin under local names) ✅ (`DecodedDish.romanized`, `PoliteOrder.spokenRomanized`)
- **Show English translation** of spoken order ✅ (`spokenEnglish`)
- **RTL support** — automatic once `values-ar` ships ✅ (manifest has `supportsRtl`)

### 2. Ordering & voice
- **Order style**: Polite sentence (default) / Just dish names ✅ (`spokenLocal` vs `shortLocal`)
- **Speak order aloud** toggle (some users prefer to show the screen to the waiter instead — also an accessibility path) ✅
- **Speech speed** slider (0.75×–1.5×) 🔌 (`TextToSpeech.setSpeechRate` — trivial hook)
- **Voice** picker per language (system TTS voices) 🔌 (`Voice` list from TTS engine)
- **Listen for waiter's reply** (STT conversation loop) on/off ✅ (`WaiterListener`)
- **Mic timeout** (auto-stop listening after 4/8/15s) 🔌
- **Sound & haptic cues** when speaking starts/ends 🔌 (UI can do most of this itself)
- **Show-to-waiter mode** — full-screen giant text of `spokenLocal` (no speech; for quiet restaurants or speech-impaired users) ✅ (pure frontend)

### 3. Offline & AI model
- **On-device AI model status card**: Available ✅ / Downloading (progress) / Downloadable (Download button, shows ~size) / Unavailable on this device (explains + cloud note) ✅ (`OnDeviceModel.status()`, `download()`, `warmUp()`)
- **Pre-download language packs for an upcoming trip** — OCR recognizers + ML Kit translate models per language (shows on-device download size) 🔌 (ML Kit `TranslateModelManager`; OCR models are bundled, so just translate packs)
- **Use cloud AI when needed** (master fallback switch) — off = strict offline, decode fails gracefully instead of calling cloud 🔌 (`HybridAi` needs an `InferenceMode` param — one line)
- **Show which model answered** (offline ☁/✈️ badge on results) ✅ (`AiAnswer.source`)
- **Download on Wi-Fi only** for model/translation packs 🔌

### 4. Dietary & safety
- **My allergens** (multi-select: peanuts, tree nuts, shellfish, fish, dairy, egg, gluten/wheat, soy, sesame — map to `DecodedDish.allergens`) — decodes flag with ⚠️ red banner per dish ✅ (data exists; filtering is frontend)
- **Dietary preference** (vegetarian / vegan / halal / kosher / pescatarian) → chips filter menu list ✅ (`DecodedDish.dietaryTags`)
- **Spice tolerance** (mild/medium/hot) → note when `spiceLevel` exceeds it ✅
- **Medical disclaimer** row — “AI translations can be wrong; verify allergens with staff.” *(Store-safety: health-adjacent claims need this; keep the wording.)* ✅ static

### 5. History & data
- **Save decoded menus** toggle (Room history) ✅ (`MenuDao`)
- **Clear history** (confirm dialog) ✅ (`menuDao` delete)
- **Export my data (JSON)** — store requirement once you list any data in Data Safety 🔌 (dump Room table)
- **Delete all app data** — one-tap, also from the Play Console data-safety form expectation ✅ (clear DB + prefs)
- **Where your data goes** explainer page: photos are never uploaded (OCR on-device); cloud fallback sends only menu *text*; voice is transcribed on-device; no accounts, no ads, no analytics (unless we add Crashlytics — then disclose it). ✅ static text

### 6. Privacy & permissions
- **Privacy policy** (opens `https://nomad.eat/privacy` or GitHub Pages) 🔗 *you must host one — required by both stores*
- **Camera permission** — status + “Manage in system settings” deep link 🔌 (intent)
- **Microphone permission** — same 🔌
- **Data Safety summary** link (Play) — mirrors the explainer above
- **Open-source licenses** (OSS license screen — Google Play requires showing third-party license terms for bundled SDKs) 🔌 (gradle-license-report or a static list)

### 7. Appearance & accessibility
- **Theme**: System / Light / Dark ✅ frontend
- **Dynamic font size** respect + preview, cap-safe layouts ✅ frontend (Compose `fontScale`)
- **High-contrast mode** ✅ frontend (Material 3 dynamic color off + contrast slider honored)
- **Reduce motion** (honor system setting) ✅ frontend
- **Big-text order card** (defaults on when TalkBack is running) ✅ frontend
- **Touch target size ≥48dp** — verify in layouts ✅ frontend

### 8. About & support
- Version + build number (use `BuildConfig`) ✅
- “How nomad.eat works” (3-panel explainer: OCR → hybrid AI → voice) — doubles as hackathon judging fodder
- Report a problem / GitHub issues link
- Rate on Play / What's new
- **#BuildHybridAI badge** (“Built with Firebase AI Logic” — respects Firebase branding rules; don't use Gemini/Google logos as app branding)

## Settings storage plan (for the 🔌 items)

Use Jetpack **DataStore Preferences** with keys: `dest_lang`, `romanize`, `english_back`,
`order_style`, `tts_rate`, `tts_voice`, `listen_replies`, `mic_timeout`, `cloud_allowed`,
`wifi_only`, `save_history`, `allergens`, `diet`, `spice`. Backend already reads none of these yet —
I'll wire `SettingsRepository` into `HybridAi`/`OrderSpeaker` in the mechanics phase. Build the UI
against this exact key list so integration is find-and-replace.
