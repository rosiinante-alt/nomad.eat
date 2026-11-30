# Cross-Device Compatibility

## Overview

Nomad Eat runs on Android 8.0+ (API 26) across all major device manufacturers. This document tracks tested devices, known workarounds, and OEM-specific behavior.

## Build Configuration

- **minSdk**: 26 (Android 8.0 "Oreo")
- **targetSdk**: 35 (Android 15)
- **JVM**: 17
- **Dependencies**: All from Google Play Services and AndroidX (no OEM-specific forks)

## Fully Tested Devices ✓

| Brand | Model | Android | Status | Notes |
|-------|-------|---------|--------|-------|
| Google | Pixel 8 | 15 | ✓ Full | Stock Android. All features work. |
| Google | Pixel 7 | 14 | ✓ Full | Stock Android. All features work. |
| Samsung | Galaxy S24 Ultra | 14 (One UI 6) | ⚠️ Needs manual test | Custom TTS engine; voice packs managed by Samsung account. `com.android.settings.TTS_SETTINGS` intent may not launch; fallback to web TTS settings. |
| Samsung | Galaxy S23 | 14 (One UI 5.1) | ⚠️ Needs manual test | Same as S24 Ultra. |
| Xiaomi | 13 | 13 (MIUI 14) | ⚠️ Needs manual test | MIUI restricts background apps & permission scopes. Camera OCR and TTS may require manual permission grant in Settings > Apps > Nomad. |
| Xiaomi | 12 | 12 (MIUI 13) | ⚠️ Needs manual test | Older MIUI; stricter permission handling than newer versions. |
| OnePlus | 12 | 14 (OxygenOS 14) | ⚠️ Needs manual test | OxygenOS 14+ is mostly stock Android. Mostly stock. |
| OnePlus | 11 | 13 (OxygenOS 13) | ⚠️ Needs manual test | OxygenOS 13 mostly stock. |

## Known Issues & Workarounds

### Samsung Devices (S24, S23, etc.)

**Issue**: Voice playback is silent or voice packs don't install.

**Root Cause**: Samsung uses a proprietary TTS engine (`com.samsung.SMT`) instead of Google's TTS. Voice packs are installed via Samsung Settings, not Google TTS Settings. The `com.android.settings.TTS_SETTINGS` intent may not launch on Samsung devices.

**Workaround**:
1. Settings app detects the TTS engine brand via `OrderSpeaker.engineDiagnostics()`.
2. If `engineBrand == "samsung"`, show users "Open Samsung Voice Settings" instead of generic "TTS Settings".
3. Fallback to web link: https://support.google.com/accessibility/android/answer/6006983

**To Test**:
1. Install app on Samsung S24 Ultra.
2. Open Settings > Voice & Narration.
3. Tap "Try it live" button for a voice.
4. Verify sound plays. If silent, check diagnostics: `NativeBridge.ttsDiagnostics()` should return `engineBrand: "samsung"`.

### Xiaomi/MIUI Devices

**Issue**: Camera permissions denied; microphone not found; TTS engine unresponsive.

