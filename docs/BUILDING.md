# Building & running

## Requirements

- Android Studio (Ladybug or newer)
- JDK 17 (bundled with Android Studio)
- An Android device or emulator on API 26+; a supported Gemini Nano device
  (Pixel 9+, Galaxy S25+, …) to demo the on-device path

## First build

1. Open the repo root in Android Studio. Let it sync — if it asks to create a
   Gradle wrapper, accept.
2. Replace `app/google-services.json` with your real one (see
   FIREBASE_SETUP.md) — the shipped file is a dummy that compiles but can't
   reach the cloud.
3. Run the `app` configuration on your device.

## Verify the backend without any UI work

- `./gradlew :app:testDebugUnitTest` runs the prompt tests.
- Logcat tags to watch: `DebugAppCheckProvider` (App Check token), AICore
  messages during the on-device model download.

## Known beta-SDK caveats

- Firebase AI Logic hybrid inference is **experimental**; the on-device SDK is
  a beta (`firebase-ai-ondevice:16.0.0-beta08`). If a beta update changes an
  API, Android Studio will flag it in `ai/HybridAi.kt` first — that file is the
  only place that touches the SDK surface.
- On-device inference works only while the app is foregrounded, and AICore
  enforces per-app quotas (back off on `BUSY` errors).
