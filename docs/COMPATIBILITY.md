# Cross-device compatibility

What nomad.eat needs from the phone, and what we have actually checked. This
file records facts we verified on real hardware, not a wish list.

## Device support policy

The app installs and starts on any device with **Android 8.0 (API 26) or
newer**. Features that the hardware or the platform cannot provide are
degraded, never fatal:

| Feature | Needs | Without it |
|---|---|---|
| Menu OCR | camera + ML Kit | the sample menu still works |
| Speech to text | microphone + on-device recognizer | the waiter line stays silent, the order still speaks |
| Speaking the order | a TTS engine with a voice for the language | the order is shown on screen only |
| Menu translation | ML Kit translate model on disk | the fallback phrase list is used |
| Cloud decode | network + App Check | the local layout decoder is used |

Camera and microphone are declared `android:required="false"`, so the app
installs on devices that have neither.

## Devices we have actually run on

| Device | Android | Result |
|---|---|---|
| Samsung Galaxy S24 Ultra (SM-S928B) | 16 (API 36) | installs, launches, camera OCR + speech work |
| Android emulator (arm64, API 37) | 17 (API 37) | installs, launches |

## The TTS engine is different on every phone

This is the single biggest device-specific difference, and it is invisible
until the app is silent.

`OrderSpeaker` speaks through whatever engine the phone has selected. That
engine is **not** the same everywhere:

- **Samsung** phones select `com.samsung.SMT` and ship voice packs as
  separate packages (`com.samsung.SMT.lang_es_es_g01`,
  `com.samsung.SMT.lang_th_th_f00`, …). The S24 Ultra we tested has 26 of
  them installed.
- **Google** phones select `com.google.android.tts`, which downloads its
  packs through Play.
- **Xiaomi / OnePlus / other** ROMs ship their own engines or none at all.

Because the pack is a separate install, **a phone can have the engine and
still have no voice for the restaurant's language**. The app checks for this
per language before speaking and offers the engine's own settings when the
voice is missing.

### Finding out which engine is in use

`OrderSpeaker.engineDiagnostics()` reports the engine package, the brand, and
how many voices are installed offline. It is exposed to the web UI as
`NomadBridge.ttsDiagnostics()`.

Engine discovery reads `Settings.Secure.TTS_DEFAULT_SYNTH` — the engine the
system itself has selected. Do **not** use
`PackageManager.queryIntentActivities(ACTION_CHECK_TTS_DATA)` for this: from
Android 16 onward engines no longer publish that activity, and the query
returns nothing on both the S24 Ultra (Android 16) and our API 37 emulator.
An intent-only lookup reports "unknown engine" on exactly the phones that
need diagnosing.

## Permissions

Runtime permissions are requested at the point of use, and the state is
checked before each use through `PermissionChecks`:

- `RECORD_AUDIO` — before the app starts listening
- `CAMERA` — before the app opens the scanner
- `ACCESS_NETWORK_STATE` — before a model or translation pack download

`NomadBridge.capabilityStatus()` reports granted permissions and present
hardware to the web UI in one call, so the UI can hide what the phone
cannot do instead of failing at the moment the user presses the button.

## Known per-OEM notes

- **Samsung (One UI)**: the TTS settings screen is reached through the
  `TTS_SETTINGS` intent; if the ROM does not answer it, the app falls back
  to `ACTION_INSTALL_TTS_DATA` and then to a help page. The order is still
  shown on screen when no voice can speak it.
- **MIUI / HyperOS**: background activity starts and permission prompts are
  more aggressive. Grant camera and microphone from Settings → Apps → nomad.eat
  before a demo.
- **API 26–28**: no on-device Gemini model, so the cloud path (or the local
  layout decoder) does the work. The badge in the app shows which path ran.

## Not supported

- Android below API 26 — `firebase-ai-ondevice` requires API 26.
- Devices with no camera **and** no microphone can still open the app and
  use the sample menu, but nothing else.