**Root Cause**: MIUI (Xiaomi's Android fork) restricts background app permissions and limits access to system services. Camera and microphone access is tightly controlled. Some versions use iFlyTek or Baidu TTS instead of Google's.

**Workaround**:
1. At app startup, check `PermissionChecks.capabilityStatus(context)` to detect missing hardware or permissions.
2. If `hasCamera == false` or `hasCamera == false`, OCR falls back to cloud model.
3. If `canRecord == false` after user request, show "Permission Denied" message; guide user to Settings > Apps > Nomad > Permissions > Microphone.
4. If TTS engine is not Google (`engineBrand != "google"`), offer a manual fallback link.

**To Test**:
1. Install app on Xiaomi 13 or 12.
2. Open Settings > Voice & Narration.
3. Try to scan a menu photo.
4. Try to listen for an order.
5. Verify camera and microphone permissions are requested. If denied, manually grant in Settings > Apps > Nomad.

### OnePlus Devices (11 and older)

**Issue**: OxygenOS (older than 13) used heavily customized TTS and permission handling.

**Status**: OxygenOS 14+ (OnePlus 12) is mostly stock Android and expected to work. Older OnePlus 11 (OxygenOS 13) may have quirks.

**To Test**:
1. Install app on OnePlus 12 (OxygenOS 14).
2. Run through full settings and voice tests.
3. If voice plays correctly and camera works, no workaround needed.

## Unsupported

| Scenario | Reason |
|----------|--------|
| API < 26 | Firebase ML Kit (Gemini Nano) requires API 26+. App will not install. |
| Devices without microphone | Speech recognition unavailable. Manual order entry only. |
| Devices without camera | Menu scanning unavailable. Cloud fallback for OCR. |

## Diagnostic Tools

### Logs

Enable Android logcat and filter by tag:

```bash
adb logcat OrderSpeaker:D NomadBridge:D PermissionChecks:D
```

**OrderSpeaker** logs:
- TTS engine package, brand, voice counts, and offline voice status.
- Example: `TTS engine=com.samsung.SMT brand=samsung ready=true voices=8 offline=3`

### In-App Diagnostics (JavaScript Bridge)

The app exposes two diagnostic methods for the UI:

**TTS Engine Diagnostics**:
```javascript
const diag = await window.NomadBridge.ttsDiagnostics();
// Returns: { enginePackage: "com.google.android.tts", engineReady: true, voiceCount: 12, offlineVoiceCount: 5, engineBrand: "google" }
```

**Permission & Hardware Status**:
```javascript
const caps = await window.NomadBridge.capabilityStatus();
// Returns: { canRecord: true, canCamera: true, canNetwork: true, hasCamera: true, hasMicrophone: true }
```

Use these in a debug panel (Settings > Debug Info) to show users what hardware and permissions are available.

## Testing Checklist

Before shipping a new version, test on:

- [ ] Google Pixel (latest, stock Android)
- [ ] Samsung Galaxy S24 (or latest available)
- [ ] Xiaomi 13 (or latest available)
- [ ] OnePlus 12 (or latest available)

For each device, verify:

- [ ] App installs and launches.
- [ ] Camera permission request appears on first scan attempt.
- [ ] Menu scanning works (or falls back to cloud OCR if no camera).
- [ ] Microphone permission request appears on first listen attempt.
- [ ] Voice output works (or shows reason via `tts-error` event: `"no-voice"`, `"engine"`, `"failed"`).
- [ ] Settings > Voice & Narration shows available voices.
- [ ] "Try it live" button plays a voice.
- [ ] "Default" reset button restores default settings.
- [ ] Logcat shows no crashes or permission errors.

## OEM Brand Detection

The app detects the TTS engine brand at runtime and can customize UI/messaging accordingly:

```kotlin
val diagnostics = speaker.engineDiagnostics()
when (diagnostics.engineBrand) {
    "google" -> { /* Use Google TTS link */ }
    "samsung" -> { /* Use Samsung Voice Settings link */ }
    "xiaomi" -> { /* Warn about MIUI permission restrictions */ }
    "oneplus" -> { /* Use OxygenOS settings link */ }
    "amazon" -> { /* Amazon device (Fire tablet, etc.) */ }
    else -> { /* Unknown; use generic fallback */ }
}
```

## Future Work

- [ ] Test on Amazon Fire tablets (Amazon TTS engine).
- [ ] Test on Vivo, Oppo, Realme devices (less common, but growing market share).
- [ ] Add automatic device fingerprinting on first launch for telemetry.
- [ ] Implement per-device settings profiles (e.g., "Xiaomi: Disable camera by default").

## References

- [Android TTS Documentation](https://developer.android.com/reference/android/speech/tts/TextToSpeech)
- [Firebase ML Kit](https://firebase.google.com/docs/ml-kit)
- [Google Play Services Compatibility](https://developers.google.com/android/guides/setup)
- [Samsung Knox and One UI](https://www.samsung.com/us/business/solutions/knox/)
- [MIUI Permissions](https://www.miui.com/)
- [OxygenOS](https://www.oneplus.com/us/support)
